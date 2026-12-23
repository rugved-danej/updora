import Foundation
import Updora

public enum DesktopThemeMode: String, CaseIterable, Sendable {
    case dark
    case light
}

public enum DesktopDefaults {
    public static let preferredExtensions = [".dmg", ".pkg", ".zip"]
    public static let windowWidth: Double = 520
    public static let windowHeight: Double = 660
    public static let minWindowWidth: Double = 320
    public static let minWindowHeight: Double = 420
    public static let maxContentWidth: Double = 720
}

#if canImport(SwiftUI) && os(macOS)
import SwiftUI

public typealias UpdoraDesktopToast = UpdoraInAppNotification
public typealias UpdoraDesktopDock = UpdoraFloatingDock

/// Unified, fully responsive Desktop Update Window for macOS that renders the exact
/// same mobile Updora UI (circular header icon, version-transition summary card,
/// tone-colored filter pills with icons, vertical timeline rail with halo/node dots,
/// section icon cards, relative dates, wavy progress ring, installing/completed/failed
/// stages, top toast, and floating dock) across every window size and monitor resolution.
public struct UpdoraDesktopWindow: View {
    public let appName: String
    public let currentVersion: String
    public let stage: UpdateStage
    public let release: ReleaseAsset?
    public let entries: [ChangelogEntry]
    public let downloadedBytes: Int64
    public let totalBytes: Int64
    public let errorMessage: String?
    public let themeMode: DesktopThemeMode
    public let strings: UpdoraStrings
    public let onDownload: () -> Void
    public let onInstall: () -> Void
    public let onRetry: () -> Void
    public let onCancelDownload: (() -> Void)?
    public let onMinimize: (() -> Void)?
    public let onDismiss: () -> Void
    public let onToggleTheme: (() -> Void)?

    public init(
        appName: String,
        currentVersion: String,
        stage: UpdateStage = .available,
        release: ReleaseAsset?,
        entries: [ChangelogEntry],
        downloadedBytes: Int64 = 0,
        totalBytes: Int64 = 0,
        errorMessage: String? = nil,
        themeMode: DesktopThemeMode = .dark,
        strings: UpdoraStrings = UpdoraStrings(),
        onDownload: @escaping () -> Void,
        onInstall: @escaping () -> Void = {},
        onRetry: @escaping () -> Void = {},
        onCancelDownload: (() -> Void)? = nil,
        onMinimize: (() -> Void)? = nil,
        onDismiss: @escaping () -> Void,
        onToggleTheme: (() -> Void)? = nil
    ) {
        self.appName = appName
        self.currentVersion = currentVersion
        self.stage = stage
        self.release = release
        self.entries = entries
        self.downloadedBytes = downloadedBytes
        self.totalBytes = totalBytes
        self.errorMessage = errorMessage
        self.themeMode = themeMode
        self.strings = strings
        self.onDownload = onDownload
        self.onInstall = onInstall
        self.onRetry = onRetry
        self.onCancelDownload = onCancelDownload
        self.onMinimize = onMinimize
        self.onDismiss = onDismiss
        self.onToggleTheme = onToggleTheme
    }

    private var colors: UpdoraColors {
        themeMode == .dark ? .obsidian() : .light()
    }

    private var isActiveUpdate: Bool {
        stage == .downloading || stage == .installing || stage == .readyToInstall
    }

    private var headerTitle: String {
        switch stage {
        case .downloading: return strings.downloadingTitle
        case .readyToInstall: return strings.readyToInstallTitle
        case .installing: return strings.installingTitle
        case .failed: return strings.installFailedTitle
        case .installed: return strings.updateCompletedTitle
        default: return release != nil ? strings.updateAvailableTitle : strings.changelogTitle
        }
    }

