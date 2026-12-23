import Foundation
import Updora

let currentVersion = "1.0.0"
let candidate = "1.2.0"

let sampleNotes = """
### Features
- Unified obsidian Dark and Light themes
- Wavy circular progress ring and floating dock
### Security
- Verified SHA-256 stream downloads
"""
let sampleRelease = ReleaseAsset(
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
let sampleEntry = MarkdownChangelogParser.fromReleaseNotes(sampleRelease)

#if canImport(SwiftUI) && os(iOS)
import SwiftUI

struct SampleIosView: View {
    @State private var stage: UpdateStage = .available
    @State private var showSheet = true
    @State private var showTopNotice = false
    @State private var downloadedBytes: Int64 = 0
    @State private var timer: Timer?

    private func startDownload() {
        timer?.invalidate()
        downloadedBytes = 0
        stage = .downloading
        let total = sampleRelease.sizeBytes
        timer = Timer.scheduledTimer(withTimeInterval: 0.12, repeats: true) { t in
            let next = min(total, downloadedBytes + total / 25)
            downloadedBytes = next
            if next >= total {
                t.invalidate()
                timer = nil
                showSheet = true
                stage = .installing
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.9) {
                    stage = .installed
                }
            }
        }
    }

    private func cancelDownload() {
        timer?.invalidate()
        timer = nil
        downloadedBytes = 0
        stage = .available
    }

    var body: some View {
        ZStack {
            UpdoraColors.obsidian().background.ignoresSafeArea()

            VStack(spacing: 14) {
                Text("Updora iOS Sample")
                    .font(.title2.weight(.bold))
                    .foregroundColor(UpdoraColors.obsidian().onBackground)
                Button("Show Update Sheet") {
                    showSheet = true
                    showTopNotice = false
                }
                .buttonStyle(.borderedProminent)
            }

            VStack {
                UpdoraInAppNotification(
                    visible: showTopNotice && !showSheet,
                    release: sampleRelease,
                    onClick: { showTopNotice = false; showSheet = true },
                    onDismiss: { showTopNotice = false }
                )
                Spacer()
                if !showSheet && (stage == .downloading || stage == .installing) {
                    UpdoraFloatingDock(
                        stage: stage,
                        release: sampleRelease,
                        downloadedBytes: downloadedBytes,
                        totalBytes: sampleRelease.sizeBytes,
                        onClick: { showSheet = true },
                        onCancelDownload: cancelDownload
                    )
                    .padding(.bottom, 20)
                }
            }

            if showSheet {
                UpdoraSheet(
                    appName: "Updora iOS Sample",
                    currentVersion: currentVersion,
                    stage: stage,
                    release: sampleRelease,
                    entries: [sampleEntry],
                    downloadedBytes: downloadedBytes,
                    totalBytes: sampleRelease.sizeBytes,
                    colors: .obsidian(),
                    shapes: UpdoraShapes(sheetStyle: .bottomSheet),
                    onDownload: startDownload,
                    onInstall: { stage = .installing },
                    onRetry: startDownload,
                    onCancelDownload: cancelDownload,
                    onMinimize: { showSheet = false },
                    onDismiss: { showSheet = false; showTopNotice = stage == .available }
                )
            }
        }
    }
}

struct SampleIosApp: App {
    var body: some Scene {
        WindowGroup {
            SampleIosView()
        }
    }
}

SampleIosApp.main()
#else
print("Updora iOS Example")
print("Current: v\(currentVersion) | Update available: \(SemVer.isNewer(candidate, than: currentVersion))")
print("Parsed \(sampleEntry.sections.count) changelog sections for v\(sampleEntry.version)")
#endif
