import AppShellKit
import Observation
import SwiftUI

/// The board colors people chose, saved in UserDefaults. Views that read `boardColors` redraw when they change.
///   APP_BOARD_COLORS=green BenchLog       run with other board colors, to compare
@Observable
final class BoardColorStore {
    static let shared = BoardColorStore()
    private static let defaultsKey = "appearance.boardColors"

    /// Saved except in test runs (APP_STORE): snapshots and the self-test change the colors, and must
    /// leave the owner's settings as they were.
    var boardColorsID: String {
        didSet { if !AppShell.isTestRun() { UserDefaults.standard.set(boardColorsID, forKey: Self.defaultsKey) } }
    }
    var boardColors: BoardColors { BoardColors.named(boardColorsID) }

    private init() {
        boardColorsID = ProcessInfo.processInfo.environment["APP_BOARD_COLORS"]
            ?? UserDefaults.standard.string(forKey: Self.defaultsKey) ?? BoardColors.standard.id
    }
}

/// Settings > Appearance, under the accent color: how the Board window paints a board.
struct BoardColorSettings: View {
    private var store = BoardColorStore.shared

    var body: some View {
        Section {
            LabeledContent("Board colors") {
                VStack(alignment: .trailing, spacing: Space.xs) {
                    HStack(spacing: Space.sm) {
                        ForEach(BoardColors.all) { colors in
                            BoardSwatch(colors: colors, selected: store.boardColorsID == colors.id) {
                                store.boardColorsID = colors.id
                            }
                        }
                    }
                    Text(store.boardColors.name)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
        } footer: {
            Text("How the Board window paints a board. A lit net always uses the accent color.")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }
}

extension AccentPreviewSample {
    /// The accent preview with BenchLog's own words: a sidebar, two repairs, a status and a button.
    static var benchLog: AccentPreviewSample {
        AccentPreviewSample(
            sidebarItems: [
                .init(title: String(localized: "Repairs"), symbol: "wrench.and.screwdriver", selected: true),
                .init(title: String(localized: "Customers"), symbol: "person.2"),
                .init(title: String(localized: "Parts"), symbol: "shippingbox"),
            ],
            heading: String(localized: "Repairs"),
            badge: String(localized: "1 open"),
            rows: [
                .init(title: String(localized: "#0041 Clean the 72-pin connector"), done: true),
                .init(title: String(localized: "#0042 Replace the fan"), done: false, tag: String(localized: "Ready")),
            ],
            actionTitle: String(localized: "New Repair"),
            toggleTitle: String(localized: "Show Closed")
        )
    }
}

/// One board color: the mask with a pad on it.
private struct BoardSwatch: View {
    let colors: BoardColors
    let selected: Bool
    let choose: () -> Void

    var body: some View {
        Button(action: choose) {
            Circle()
                .fill(Color(nsColor: colors.board))
                .frame(width: 16, height: 16)
                .overlay {
                    Circle().fill(Color(nsColor: colors.pin)).frame(width: 6, height: 6) // grid: ok
                }
                .overlay(Circle().strokeBorder(.primary.opacity(0.15), lineWidth: 1))
                .overlay {
                    // A ring outside the dot, so the row lines up with the accent colors.
                    if selected { Circle().strokeBorder(.tint, lineWidth: 2).padding(-3) } // grid: ok
                }
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .help(colors.name)
        .accessibilityLabel(colors.name)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
