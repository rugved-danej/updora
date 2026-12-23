import Foundation

public enum UpdateStage: Equatable, Sendable {
    case idle
    case checking
    case available
    case upToDate
    case downloading
    case readyToInstall
    case installing
    case installed
    case failed
}

public struct UpdoraSoundConfig: Sendable {
    public let onUpdateAvailable: (@Sendable () -> Void)?
    public let onUpdateCompleted: (@Sendable () -> Void)?

    public init(
        onUpdateAvailable: (@Sendable () -> Void)? = nil,
        onUpdateCompleted: (@Sendable () -> Void)? = nil
    ) {
        self.onUpdateAvailable = onUpdateAvailable
        self.onUpdateCompleted = onUpdateCompleted
    }
}

#if canImport(SwiftUI)
import SwiftUI

/// Top in-app update notification matching Android's `UpdateInAppNotification`.
public struct UpdoraInAppNotification: View {
    public let visible: Bool
    public let release: ReleaseAsset?
    public let onClick: () -> Void
    public let onDismiss: () -> Void
    public let durationSeconds: Double
    public let colors: UpdoraColors
    public let shapes: UpdoraShapes
    public let strings: UpdoraStrings

    public init(
        visible: Bool,
        release: ReleaseAsset?,
        onClick: @escaping () -> Void,
        onDismiss: @escaping () -> Void,
        durationSeconds: Double = 6.0,
        colors: UpdoraColors = .obsidian(),
        shapes: UpdoraShapes = UpdoraShapes(),
        strings: UpdoraStrings = UpdoraStrings()
    ) {
        self.visible = visible
        self.release = release
        self.onClick = onClick
        self.onDismiss = onDismiss
        self.durationSeconds = durationSeconds
        self.colors = colors
        self.shapes = shapes
        self.strings = strings
    }

    public var body: some View {
        Group {
            if visible, let release {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(colors.accentContainer)
                            .frame(width: 40, height: 40)
                        Image(systemName: "arrow.down.circle.fill")
                            .font(.system(size: 19, weight: .semibold))
                            .foregroundColor(colors.onAccentContainer)
                    }

                    VStack(alignment: .leading, spacing: 2) {
                        Text("\(strings.updateAvailableTitle) · v\(release.version)")
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(colors.onBackground)
                            .lineLimit(1)
                        Text(release.isPrerelease ? "Pre-release · Tap to update" : "Tap to review & update")
                            .font(.caption)
                            .foregroundColor(colors.onSurfaceVariant)
                            .lineLimit(1)
                    }
                    Spacer()

                    Button(action: onDismiss) {
                        Image(systemName: "xmark")
                            .font(.caption.weight(.bold))
                            .foregroundColor(colors.onSurfaceVariant)
                            .frame(width: 28, height: 28)
                    }
                    .buttonStyle(.plain)
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
                .background(colors.surfaceElevated)
                .clipShape(RoundedRectangle(cornerRadius: shapes.bannerCorner))
                .overlay(
                    RoundedRectangle(cornerRadius: shapes.bannerCorner)
                        .stroke(colors.outline, lineWidth: 1)
                )
                .shadow(color: .black.opacity(0.32), radius: 14, y: 6)
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .contentShape(Rectangle())
                .onTapGesture(perform: onClick)
                .transition(.move(edge: .top).combined(with: .opacity))
                .task(id: release.version) {
                    guard durationSeconds > 0 else { return }
                    try? await Task.sleep(nanoseconds: UInt64(durationSeconds * 1_000_000_000))
                    if !Task.isCancelled {
                        onDismiss()
                    }
                }
            }
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.85), value: visible)
    }
}

/// Floating pill dock when the update sheet is minimized during an active update.
public struct UpdoraFloatingDock: View {
    public let stage: UpdateStage
    public let release: ReleaseAsset?
    public let downloadedBytes: Int64
    public let totalBytes: Int64
    public let onClick: () -> Void
    public let onCancelDownload: (() -> Void)?
    public let colors: UpdoraColors

    public init(
        stage: UpdateStage,
        release: ReleaseAsset?,
        downloadedBytes: Int64,
        totalBytes: Int64,
        onClick: @escaping () -> Void,
        onCancelDownload: (() -> Void)? = nil,
        colors: UpdoraColors = .obsidian()
    ) {
        self.stage = stage
        self.release = release
        self.downloadedBytes = downloadedBytes
        self.totalBytes = totalBytes
        self.onClick = onClick
        self.onCancelDownload = onCancelDownload
        self.colors = colors
    }

