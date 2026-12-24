import AppKit
import BenchLogKit
import CoreImage.CIFilterBuiltins
import SwiftUI

/// Settings > Sync: connect this library to the BenchLog server, or see how it syncs.
struct SyncSettings: View {
    @Environment(AppModel.self) private var model
    private var sync: SyncController { .shared }
    @State private var address = ""
    @State private var token = ""
    @State private var testResult: String?
    @State private var working = false
    /// Set once the server turns out to hold another library: joining it needs its key.
    @State private var otherLibraryRows: Int?
    @State private var recoveryCode = ""
    @State private var confirmJoin = false

    var body: some View {
        if let server = sync.server {
            let hosting = ServerHost.shared.serves(server)
            Section(hosting ? "Server on This Mac" : "Server") {
                if !hosting { LabeledContent("Address") { Text(server.absoluteString).textSelection(.enabled) } }
                if hosting { ServerControls() }
                LabeledContent("Sync") { SyncStatusLabel() }
                if sync.pending > 0 { LabeledContent("Waiting to sync", value: "\(sync.pending)") }
                HStack {
                    if hosting {
                        Button("Show Data Folder") { ServerHost.shared.showDataFolder() }
                            .help("Show the server’s library and files in the Finder")
                    } else {
                        Button("Disconnect", role: .destructive) { sync.disconnect(model) }
                            .help("Stop syncing; this Mac keeps its copy of the library")
                    }
                    Spacer()
                    if sync.syncToken(model) != nil, sync.recoveryCode(model) != nil {
                        Button("Share QR Code…") { sync.showingQR = true }
                            .help("Show a QR code to connect a phone or another device")
                    }
                    Button("Sync Now") { Task { await sync.syncNow(model) } }
                        .disabled(sync.status == .syncing || sync.serverIsStopped)
                        .help("Send this Mac’s changes and get the others’ now")
                }
            }
            .sheet(isPresented: Bindable(sync).showingQR) {
                if let token = sync.syncToken(model), let key = sync.recoveryCode(model) {
                    SyncQRCodeSheet(
                        initialAddress: hosting ? ServerHost.shared.addressForOthers : server.absoluteString,
                        token: token,
                        recoveryCode: key
                    )
                }
            }
            if hosting { ServerHostDetails() }
            if let code = sync.recoveryCode(model) {
                Section {
                    HStack {
                        Text(code).font(.body.monospaced()).textSelection(.enabled)
                        Spacer()
                        Button("Copy") {
                            NSPasteboard.general.clearContents()
                            NSPasteboard.general.setString(code, forType: .string)
                        }
                        .help("Copy the library key, to join another device to this library")
                    }
                } header: {
                    Text("Library Key")
                } footer: {
                    Text("Passcodes are sealed with this key before they reach the server. Another device needs it to join; keep a copy somewhere safe.")
                }
            }
        } else {
            Section {
                TextField("Address", text: $address, prompt: Text(verbatim: "http://192.168.1.20:8420"))
                SecureField("Token", text: $token, prompt: Text("From the server’s first start"))
                if let testResult {
                    Text(testResult).font(.callout).foregroundStyle(.secondary)
                }
                if otherLibraryRows != nil {
                    TextField("Library key", text: $recoveryCode, prompt: Text(verbatim: "ABCD-EFGH-…"))
                        .font(.body.monospaced())
                        .help("The key shown in Settings > Sync on a device already connected to this server")
                }
                HStack {
                    Button("Test Connection") { Task { await test() } }
                        .disabled(!ready || working)
                        .help("Check the address and token, and see what the server holds")
                    Spacer()
                    if working { ProgressView().controlSize(.small) }
                    if otherLibraryRows != nil {
                        Button("Replace This Mac’s Library…") { confirmJoin = true }
                            .buttonStyle(.borderedProminent)
                            .disabled(!ready || working || LibraryKey(recoveryCode: recoveryCode) == nil)
                            .help("Back up this Mac’s library, then take the server’s")
                    } else {
                        Button("Connect") { Task { await connect(join: false) } }
                            .buttonStyle(.borderedProminent)
                            .disabled(!ready || working)
                            .help("Upload this library to an empty server, or keep it in step with its copy there")
                    }
                }
            } header: {
                Text("Server")
            } footer: {
                Text("Run the BenchLog server on a Mac or a NAS in the shop, then share one library between your devices. Away from the shop, reach it with Tailscale.")
            }
            .confirmationDialog("Replace This Mac’s Library?", isPresented: $confirmJoin) {
                Button("Replace This Mac’s Library", role: .destructive) { Task { await connect(join: true) } }
            } message: {
                Text("The server already holds another library (\(otherLibraryRows ?? 0) items). This Mac’s library is backed up, then replaced by the server’s.")
            }
            ServerHostOffer()
        }
    }

