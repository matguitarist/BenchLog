import AppKit
import BenchLogKit
import BenchLogServerKit
import Foundation
import Observation
import ServiceManagement
import SystemConfiguration

/// "Use This Mac as the Server" (Settings > Sync): the server built into the app runs as a
/// login item (Contents/MacOS/BenchLogServer), and this library connects to it.
///
/// Two adapters: the login item through SMAppService, and in test runs (APP_STORE) the same
/// server in this process on a free port, so the self-test and snapshots never touch launchd.
@MainActor
@Observable
final class ServerHost {
    static let shared = ServerHost()

    enum State: Equatable {
        case off
        case starting
        case running
        /// This Mac is still the server, and the person stopped it: nothing syncs until Start Server.
        case stopped
        /// The login item is on, but nothing answers on the port.
        case notResponding
        /// The person turned BenchLog off in System Settings > General > Login Items.
        case needsApproval
        case failed(String)
    }

    private(set) var state: State = .off
    /// True from Use This Mac as the Server until Stop Using This Mac, also while the server is stopped.
    private(set) var isHost = false {
        didSet { if !Store.isOverridden { UserDefaults.standard.set(isHost, forKey: Self.hostKey) } }
    }
    /// Set while Settings asks "Stop Using This Mac as the Server?" (a property, so snapshots can show it).
    var confirmingStop = false

    private static let hostKey = "isServerHost"
    private static let label = "com.mathieuares.benchlog.server"
    private let service = SMAppService.agent(plistName: "\(ServerHost.label).plist")
    private var inProcess: BenchLogServer?
    private var inProcessPort: UInt16 = 0

    private init() {
        if !Store.isOverridden {
            // Earlier versions had only the login item to say that this Mac is the server.
            isHost = UserDefaults.standard.object(forKey: Self.hostKey) as? Bool ?? (service.status == .enabled)
        }
        refresh()
    }

    /// The server's folder: library.sqlite, files/, token, server.log.
    var dataDirectory: URL {
        Store.isOverridden
            ? URL(fileURLWithPath: Store.url.deletingPathExtension().path + "-server", isDirectory: true)   // beside the test library
            : URL.applicationSupportDirectory.appending(path: "BenchLog Server", directoryHint: .isDirectory)
    }

    private var port: UInt16 { Store.isOverridden ? inProcessPort : BenchLogServer.defaultPort }

    /// Where this Mac reaches its own server.
    var localURL: URL { URL(string: "http://127.0.0.1:\(port)")! }

    /// What the other Macs enter: this Mac's local network name, such as http://Bench-Mac.local:8420.
    var addressForOthers: String {
        let name = SCDynamicStoreCopyLocalHostName(nil) as String? ?? ProcessInfo.processInfo.hostName
        return "http://\(name.hasSuffix(".local") ? name : name + ".local"):\(BenchLogServer.defaultPort)"
    }

