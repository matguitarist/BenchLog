import AppKit
import SwiftUI

/// Settings > Sync, not connected: run the server on this Mac.
struct ServerHostOffer: View {
    @Environment(AppModel.self) private var model
    private var host: ServerHost { .shared }

    var body: some View {
        Section {
            HStack {
                if host.state == .starting {
                    ProgressView().controlSize(.small)
                    Text("Starting the server…").foregroundStyle(.secondary)
                }
                Spacer()
                Button("Use This Mac as the Server") { Task { await host.start(model) } }
                    .disabled(host.state == .starting || model.library == nil)
                    .help("Run the BenchLog server on this Mac and connect this library to it")
            }
            switch host.state {
            case .needsApproval:
                HStack {
                    Text("Allow BenchLog in System Settings > General > Login Items, then try again.")
                        .font(.callout).foregroundStyle(.orange)
                    Spacer()
                    Button("Open Login Items") { host.openLoginItems() }
                }
            case .failed(let reason):
                Text(reason).font(.callout).foregroundStyle(.red).textSelection(.enabled)
            default:
                EmptyView()
            }
        } header: {
            Text("This Mac as the Server")
        } footer: {
            Text("Keep the shop’s library on this Mac: the server runs even when BenchLog is closed, and other Macs connect to it on the shop network. This Mac must stay on.")
        }
    }
}

/// Settings > Sync, while this Mac is the server: whether it runs, with Start, Stop and Restart.
struct ServerControls: View {
    @Environment(AppModel.self) private var model
    private var host: ServerHost { .shared }

    var body: some View {
        LabeledContent("Server") { ServerStateLabel() }
            .task { await host.check() }
        if case .failed(let reason) = host.state {
            Text(reason).font(.callout).foregroundStyle(.red).textSelection(.enabled)
        }
        HStack {
            if host.state == .needsApproval {
                Button("Open Login Items") { host.openLoginItems() }
                    .help("Allow BenchLog in System Settings > General > Login Items, then try again.")
            }
            Spacer()
            if host.canStart, host.state != .notResponding {
                Button("Start Server") { Task { await host.startServer(model) } }
                    .help("Run the server again; the other devices sync with it as before")
            } else {
                Button("Stop Server") { Task { await host.stopServer(model) } }
                    .disabled(!host.canStop)
                    .help("Pause the server until you start it; the other devices stay connected to it and sync later")
                Button("Restart Server") { Task { await host.restartServer(model) } }
                    .disabled(host.state == .starting)
                    .help("Stop the server and start it again")
            }
        }
    }
}

/// Running, Stopped, Not responding…, with a symbol.
struct ServerStateLabel: View {
    private var host: ServerHost { .shared }

    var body: some View {
        switch host.state {
        case .running: Label("Running", systemImage: "checkmark.circle").foregroundStyle(.secondary)
        case .starting: Label("Starting…", systemImage: "arrow.triangle.2.circlepath").foregroundStyle(.secondary)
        case .off, .stopped: Label("Stopped", systemImage: "stop.circle").foregroundStyle(.secondary)
        case .notResponding: Label("Not responding", systemImage: "exclamationmark.triangle").foregroundStyle(.orange)
        case .needsApproval: Label("Not allowed in Login Items", systemImage: "exclamationmark.triangle").foregroundStyle(.orange)
        case .failed: Label("Did not start", systemImage: "exclamationmark.triangle").foregroundStyle(.red)
        }
    }
}

/// The Server menu: what Settings > Sync has, one click away. When the server doesn't start, Settings opens to say why.
struct ServerCommands: Commands {
    let model: AppModel
    @Environment(\.openSettings) private var openSettings
    private var host: ServerHost { .shared }
    private var sync: SyncController { .shared }
    private var hosting: Bool { host.serves(sync.server) }

    var body: some Commands {
        CommandMenu("Server") {
            Button("Start Server") { act { await host.startServer(model) } }
                .disabled(!hosting || !host.canStart)
            Button("Stop Server") { act { await host.stopServer(model) } }
                .disabled(!hosting || !host.canStop)
            Button("Restart Server") { act { await host.restartServer(model) } }
                .disabled(!hosting || !host.canStop)
            Divider()
            Button("Sync Now") { Task { await sync.syncNow(model) } }
                .disabled(!sync.isConnected || sync.status == .syncing || sync.serverIsStopped)
            Divider()
            Button("Sync Settings…") { showSettings() }
        }
    }

    private func act(_ action: @escaping () async -> Void) {
        Task {
            await action()
            if host.state != .running, host.state != .stopped { showSettings() }
        }
    }

    private func showSettings() {
        model.settingsTab = .sync
        openSettings()
    }
}

/// Settings > Sync, while this Mac is the server: what the other Macs enter, and Stop.
struct ServerHostDetails: View {
    @Environment(AppModel.self) private var model
    private var host: ServerHost { .shared }

    var body: some View {
        @Bindable var host = host
        Section {
            CopyRow(label: "Address", value: host.addressForOthers, help: "Copy the address other Macs enter in Settings > Sync")
            if let token = host.token {
                CopyRow(label: "Token", value: token, help: "Copy the token other Macs enter in Settings > Sync")
            }
            HStack {
                Button("Stop Using This Mac as the Server…", role: .destructive) { host.confirmingStop = true }
                    .help("Turn the server off for good and disconnect this library; its data stays")
                Spacer()
            }
        } header: {
            Text("Other Macs connect with")
        } footer: {
            Text("They also need the library key below. Away from the shop, use this Mac’s Tailscale name as the address.")
        }
        .confirmationDialog("Stop Using This Mac as the Server?", isPresented: $host.confirmingStop) {
            Button("Stop Using This Mac", role: .destructive) { host.stop(model) }
        } message: {
            Text("Other Macs stop syncing until they connect to another server. The server’s data stays on this Mac, and this Mac keeps its copy of the library.")
        }
    }
}

/// A label, a value in monospace that can be selected, and Copy.
private struct CopyRow: View {
    let label: LocalizedStringKey
    let value: String
    let help: LocalizedStringKey

    var body: some View {
        LabeledContent(label) {
            HStack {
                Text(value).font(.body.monospaced()).textSelection(.enabled).lineLimit(1).truncationMode(.middle)
                Button("Copy") {
                    NSPasteboard.general.clearContents()
                    NSPasteboard.general.setString(value, forType: .string)
                }
                .help(help)
            }
        }
    }
}
