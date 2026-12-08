import AgentKit
import Foundation

// The agent interface comes from AgentKit: one list of commands (AgentCommands.swift) that the command line, its
// help, and the MCP server all read. Commands run inside the app, on the main actor, so the window updates live and
// Undo keeps working.

typealias AgentCommand = AgentKit.AgentCommand<AppModel>
typealias Args = AgentArgs

enum Agent {
    /// The socket: ~/Library/Application Support/BenchLog/agent.sock, <APP_STORE>.sock in a test run, or
    /// APP_AGENT_SOCKET.
    static let app = AgentApp<AppModel>(
        name: "BenchLog", command: "benchlog",
        commands: AgentCommands.all,
        socket: AgentSocket(path: AgentSocket.standardPath(folder: .applicationSupportDirectory.appending(path: "BenchLog", directoryHint: .isDirectory)),
                            appName: "BenchLog", testArguments: []),
        leadingKeys: ["ticket", "id", "title", "name"],
        listKeys: ["items", "hits"])

    /// The app's model, once its window is up.
    static var model: AppModel?

    static let router = AgentRouter(app: app, model: { model })
}
