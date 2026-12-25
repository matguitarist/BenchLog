# Fix log

## 2026-12-24 The build could install an app with a broken signature

Symptom: `./build.sh` said "installed … (signed: …)", but the app's signature didn't verify.
Cause: the script took the first certificate listed, which can be listed and still not sign, and hid codesign's failure with `|| true`.
Fix: `build.sh` tries each certificate on a small file and uses the first that signs, stops when compiling, signing or verifying fails, and replaces the installed app only after that.
Rule: Never hide a signing failure. Verify the finished app before it replaces the one that works.

## 2026-12-24 The server on this Mac stopped for good, and turning it off and on didn't help

Symptom: "Unable to reach the server", then Use This Mac as the Server failed and showed an old line of the server's log (`GET /v1/pull 200 13 ms`) as the reason.
Cause: macOS remembers who signed the login item's program. The release signs `BenchLogServer` with Developer ID; `build.sh` put a copy in ~/Applications signed with Apple Development under another name, so macOS killed it (Launch Constraint Violation). macOS reads the new signature only at its second try, ten seconds after the refusal, and uses it once the login item is off and on again. The app took "enabled" for "running", so it never turned it off and on.
Fix: `ServerHost.launch` sees the refusal, waits for the second try, then turns the login item off and on. `check()` asks the server itself whether it runs. `build.sh` signs with Developer ID, under the release's name. Start, Stop and Restart Server are in Settings > Sync and the Server menu.
Tested: a copy of the app with its own login item, port and folder, signed by one certificate then the other, four times: each time the server started, in about ten seconds more. The first version of this fix only signed like the release, gave up after one second, and failed on the real login item.
Rule: a login item that is "enabled" isn't running until it answers. Try a fix to a login item on a real one, across a change of signature: the self-test's stand-in never meets launchd. An error quotes only what this attempt wrote to the log.

## 2026-12-24 Dashboard titles stayed in English in the French app

Symptom: "Needs Attention", "By Status" and "Parts" on the Dashboard, though the catalog had their French.
Cause: `header(_ title: String)` drew `Text(title)`, and `Text` never looks up a `String` variable. The French snapshots would have shown it, but `tools/snap.sh` passed `-AppleLanguages (fr)` as one argument, so they were in English.
Fix: `header` takes a `Text`; the script passes two arguments. The connected Sync shots reopen Settings, which they had been missing.
Rule: a helper that draws a title takes `Text` or `LocalizedStringKey`, never `String`. Look at a French shot before believing the language flag works.

## 2026-12-23 The Android app kept its token and Library Key readable

Symptom: `benchlog_prefs.xml` on the phone held the server's token and the Library Key's recovery code as plain text.
Cause: `BenchStore` saved them with the accent and the server's address, in SharedPreferences, which encrypts nothing.
Fix: `SyncSecrets` keeps them with AndroidLib's `SecretStore` (Android Keystore), and moves the ones already saved. The readable copy goes only once the encrypted one opens. A key the phone can't open is said on the Settings page, and connecting with an empty field no longer makes a new one over it.
Rule: a secret goes in the Keychain or the Keystore from its first version, never in preferences. Code that reads one tells "none" from "can't be opened": the second must never lead to making a new key.

## 2026-11-09 One English word, two French words
Symptom: the Intake photo badge read « Reçue » (the repair status), the Ready filter « Prête » instead of « Prêtes », and the Open menu item would have read « Ouvertes ».
Cause: `String(localized: "Open")` uses the English text as the key, so every "Open" shares one French translation, whatever it means.
Fix: keys with a context for the words that differ: `filter.open`, `filter.ready`, `photo.intake`, … with `defaultValue:` and a `comment:`.
Rule: when an English word means two things on screen (a status and a filter, a verb and an adjective), give each its own key with a comment.

