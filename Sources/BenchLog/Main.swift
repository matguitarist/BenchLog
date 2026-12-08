import AgentKit
import Foundation

/// Starts the CLI when there is a command after the app's name, else the app.
@main
enum Main {
    static func main() {
        if let code = Agent.app.runIfRequested() { exit(code) }
        BenchLogApp.main()
    }
}