    var token: String? {
        (try? String(contentsOf: dataDirectory.appending(path: "token"), encoding: .utf8))?
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    /// True when this library syncs with the server on this Mac, running or not.
    func serves(_ server: URL?) -> Bool {
        guard let server, isHost else { return false }
        return server.host() == "127.0.0.1" && server.port == Int(port)
    }

    var canStart: Bool {
        switch state {
        case .stopped, .notResponding, .needsApproval, .failed: true
        case .off, .starting, .running: false
        }
    }

    var canStop: Bool { state == .running || state == .notResponding }

    /// Reads whether the login item is on. `check()` then asks the server itself.
    func refresh() {
        guard state != .starting else { return }
        if Store.isOverridden {
            state = inProcess != nil ? .running : isHost ? .stopped : .off
            return
        }
        switch service.status {
        case .enabled: if state != .notResponding { state = .running }
        case .requiresApproval: state = .needsApproval
        default: if case .failed = state {} else { state = isHost ? .stopped : .off }
        }
    }

    /// "Enabled" only means macOS was told to run the server: this asks it.
    func check() async {
        if case .failed = state { return }   // the reason stays until the person tries again
        refresh()
        guard state == .running || state == .notResponding else { return }
        let answers = await healthy()
        guard state == .running || state == .notResponding else { return }   // started or stopped meanwhile
        state = answers ? .running : .notResponding
    }

    /// Starts the server on this Mac and connects the open library to it.
    func start(_ model: AppModel) async {
        guard state != .starting else { return }
        state = .starting
        do {
            try await launch()
            guard let token else { throw ServerError(String(localized: "The server made no token."), status: 500) }
            isHost = true   // also when it holds another library: the person connects to it by its address
            try await SyncController.shared.connect(model, server: localURL, token: token, join: false)
            state = .running
            model.log.post(.info, "This Mac is the server: \(addressForOthers)", source: "Sync")
        } catch SyncError.otherLibrary(let rows) {
            state = .failed(String(localized: "The server on this Mac holds another library (\(rows) items). Connect to it from Settings > Sync with its address and library key, or move its folder away."))
        } catch {
            isHost = false
            await failed(error, model)
        }
    }

    /// Stops the server and disconnects this library from it. The server's data stays.
    func stop(_ model: AppModel) {
        SyncController.shared.disconnect(model)
        if Store.isOverridden {
            inProcess?.stop()
            inProcess = nil
        } else {
            do { try service.unregister() } catch {
                model.log.post(.warning, "The login item did not turn off: \(error.localizedDescription)", source: "Sync")
            }
        }
        isHost = false
        state = .off
        model.log.post(.info, "This Mac stopped being the server; its data stays in \(dataDirectory.path)", source: "Sync")
    }

    // MARK: Start, Stop and Restart Server: this Mac stays the server, and its library stays connected

    func startServer(_ model: AppModel) async { await bringUp(model, fresh: false) }

    func restartServer(_ model: AppModel) async { await bringUp(model, fresh: true) }

    /// Off until Start Server, also after the Mac restarts.
    func stopServer(_ model: AppModel) async {
        guard canStop else { return }
        await turnOff()
        state = .stopped
        model.log.post(.info, "The server on this Mac is stopped", source: "Sync")
        await SyncController.shared.syncNow(model)   // shows it under the sidebar
    }

    private func bringUp(_ model: AppModel, fresh: Bool) async {
        guard isHost, state != .starting else { return }
        state = .starting
        do {
            try await launch(fresh: fresh)
            state = .running
            model.log.post(.info, fresh ? "The server on this Mac restarted" : "The server on this Mac started", source: "Sync")
            await SyncController.shared.syncNow(model)
        } catch {
            await failed(error, model)
        }
    }

    private func failed(_ error: Error, _ model: AppModel) async {
        model.log.post(.warning, "The server on this Mac did not start: \(error.localizedDescription)", source: "Sync")
        guard state != .needsApproval else { return }
        await turnOff()   // or launchd tries again every ten seconds
        state = .failed(error.localizedDescription)
    }

    private func turnOff() async {
        if Store.isOverridden {
            inProcess?.stop()
            inProcess = nil
        } else {
            try? await service.unregister()
        }
    }

    func openLoginItems() {
        SMAppService.openSystemSettingsLoginItems()
    }

    func showDataFolder() {
        NSWorkspace.shared.activateFileViewerSelecting([dataDirectory])
    }

    // MARK: Launching

    /// Runs the server and returns once it answers. `fresh` stops the one that runs first.
    private func launch(fresh: Bool = false) async throws {
        if Store.isOverridden {
            if fresh { await turnOff() }
            if inProcess == nil {
                let (token, _) = try BenchLogServer.token(in: dataDirectory)
                let server = try BenchLogServer(dataDirectory: dataDirectory, token: token)
                inProcessPort = try await server.start(port: inProcessPort, localOnly: true)   // 0 the first time: any free port
                inProcess = server
            }
            return
        }
        var answering = await healthy()
        if service.status == .enabled {
            if answering, !fresh { return }
            // On, but silent: off and on again, since macOS doesn't retry a server it gave up on.
            await turnOff()
            for _ in 0..<20 where answering {
                try await Task.sleep(for: .milliseconds(250))
                answering = await healthy()
            }
        }
        // Another server on the port (a Docker container, a test run) would answer for ours.
        if answering { throw ServerError(String(localized: "Another server already uses port 8420 on this Mac. Stop it, then try again.")) }
        let logged = log.count
        var outcome = try await turnOn()
        if outcome == .refused {
            // Signed by another certificate than last time (a local build in place of a release, or the reverse).
            // macOS reads the new signature at its second try, ten seconds later, and uses it once off and on again.
            for _ in 0..<60 {
                if await Self.loginItem().runs >= 2 { break }
                try await Task.sleep(for: .milliseconds(250))
            }
            await turnOff()
            outcome = try await turnOn()
        }
        switch outcome {
        case .answers: return
        case .refused:
            throw ServerError(String(localized: "macOS refuses to run this copy of the server because of its signature. Install BenchLog from its latest release, then start the server again."))
        case .silent:
            // Only what this start wrote: an older line says nothing about it.
            let reason = String(decoding: log.dropFirst(logged), as: UTF8.self).split(separator: "\n").last { $0.contains("could not") }
            throw ServerError(reason.map(String.init) ?? String(localized: "The server did not start."))
        }
    }

    private enum Outcome { case answers, refused, silent }

    /// Turns the login item on and waits up to 15 seconds for the server to answer.
    private func turnOn() async throws -> Outcome {
        try await register()
        if service.status == .requiresApproval {
            state = .needsApproval
            throw ServerError(String(localized: "Allow BenchLog in System Settings > General > Login Items, then try again."))
        }
        for turn in 1...60 {
            if await healthy() { return .answers }
            // Asked while it lasts: launchd forgets the reason at its next try.
            if turn.isMultiple(of: 4), await Self.loginItem().refused { return .refused }
            try await Task.sleep(for: .milliseconds(250))
        }
        return .silent
    }

    /// Right after it was turned off, macOS can refuse the login item for a moment.
    private func register() async throws {
        for _ in 0..<3 {
            if (try? service.register()) != nil || service.status == .requiresApproval { return }
            try await Task.sleep(for: .seconds(1))
        }
        try service.register()
    }

    private var log: Data { (try? Data(contentsOf: dataDirectory.appending(path: "server.log"))) ?? Data() }

    /// What launchd says of the server: stopped for its signature, and how many times it was tried.
    @concurrent private nonisolated static func loginItem() async -> (refused: Bool, runs: Int) {
        let launchctl = Process()
        launchctl.executableURL = URL(filePath: "/bin/launchctl")
        launchctl.arguments = ["print", "gui/\(getuid())/com.mathieuares.benchlog.server"]
        let output = Pipe()
        launchctl.standardOutput = output
        launchctl.standardError = FileHandle.nullDevice
        guard (try? launchctl.run()) != nil else { return (false, 0) }
        let text = String(decoding: output.fileHandleForReading.readDataToEndOfFile(), as: UTF8.self)
        launchctl.waitUntilExit()
        let runs = text.firstMatch(of: /runs = (\d+)/).flatMap { Int($0.1) } ?? 0
        return (text.contains("OS_REASON_CODESIGNING"), runs)
    }

    private func healthy() async -> Bool {
        var request = URLRequest(url: localURL.appending(path: "v1/health"), timeoutInterval: 1)
        request.cachePolicy = .reloadIgnoringLocalCacheData
        guard let (_, response) = try? await URLSession.shared.data(for: request) else { return false }
        return (response as? HTTPURLResponse)?.statusCode == 200
    }
}