    private var isActive: Bool {
        stage == .downloading || stage == .installing || stage == .readyToInstall
    }

    private var progress: Double? {
        guard totalBytes > 0 else { return nil }
        return Double(downloadedBytes) / Double(totalBytes)
    }

    private var label: String {
        let ver = release.map { "v\($0.version)" } ?? "Update"
        switch stage {
        case .downloading:
            if let p = progress {
                return "Downloading \(ver) · \(Int(p * 100))%"
            }
            return "Downloading \(ver) · \(formatBytes(downloadedBytes))"
        case .readyToInstall:
            return "\(ver) ready to install"
        case .installing:
            return "Installing \(ver)..."
        default:
            return ver
        }
    }

    public var body: some View {
        Group {
            if isActive {
                HStack(spacing: 10) {
                    ZStack {
                        Circle()
                            .fill(colors.accentContainer)
                            .frame(width: 32, height: 32)
                        if stage == .downloading {
                            WavyProgressRing(
                                progress: progress,
                                accentColor: colors.accent,
                                trackColor: colors.track,
                                strokeWidth: 3,
                                wavelength: 10
                            )
                            .frame(width: 28, height: 28)
                        } else {
                            Image(systemName: "arrow.down.app.fill")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundColor(colors.onAccentContainer)
                        }
                    }

                    Text(label)
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(colors.onBackground)
                        .lineLimit(1)

                    if stage == .downloading, let onCancelDownload {
                        Button(action: onCancelDownload) {
                            Image(systemName: "xmark")
                                .font(.caption.weight(.bold))
                                .foregroundColor(colors.onSurfaceVariant)
                                .frame(width: 28, height: 28)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.leading, 10)
                .padding(.trailing, (stage == .downloading && onCancelDownload != nil) ? 8 : 16)
                .padding(.vertical, 8)
                .background(colors.surfaceElevated)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                .shadow(color: .black.opacity(0.32), radius: 12, y: 4)
                .contentShape(Capsule())
                .onTapGesture(perform: onClick)
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.spring(response: 0.35, dampingFraction: 0.85), value: isActive)
    }
}

/// Full-screen or swipe-to-dismiss Bottom Sheet update dialog matching Android's `UpdateSheetDialog`.
public struct UpdoraSheet: View {
    public let appName: String
    public let currentVersion: String
    public let stage: UpdateStage
    public let release: ReleaseAsset?
    public let entries: [ChangelogEntry]
    public let downloadedBytes: Int64
    public let totalBytes: Int64
    public let errorMessage: String?
    public let colors: UpdoraColors
    public let shapes: UpdoraShapes
    public let strings: UpdoraStrings
    public let onDownload: () -> Void
    public let onInstall: () -> Void
    public let onRetry: () -> Void
    public let onCancelDownload: (() -> Void)?
    public let onMinimize: (() -> Void)?
    public let onDismiss: () -> Void

    @State private var dragOffset: CGFloat = 0

    public init(
        appName: String,
        currentVersion: String,
        stage: UpdateStage = .available,
        release: ReleaseAsset?,
        entries: [ChangelogEntry],
        downloadedBytes: Int64 = 0,
        totalBytes: Int64 = 0,
        errorMessage: String? = nil,
        colors: UpdoraColors = .obsidian(),
        shapes: UpdoraShapes = UpdoraShapes(),
        strings: UpdoraStrings = UpdoraStrings(),
        onDownload: @escaping () -> Void,
        onInstall: @escaping () -> Void = {},
        onRetry: @escaping () -> Void = {},
        onCancelDownload: (() -> Void)? = nil,
        onMinimize: (() -> Void)? = nil,
        onDismiss: @escaping () -> Void
    ) {
        self.appName = appName
        self.currentVersion = currentVersion
        self.stage = stage
        self.release = release
        self.entries = entries
        self.downloadedBytes = downloadedBytes
        self.totalBytes = totalBytes
        self.errorMessage = errorMessage
        self.colors = colors
        self.shapes = shapes
        self.strings = strings
        self.onDownload = onDownload
        self.onInstall = onInstall
        self.onRetry = onRetry
        self.onCancelDownload = onCancelDownload
        self.onMinimize = onMinimize
        self.onDismiss = onDismiss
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
        ZStack(alignment: shapes.sheetStyle == .bottomSheet ? .bottom : .center) {
            if shapes.sheetStyle == .bottomSheet {
                Color.black.opacity(0.45)
                    .ignoresSafeArea()
                    .onTapGesture {
                        if isActiveUpdate, let onMinimize { onMinimize() } else { onDismiss() }
                    }
            }

            VStack(spacing: 0) {
                if shapes.sheetStyle == .bottomSheet {
                    Capsule()
                        .fill(colors.outline)
                        .frame(width: 36, height: 4)
                        .padding(.top, 10)
                        .padding(.bottom, 2)
                }

                // Header matching Android's UpdateSheetContent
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
                        let ver = release?.version ?? currentVersion
                        Text("\(appName) · v\(ver)")
                            .font(.subheadline)
                            .foregroundColor(colors.onSurfaceVariant)
                    }

                    Spacer()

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
                .padding(.horizontal, 20)
                .padding(.vertical, 14)

                // Body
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
                                    strokeWidth: shapes.progressStrokeWidth,
                                    wavelength: shapes.progressWavelength
                                )
                                .frame(width: shapes.progressRingSize, height: shapes.progressRingSize)

                                VStack(spacing: 4) {
                                    if let p = progress {
                                        Text("\(Int(p * 100))%")
                                            .font(.largeTitle.weight(.bold))
                                            .foregroundColor(colors.onBackground)
                                    }
                                    Text(knownTotal ? "\(formatBytes(downloadedBytes)) / \(formatBytes(totalBytes))" : formatBytes(downloadedBytes))
                                        .font(.subheadline.weight(.medium))
                                        .foregroundColor(colors.onSurfaceVariant)
                                }
                            }
                            Spacer()
                        }
                    case .installing:
                        VStack(spacing: 16) {
                            Spacer()
                            Image(systemName: "app.badge.checkmark")
                                .font(.system(size: 56))
                                .foregroundColor(colors.accent)
                            Text(strings.installingTitle)
                                .font(.headline.weight(.bold))
                                .foregroundColor(colors.onBackground)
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
                            Spacer()
                        }
                    case .failed:
                        VStack(spacing: 12) {
                            Spacer()
                            Text(errorMessage ?? "Unable to update")
                                .font(.subheadline)
                                .foregroundColor(colors.error)
                                .padding(16)
                                .frame(maxWidth: .infinity)
                                .background(colors.errorContainer)
                                .clipShape(RoundedRectangle(cornerRadius: 16))
                                .padding(.horizontal, 20)
                            Spacer()
                        }
                    default:
                        ChangelogTimelineView(
                            currentVersion: currentVersion,
                            targetVersion: release?.version,
                            entries: entries,
                            colors: colors,
                            shapes: shapes
                        )
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                // Footer buttons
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
                            Text(strings.retryAction)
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
                            let ctaTitle = release.sizeBytes > 0
                                ? "\(strings.downloadAction) · \(formatBytes(release.sizeBytes))"
                                : strings.downloadAction
                            Button(action: onDownload) {
                                Label(ctaTitle, systemImage: "arrow.down.circle.fill")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(colors.onAccent)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 52)
                                    .background(colors.accent)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                .padding(.horizontal, 20)
                .padding(.vertical, 14)
            }
            .frame(maxWidth: shapes.sheetStyle == .bottomSheet ? 720 : .infinity)
            .frame(maxHeight: shapes.sheetStyle == .bottomSheet ? 680 : .infinity)
            .background(colors.background)
            .clipShape(
                RoundedRectangle(cornerRadius: shapes.sheetStyle == .bottomSheet ? shapes.cardCorner + 8 : 0)
            )
            .offset(y: shapes.sheetStyle == .bottomSheet ? max(0, dragOffset) : 0)
            .gesture(
                DragGesture()
                    .onChanged { value in
                        guard shapes.sheetStyle == .bottomSheet else { return }
                        dragOffset = max(0, value.translation.height)
                    }
                    .onEnded { value in
                        guard shapes.sheetStyle == .bottomSheet else { return }
                        if value.translation.height >= 120 {
                            if isActiveUpdate, let onMinimize { onMinimize() } else { onDismiss() }
                        }
                        withAnimation(.spring()) { dragOffset = 0 }
                    }
            )
        }
    }
}
#endif