    private var url: URL? {
        var text = address.trimmingCharacters(in: .whitespaces)
        if !text.contains("://") { text = "http://" + text }
        guard let url = URL(string: text), url.host() != nil else { return nil }
        return url
    }

    private var ready: Bool { url != nil && !token.trimmingCharacters(in: .whitespaces).isEmpty }

    private func test() async {
        guard let url else { return }
        working = true
        defer { working = false }
        do {
            let library = try await sync.test(server: url, token: token.trimmingCharacters(in: .whitespaces))
            let mine = model.read("") { try $0.libraryID() }
            otherLibraryRows = library.libraryId != nil && library.libraryId != mine ? library.rows : nil
            testResult = library.libraryId == nil && library.rows == 0
                ? String(localized: "Connected. The server is empty: Connect uploads this library.")
                : library.libraryId == mine
                    ? String(localized: "Connected. The server holds this library.")
                    : String(localized: "Connected. The server holds another library (\(library.rows) items). To join it, enter its library key.")
        } catch {
            testResult = error.localizedDescription
        }
    }

    private func connect(join: Bool) async {
        guard let url else { return }
        working = true
        defer { working = false }
        do {
            try await sync.connect(model, server: url, token: token.trimmingCharacters(in: .whitespaces), join: join,
                                   recoveryCode: recoveryCode)
            token = ""
            recoveryCode = ""
            testResult = nil
            otherLibraryRows = nil
        } catch SyncError.otherLibrary(let rows) {
            otherLibraryRows = rows
            testResult = String(localized: "Connected. The server holds another library (\(rows) items). To join it, enter its library key.")
        } catch {
            testResult = error.localizedDescription
        }
    }
}

/// Synced 2 min ago, Syncing…, Offline, or the error, with a symbol.
struct SyncStatusLabel: View {
    /// Under the sidebar: "2 min ago" beside the cloud, with "Synced 2 min ago" as the tooltip.
    var compact = false
    private var sync: SyncController { .shared }

    var body: some View {
        switch sync.status {
        case .off:
            Label("Not connected", systemImage: "icloud.slash").foregroundStyle(.secondary)
        case .syncing:
            Label("Syncing…", systemImage: "arrow.triangle.2.circlepath").foregroundStyle(.secondary)
        case .synced(let date):
            TimelineView(.periodic(from: .now, by: 30)) { _ in
                let ago = date.formatted(.relative(presentation: .named, unitsStyle: .abbreviated))
                Label(compact ? ago : String(localized: "Synced \(ago)"), systemImage: "checkmark.icloud")
                    .foregroundStyle(.secondary)
                    .help(String(localized: "Synced \(ago)"))
            }
        case .offline where sync.serverIsStopped:
            Label("Server stopped", systemImage: "icloud.slash").foregroundStyle(.secondary)
        case .offline:
            Label(sync.pending > 0 ? "Offline, \(sync.pending) waiting" : "Offline", systemImage: "icloud.slash")
                .foregroundStyle(.orange)
        case .failed(let message):
            Label("Sync failed", systemImage: "exclamationmark.icloud").foregroundStyle(.red).help(message)
        }
    }
}

