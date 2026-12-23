import Foundation
import Updora
import UpdoraDesktop

let release = ReleaseAsset(
    version: "1.2.0",
    tag: "v1.2.0",
    name: "MyApp-1.2.0-arm64.dmg",
    downloadUrl: URL(string: "https://example.com/MyApp-1.2.0-arm64.dmg"),
    pageUrl: URL(string: "https://github.com/rugved-danej/updora/releases"),
    sizeBytes: 18_500_000,
    sha256: nil,
    notes: "### Features\n- Unified macOS, Windows, and Linux Desktop UI",
    isPrerelease: false,
    publishedAt: "2026-12-23T08:00:00Z"
)
let entry = MarkdownChangelogParser.fromReleaseNotes(release)
print("Updora macOS Example: v\(entry.version) (\(Int(DesktopDefaults.windowWidth))x\(Int(DesktopDefaults.windowHeight)))")

#if canImport(SwiftUI) && os(macOS)
import SwiftUI

struct SampleMacApp: View {
    var body: some View {
        UpdoraDesktopWindow(
            appName: "Updora macOS Sample",
            currentVersion: "1.0.0",
            release: release,
            entries: [entry],
            themeMode: .dark,
            onDownload: {},
            onDismiss: {}
        )
    }
}
#endif
