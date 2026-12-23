import Foundation
import Updora

let currentVersion = "1.0.0"
let candidate = "1.2.0"

print("Updora iOS Example")
print("Current: v\(currentVersion) | Update available: \(SemVer.isNewer(candidate, than: currentVersion))")

let sampleNotes = """
### Features
- Unified obsidian Dark and Light themes
- Wavy circular progress ring
### Security
- Verified SHA-256 stream downloads
"""
let release = ReleaseAsset(
    version: candidate,
    tag: "v\(candidate)",
    name: "MyApp-\(candidate).ipa",
    downloadUrl: URL(string: "https://example.com/MyApp-\(candidate).ipa"),
    pageUrl: URL(string: "https://github.com/rugved-danej/updora/releases"),
    sizeBytes: 12_400_000,
    sha256: nil,
    notes: sampleNotes,
    isPrerelease: false,
    publishedAt: "2026-12-23T08:00:00Z"
)

let entry = MarkdownChangelogParser.fromReleaseNotes(release)
print("Parsed \(entry.sections.count) changelog sections for v\(entry.version)")

#if canImport(SwiftUI)
import SwiftUI

struct SampleIosView: View {
    @State private var showSheet = true
    @State private var showTopNotice = true

    var body: some View {
        ZStack(alignment: .top) {
            UpdoraColors.obsidian().background.ignoresSafeArea()
            UpdoraInAppNotification(
                visible: showTopNotice && !showSheet,
                release: release,
                onClick: { showTopNotice = false; showSheet = true },
                onDismiss: { showTopNotice = false }
            )
            if showSheet {
                UpdoraSheet(
                    appName: "Updora iOS Sample",
                    currentVersion: currentVersion,
                    stage: .available,
                    release: release,
                    entries: [entry],
                    colors: .obsidian(),
                    shapes: UpdoraShapes(sheetStyle: .bottomSheet),
                    onDownload: {},
                    onDismiss: { showSheet = false }
                )
            }
        }
    }
}
#endif