/// The benchlog://sync link the Android app reads (`SyncSetupUri`), from the QR code or pasted.
enum SyncSetupLink {
    static func link(address: String, token: String, recoveryCode: String) -> String? {
        var address = address.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !address.isEmpty else { return nil }
        if !address.contains("://") { address = "http://" + address }
        var components = URLComponents()
        components.scheme = "benchlog"
        components.host = "sync"
        components.queryItems = [
            URLQueryItem(name: "v", value: "1"),
            URLQueryItem(name: "url", value: address),
            URLQueryItem(name: "token", value: token),
            URLQueryItem(name: "key", value: recoveryCode),
        ]
        // URLComponents leaves "+" as it is, and the phone reads it as a space.
        components.percentEncodedQuery = components.percentEncodedQuery?.replacingOccurrences(of: "+", with: "%2B")
        return components.string
    }
}

/// Shows a scannable QR code carrying the server address, token, and library key so a phone
/// or another device can join without typing secrets by hand.
private struct SyncQRCodeSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State private var address: String
    let token: String
    let recoveryCode: String

    init(initialAddress: String, token: String, recoveryCode: String) {
        _address = State(initialValue: initialAddress)
        self.token = token
        self.recoveryCode = recoveryCode
    }

    private var setupURL: String? { SyncSetupLink.link(address: address, token: token, recoveryCode: recoveryCode) }

    var body: some View {
        VStack(spacing: Space.lg) {
            Text("Scan to Connect")
                .font(.headline)

            if let setupURL, let image = Self.qrImage(for: setupURL) {
                Image(nsImage: image)
                    .interpolation(.none)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 220, height: 220)
                    .clipShape(.rect(cornerRadius: Radius.banner, style: .continuous))
            }

            VStack(alignment: .leading, spacing: Space.xs) {
                Text("Address")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                TextField("Address", text: $address, prompt: Text(verbatim: "http://192.168.1.20:8420"))
                    .labelsHidden()
                    .textFieldStyle(.roundedBorder)
                    .help("Change this to your Tailscale or tunnel address if the phone connects away from the shop")
            }

            Text("This QR code includes your server address, token, and library key. Keep it private.")
                .font(.callout)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)

            HStack {
                if let setupURL {
                    Button("Copy Setup Link") {
                        NSPasteboard.general.clearContents()
                        NSPasteboard.general.setString(setupURL, forType: .string)
                    }
                    .help("Copy the benchlog://sync setup link to the clipboard")
                }
                Spacer()
                Button("Done") { dismiss() }
                    .keyboardShortcut(.defaultAction)
            }
        }
        .padding(Space.margin)
        .frame(width: 380)
        .fixedSize(horizontal: false, vertical: true)
        .fitsContent()
        .noInitialFocus()
    }

    /// Renders a crisp black-on-white QR code with a quiet zone baked into the bitmap.
    private static func qrImage(for text: String) -> NSImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scale: CGFloat = 10
        let quiet = scale * 4   // the margin scanners expect, so it reads in dark mode too
        let scaled = output.transformed(by: CGAffineTransform(scaleX: scale, y: scale))
        let context = CIContext()
        guard let cg = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        let size = NSSize(width: CGFloat(cg.width) + quiet * 2, height: CGFloat(cg.height) + quiet * 2)
        return NSImage(size: size, flipped: false) { rect in
            NSColor.white.setFill()
            rect.fill()
            NSGraphicsContext.current?.imageInterpolation = .none
            NSImage(cgImage: cg, size: NSSize(width: cg.width, height: cg.height))
                .draw(in: NSRect(x: quiet, y: quiet, width: CGFloat(cg.width), height: CGFloat(cg.height)))
            return true
        }
    }
}