## 2026-11-09 UUIDs stored as blobs
Symptom: a unit test found ids saved as 16-byte blobs, not readable text.
Cause: a `databaseUUIDEncodingStrategy` default in a protocol extension lost to GRDB's own; GRDB 7 also made it a function.
Fix: `static func databaseUUIDEncodingStrategy(for:)` on `BenchRecord`, and queries pass `id.stored` (UUID's own database value is a blob).
Rule: compare UUIDs in queries with `.stored`, never the UUID itself.

## 2026-11-09 A Stepper in a Form row widened the whole repair detail

Symptom: with a part on a repair, the repair detail form was wider than its pane and cut off on the left.
Cause: a `Stepper` with a label inside a grouped `Form` row lays out as a full form row, and its minimum width pushed the form past the pane.
Fix: the count is a `Text`, and the `Stepper` beside it has `.labelsHidden()`. The same pattern is in the part sheet.
Rule: in a grouped Form, never give a Stepper a label view; put it in a `LabeledContent` with `.labelsHidden()`.

## 2026-11-09 "Received" read "Reçue le"

Symptom: a part's Received status read "Reçue le", the label of the repair's received date.
Cause: the same English key, "Received", had two meanings.
Fix: part statuses use their own keys (`part.needed`, `part.ordered`, `part.received`, `part.installed`).
Rule: a status or filter word gets a context key; check new words against the existing keys before you use them.

## 2026-11-09 An AppKit view with Auto Layout inside collapsed to nothing

Symptom: the PDF reader and the Markdown reader showed an empty area; the PDFView was 1 point tall.
Cause: SwiftUI sizes an `NSViewRepresentable` by its view's fitting size. A container whose subviews are pinned with constraints fits to zero, and `sizeThatFits` did not override it.
Fix: the PDF container lays out its subviews by hand in `layout()`; the web view has no constraints and a `sizeThatFits` that takes what is offered.
Rule: in an NSViewRepresentable, never pin subviews with Auto Layout to the root view; lay them out in `layout()` and return the proposal from `sizeThatFits`.

## 2026-11-09 Printing a document to PDF never finished

Symptom: the self-test hung at the first invoice; no PDF was written.
Cause: `NSPrintOperation.runModal` on an offscreen WKWebView's window never returns, and `run()` needs a visible window.
Fix: `DocumentPrinter` captures the page with `WKWebView.pdf(configuration:)` as one tall page and cuts it into Letter pages with Core Graphics, breaking between blocks it measured in the page.
Rule: never use NSPrintOperation for a view that is not on screen; make the PDF with `pdf(configuration:)` and paginate it yourself.

## 2026-11-09 A fresh library failed to open after the shop columns

Symptom: every new library failed at migration v7-search with "no such column: c.isShop".
Cause: the search sources leave the shop out with `c.isShop = 0`, but v7 installs its triggers and fills the index from the current sources, before v9 adds the column. Editing a shared source changed what an old migration does.
Fix: `SearchIndex.sources(version:)`; v7 installs version 1, v9 adds the columns and then calls `reinstall(db, version: 2)`.
Rule: a migration installs the search sources of its own version; a change to a source is a new version and a new migration that calls `reinstall`. Never make an old migration depend on code that later changes.

## 2026-11-09 French UI strings with English punctuation spacing

Symptom: Settings read « quotidiennes; celles… » and « Abandonner ce client? », with no space before ; and ?.
Cause: translations written by hand without the French spacing rules; nothing checked them.
Fix: a sweep of Localizable.xcstrings: a narrow no-break space (U+202F) before ; ! ?, a no-break space (U+00A0) before : and inside « ».
Rule: every French string gets U+202F before ; ! ? and U+00A0 before : and inside « »; add them when the string is written, never a plain space or none.

## 2026-11-09 A sale invoice printed the repair warranty

Symptom: the invoice for a sold Game Boy Color read "90-day warranty on the parts and labour of this repair".
Cause: the footer printed the warranty on every invoice; until sales, every invoice was for a repair.
Fix: the warranty prints only on invoices with a repair.
Rule: when a document kind gains a new use (a sale, not a repair), reread every line it prints for wording that assumes the old use.

## CI failed since S-031: "extra argument in call" in App.swift

- Symptom: `swift test` on the GitHub macOS runner failed at `.commands { … }` with "extra argument in call", while local builds passed. Unnoticed for six milestones.
- Cause: the scene's `.commands` builder had eleven children; the runner's older SDK builds at most ten per builder.
- Fix: the four standard command sets (Sidebar, Import from iPhone, Toolbar, Find) sit in one `Group`.
- Rule: keep any result builder at ten children or fewer, and check CI (`gh run list`) after each push, not only at release.

## 2026-11-09 The Docker server stopped at start: EACCES on /data/token

- Symptom: `docker run … -v benchlog-data:/data benchlog-server` exited at once with "EACCES: permission denied, open '/data/token'". Found the first time the image ran (OrbStack), after 2.0.0 shipped.
- Cause: the image had no `/data` folder, so Docker created the volume owned by root, and the server runs as `node`.
- Fix: the Dockerfile creates `/data` owned by `node` before `VOLUME`; a new named volume copies that ownership. The README says how to make a host folder writable.
- Rule: a Dockerfile that runs as a non-root user creates and chowns its volume folders, and the image is run once (`docker run`, health, restart) before a release that ships it.

## 2026-12-24 Android: part prices read "¤15.00"

- Symptom: on the Parts page, prices showed "¤" in place of "$" once the app's language was set to English or French in Settings.
- Cause: the price was formatted for `Locale.getDefault()`; the app's own language ("en", "fr") names no country, so it has no currency.
- Fix: the currency comes from the business's country, in the app's language.
- Rule: money is formatted with the business's country, never with the language's locale alone; test with the language set in the app, not only the phone's.
