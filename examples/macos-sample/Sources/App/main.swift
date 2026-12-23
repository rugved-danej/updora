import Foundation
import Updora
import UpdoraDesktop

let sampleCurrentVersion = "1.0.0"
let sampleRelease = ReleaseAsset(
    version: "1.2.0",
    tag: "v1.2.0",
    name: "MyApp-1.2.0-arm64.dmg",
    downloadUrl: URL(string: "https://example.com/MyApp-1.2.0-arm64.dmg"),
    pageUrl: URL(string: "https://github.com/rugved-danej/updora/releases"),
    sizeBytes: 18_500_000,
    sha256: nil,
    notes: """
    ### Features
    - Unified macOS, Windows, and Linux Desktop UI
    - Animated wavy circular progress ring and floating dock
    ### Security
    - Verified SHA-256 downloads
    """,
    isPrerelease: false,
    publishedAt: "2026-12-23T08:00:00Z"
)
let sampleEntry = MarkdownChangelogParser.fromReleaseNotes(sampleRelease)

if CommandLine.arguments.contains("--cli") {
    print("Updora macOS Example: v\(sampleEntry.version) (\(Int(DesktopDefaults.windowWidth))x\(Int(DesktopDefaults.windowHeight)))")
    exit(0)
}

#if canImport(AppKit) && canImport(SwiftUI) && os(macOS)
import AppKit
import SwiftUI

struct SampleMacRoot: View {
    @State private var stage: UpdateStage = .available
    @State private var downloadedBytes: Int64 = 0
    @State private var minimized = false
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
                minimized = false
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
        minimized = false
        downloadedBytes = 0
        stage = .available
    }

    var body: some View {
        ZStack {
            UpdoraColors.obsidian().background.ignoresSafeArea()
            if minimized {
                UpdoraDesktopDock(
                    stage: stage,
                    release: sampleRelease,
                    downloadedBytes: downloadedBytes,
                    totalBytes: sampleRelease.sizeBytes,
                    onClick: { minimized = false },
                    onCancelDownload: cancelDownload,
                    colors: .obsidian()
                )
            } else {
                UpdoraDesktopWindow(
                    appName: "Updora macOS Sample",
                    currentVersion: sampleCurrentVersion,
                    stage: stage,
                    release: sampleRelease,
                    entries: [sampleEntry],
                    downloadedBytes: downloadedBytes,
                    totalBytes: sampleRelease.sizeBytes,
                    themeMode: .dark,
                    onDownload: startDownload,
                    onInstall: { stage = .installing },
                    onRetry: startDownload,
                    onCancelDownload: cancelDownload,
                    onMinimize: { minimized = true },
                    onDismiss: { NSApp.terminate(nil) }
                )
            }
        }
        .frame(width: DesktopDefaults.windowWidth, height: DesktopDefaults.windowHeight)
    }
}

final class SampleAppDelegate: NSObject, NSApplicationDelegate, NSWindowDelegate {
    var window: NSWindow?

    func applicationDidFinishLaunching(_ notification: Notification) {
        let contentView = SampleMacRoot()
        let hosting = NSHostingView(rootView: contentView)
        let win = NSWindow(
            contentRect: NSRect(x: 0, y: 0, width: DesktopDefaults.windowWidth, height: DesktopDefaults.windowHeight),
            styleMask: [.titled, .closable, .miniaturizable],
            backing: .buffered,
            defer: false
        )
        win.title = "Updora macOS Sample"
        win.contentView = hosting
        win.center()
        win.delegate = self
        win.makeKeyAndOrderFront(nil)
        self.window = win
        NSApp.activate(ignoringOtherApps: true)
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        true
    }
}

let app = NSApplication.shared
let delegate = SampleAppDelegate()
app.delegate = delegate
app.setActivationPolicy(.regular)
app.run()
#else
print("Updora macOS Example: v\(sampleEntry.version) (\(Int(DesktopDefaults.windowWidth))x\(Int(DesktopDefaults.windowHeight)))")
#endif
