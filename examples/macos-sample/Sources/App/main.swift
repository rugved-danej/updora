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
    - Unified mobile and desktop UI with timeline rail and section cards
    - Responsive layout across compact windows, laptops, tablets, and 4K displays
    - Animated wavy circular progress ring and floating pill dock
    ### Improvements
    - Adaptive spacing and dynamic progress ring scaling on window resize
    ### Security
    - Verified SHA-256 downloads
    """,
    isPrerelease: false,
    publishedAt: "2026-12-23T08:00:00Z"
)
let sampleOlderEntry = ChangelogEntry(
    version: "1.1.1",
    date: "2026-12-21",
    isPrerelease: false,
    sections: [
        ChangelogSection(category: "Bug Fixes", items: ["Fixed window sizing on smaller displays"]),
        ChangelogSection(category: "Performance", items: ["Reduced memory footprint during update checks"])
    ],
    rawNotes: ""
)
let sampleEntries = [MarkdownChangelogParser.fromReleaseNotes(sampleRelease), sampleOlderEntry]

if CommandLine.arguments.contains("--cli") {
    print("Updora macOS Example: v\(sampleRelease.version) (\(Int(DesktopDefaults.windowWidth))x\(Int(DesktopDefaults.windowHeight)))")
    exit(0)
}

#if canImport(AppKit) && canImport(SwiftUI) && os(macOS)
import AppKit
import SwiftUI

struct SampleMacRoot: View {
    @State private var stage: UpdateStage = .available
    @State private var downloadedBytes: Int64 = 0
    @State private var minimized = false
    @State private var showTopToast = true
    @State private var themeMode: DesktopThemeMode = .dark
    @State private var timer: Timer?

    private var colors: UpdoraColors {
        themeMode == .dark ? .obsidian() : .light()
    }

    private func startDownload() {
        timer?.invalidate()
        showTopToast = false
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
        ZStack(alignment: .top) {
            colors.background.ignoresSafeArea()

            if minimized {
                VStack {
                    Spacer()
                    UpdoraDesktopDock(
                        stage: stage,
                        release: sampleRelease,
                        downloadedBytes: downloadedBytes,
                        totalBytes: sampleRelease.sizeBytes,
                        onClick: { minimized = false },
                        onCancelDownload: cancelDownload,
                        colors: colors
                    )
                    .padding(.bottom, 24)
                }
            } else {
                UpdoraDesktopWindow(
                    appName: "Updora macOS Sample",
                    currentVersion: sampleCurrentVersion,
                    stage: stage,
                    release: sampleRelease,
                    entries: sampleEntries,
                    downloadedBytes: downloadedBytes,
                    totalBytes: sampleRelease.sizeBytes,
                    themeMode: themeMode,
                    onDownload: startDownload,
                    onInstall: { stage = .installing },
                    onRetry: startDownload,
                    onCancelDownload: cancelDownload,
                    onMinimize: { minimized = true },
                    onDismiss: { NSApp.terminate(nil) },
                    onToggleTheme: { themeMode = themeMode == .dark ? .light : .dark }
                )
            }

            if !minimized && stage == .available {
                UpdoraDesktopToast(
                    visible: showTopToast,
                    release: sampleRelease,
                    onClick: startDownload,
                    onDismiss: { showTopToast = false },
                    colors: colors
                )
                .frame(maxWidth: DesktopDefaults.maxContentWidth)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

final class SampleAppDelegate: NSObject, NSApplicationDelegate, NSWindowDelegate {
    var window: NSWindow?

    func applicationDidFinishLaunching(_ notification: Notification) {
        let visible = NSScreen.main?.visibleFrame ?? NSRect(x: 0, y: 0, width: 1280, height: 800)
        let width = min(DesktopDefaults.windowWidth, visible.width * 0.9)
        let height = min(DesktopDefaults.windowHeight, visible.height * 0.9)
        let minW = min(DesktopDefaults.minWindowWidth, visible.width * 0.9)
        let minH = min(DesktopDefaults.minWindowHeight, visible.height * 0.9)

        let hosting = NSHostingView(rootView: SampleMacRoot())
        let win = NSWindow(
            contentRect: NSRect(x: 0, y: 0, width: width, height: height),
            styleMask: [.titled, .closable, .miniaturizable, .resizable],
            backing: .buffered,
            defer: false
        )
        win.title = "Updora macOS Sample"
        win.minSize = NSSize(width: minW, height: minH)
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
print("Updora macOS Example: v\(sampleRelease.version) (\(Int(DesktopDefaults.windowWidth))x\(Int(DesktopDefaults.windowHeight)))")
#endif