    public var body: some View {
        GeometryReader { geo in
            let horizontalPad: CGFloat = geo.size.width < 420 ? 14 : 20
            let ringSize = min(max(min(geo.size.width, geo.size.height) * 0.42, 128), 220)
            let innerWidth = min(geo.size.width, DesktopDefaults.maxContentWidth)

            ZStack {
                colors.background.ignoresSafeArea()

                VStack(spacing: 0) {
                    // Header matching mobile UpdateSheetContent
                    HStack(spacing: 14) {
                        ZStack {
                            Circle()
                                .fill(colors.accentContainer)
                                .frame(width: 48, height: 48)
                            Image(systemName: "arrow.down.circle.fill")
                                .font(.system(size: 22, weight: .semibold))
                                .foregroundColor(colors.onAccentContainer)
                        }

                        VStack(alignment: .leading, spacing: 2) {
                            Text(headerTitle)
                                .font(.title3.weight(.bold))
                                .foregroundColor(colors.onBackground)
                                .lineLimit(1)
                            let ver = release?.version ?? currentVersion
                            Text("\(appName) · v\(ver)")
                                .font(.subheadline)
                                .foregroundColor(colors.onSurfaceVariant)
                                .lineLimit(1)
                        }

                        Spacer(minLength: 8)

                        if let onToggleTheme {
                            Button(action: onToggleTheme) {
                                Image(systemName: themeMode == .dark ? "sun.max" : "moon")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundColor(colors.onSurfaceVariant)
                                    .frame(width: 34, height: 34)
                                    .background(colors.surfaceElevated)
                                    .clipShape(Circle())
                                    .overlay(Circle().stroke(colors.outline, lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }

                        Button {
                            if isActiveUpdate, let onMinimize { onMinimize() } else { onDismiss() }
                        } label: {
                            Image(systemName: isActiveUpdate ? "chevron.down" : "xmark")
                                .font(.body.weight(.semibold))
                                .foregroundColor(colors.onSurfaceVariant)
                                .frame(width: 34, height: 34)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, horizontalPad)
                    .padding(.vertical, 14)
                    .frame(maxWidth: innerWidth)

                    // Body reusing the exact mobile ChangelogTimelineView & WavyProgressRing
                    Group {
                        switch stage {
                        case .downloading:
                            let knownTotal = totalBytes > 0
                            let progress = knownTotal ? min(max(Double(downloadedBytes) / Double(totalBytes), 0), 1) : nil
                            VStack {
                                Spacer()
                                ZStack {
                                    WavyProgressRing(
                                        progress: progress,
                                        accentColor: colors.accent,
                                        trackColor: colors.track,
                                        strokeWidth: ringSize * 0.048,
                                        wavelength: max(18, ringSize * 0.14)
                                    )
                                    .frame(width: ringSize, height: ringSize)

                                    VStack(spacing: 4) {
                                        if let p = progress {
                                            Text("\(Int(p * 100))%")
                                                .font(.system(size: max(22, ringSize * 0.17), weight: .bold))
                                                .foregroundColor(colors.onBackground)
                                        }
                                        Text(knownTotal ? "\(formatBytes(downloadedBytes)) / \(formatBytes(totalBytes))" : formatBytes(downloadedBytes))
                                            .font(.caption.weight(.medium))
                                            .foregroundColor(colors.onSurfaceVariant)
                                    }
                                }
                                Spacer()
                            }
                        case .installing:
                            VStack(spacing: 16) {
                                Spacer()
                                ZStack {
                                    Circle()
                                        .fill(colors.accentContainer)
                                        .frame(width: 84, height: 84)
                                    Image(systemName: "arrow.triangle.2.circlepath.circle.fill")
                                        .font(.system(size: 46, weight: .semibold))
                                        .foregroundColor(colors.accent)
                                }
                                Text(strings.installingTitle)
                                    .font(.title3.weight(.bold))
                                    .foregroundColor(colors.onBackground)
                                Text("Preparing package...")
                                    .font(.subheadline)
                                    .foregroundColor(colors.onSurfaceVariant)
                                Spacer()
                            }
                        case .installed:
                            VStack(spacing: 16) {
                                Spacer()
                                ZStack {
                                    Circle()
                                        .fill(colors.successContainer)
                                        .frame(width: 84, height: 84)
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 36, weight: .bold))
                                        .foregroundColor(colors.success)
                                }
                                Text(strings.updateCompletedTitle)
                                    .font(.title3.weight(.bold))
                                    .foregroundColor(colors.onBackground)
                                if let ver = release?.version {
                                    Text("Now running v\(ver)")
                                        .font(.subheadline)
                                        .foregroundColor(colors.onSurfaceVariant)
                                }
                                Spacer()
                            }
                        case .failed:
                            VStack {
                                Spacer()
                                HStack(spacing: 12) {
                                    Image(systemName: "exclamationmark.circle")
                                        .foregroundColor(colors.error)
                                    Text(errorMessage ?? "Update failed")
                                        .font(.subheadline)
                                        .foregroundColor(colors.error)
                                }
                                .padding(16)
                                .frame(maxWidth: min(innerWidth - horizontalPad * 2, 560), alignment: .leading)
                                .background(colors.errorContainer)
                                .clipShape(RoundedRectangle(cornerRadius: 16))
                                Spacer()
                            }
                        default:
                            ChangelogTimelineView(
                                currentVersion: currentVersion,
                                targetVersion: release?.version,
                                entries: entries,
                                colors: colors,
                                shapes: UpdoraShapes(sheetStyle: .fullDialog)
                            )
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    // Footer capsule CTAs matching mobile UpdateSheetContent
                    VStack(spacing: 10) {
                        switch stage {
                        case .downloading:
                            HStack(spacing: 10) {
                                Button {
                                    if let onMinimize { onMinimize() } else { onDismiss() }
                                } label: {
                                    Label(strings.minimizeAction, systemImage: "chevron.down")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(colors.onBackground)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 50)
                                        .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                                }
                                .buttonStyle(.plain)

                                if let onCancelDownload {
                                    Button(action: onCancelDownload) {
                                        Label(strings.cancelAction, systemImage: "xmark")
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundColor(colors.error)
                                            .frame(maxWidth: .infinity)
                                            .frame(height: 50)
                                            .overlay(Capsule().stroke(colors.error.opacity(0.5), lineWidth: 1))
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        case .readyToInstall:
                            Button(action: onInstall) {
                                Text(strings.installAction)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(colors.onAccent)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 52)
                                    .background(colors.accent)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        case .installing:
                            EmptyView()
                        case .installed:
                            Button(action: onDismiss) {
                                Text(strings.closeAction)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(colors.onBackground)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 52)
                                    .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        case .failed:
                            Button(action: onRetry) {
                                Label(strings.retryAction, systemImage: "arrow.clockwise")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(colors.onAccent)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 52)
                                    .background(colors.accent)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        default:
                            if let release {
                                let label = release.sizeBytes > 0
                                    ? "\(strings.downloadAction) · \(formatBytes(release.sizeBytes))"
                                    : strings.downloadAction
                                Button(action: onDownload) {
                                    Label(label, systemImage: "arrow.down.circle.fill")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(colors.onAccent)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 52)
                                        .background(colors.accent)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            } else {
                                Button(action: onDismiss) {
                                    Text(strings.closeAction)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(colors.onBackground)
                                        .frame(maxWidth: .infinity)
                                        .frame(height: 52)
                                        .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                    .padding(.horizontal, horizontalPad)
                    .padding(.vertical, 14)
                    .frame(maxWidth: innerWidth)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .frame(
            minWidth: DesktopDefaults.minWindowWidth,
            idealWidth: DesktopDefaults.windowWidth,
            maxWidth: .infinity,
            minHeight: DesktopDefaults.minWindowHeight,
            idealHeight: DesktopDefaults.windowHeight,
            maxHeight: .infinity
        )
    }
}
#endif
