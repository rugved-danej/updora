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
}

#if canImport(SwiftUI) && os(macOS)
import SwiftUI

public typealias UpdoraDesktopToast = UpdoraInAppNotification
public typealias UpdoraDesktopDock = UpdoraFloatingDock

/// Unified Desktop Update Window for macOS (identical layout, tokens, wavy ring,
/// interactive filter pills, top toast, and floating dock shared with Windows & Linux).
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

    @State private var selectedFilter: SectionKind?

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
        self.themeMode = themeMode
        self.strings = strings
        self.onDownload = onDownload
        self.onInstall = onInstall
        self.onRetry = onRetry
        self.onCancelDownload = onCancelDownload
        self.onMinimize = onMinimize
        self.onDismiss = onDismiss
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

    private var summaryCounts: [(SectionKind, Int)] {
        var counts: [SectionKind: Int] = [:]
        for entry in entries {
            for section in entry.sections {
                let kind = SectionKind.classify(section.category)
                counts[kind, default: 0] += section.items.count
            }
        }
        let ordered: [SectionKind] = [.features, .fixes, .security, .breaking, .performance, .improvements]
        return ordered.compactMap { kind in
            guard let n = counts[kind], n > 0 else { return nil }
            return (kind, n)
        }
    }

    private var filteredEntries: [ChangelogEntry] {
        guard let filter = selectedFilter else { return entries }
        return entries.compactMap { entry in
            let matching = entry.sections.filter { SectionKind.classify($0.category) == filter }
            guard !matching.isEmpty else { return nil }
            return ChangelogEntry(
                version: entry.version,
                date: entry.date,
                isPrerelease: entry.isPrerelease,
                sections: matching,
                rawNotes: entry.rawNotes
            )
        }
    }

    public var body: some View {
        VStack(spacing: 0) {
            // Unified Desktop Window Header
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(colors.accentContainer)
                        .frame(width: 44, height: 44)
                    Image(systemName: "arrow.down.circle.fill")
                        .font(.system(size: 20, weight: .semibold))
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
                        .frame(width: 30, height: 30)
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 16)

            Divider().overlay(colors.outline)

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
                                strokeWidth: 9,
                                wavelength: 28
                            )
                            .frame(width: 180, height: 180)

                            VStack(spacing: 4) {
                                if let p = progress {
                                    Text("\(Int(p * 100))%")
                                        .font(.title.weight(.bold))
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
                    VStack(spacing: 14) {
                        Spacer()
                        Image(systemName: "arrow.triangle.2.circlepath.circle.fill")
                            .font(.system(size: 52))
                            .foregroundColor(colors.accent)
                        Text(strings.installingTitle)
                            .font(.headline.weight(.bold))
                            .foregroundColor(colors.onBackground)
                        Spacer()
                    }
                case .installed:
                    VStack(spacing: 14) {
                        Spacer()
                        ZStack {
                            Circle()
                                .fill(colors.successContainer)
                                .frame(width: 78, height: 78)
                            Image(systemName: "checkmark")
                                .font(.system(size: 32, weight: .bold))
                                .foregroundColor(colors.success)
                        }
                        Text(strings.updateCompletedTitle)
                            .font(.headline.weight(.bold))
                            .foregroundColor(colors.onBackground)
                        Spacer()
                    }
                case .failed:
                    VStack {
                        Spacer()
                        Text(errorMessage ?? "Update failed")
                            .font(.subheadline)
                            .foregroundColor(colors.error)
                            .padding(16)
                            .frame(maxWidth: .infinity)
                            .background(colors.errorContainer)
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                            .padding(.horizontal, 20)
                        Spacer()
                    }
                default:
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            if let release, !entries.isEmpty {
                                desktopSummaryCard(targetVersion: release.version)
                            }
                            ForEach(Array(filteredEntries.enumerated()), id: \.element.id) { idx, entry in
                                desktopReleaseCard(entry: entry, isFirst: idx == 0)
                            }
                        }
                        .padding(20)
                    }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            Divider().overlay(colors.outline)

            // Footer
            HStack(spacing: 10) {
                switch stage {
                case .downloading:
                    Button {
                        if let onMinimize { onMinimize() } else { onDismiss() }
                    } label: {
                        Text(strings.minimizeAction)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(colors.onBackground)
                            .frame(maxWidth: .infinity)
                            .frame(height: 40)
                            .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                    }
                    .buttonStyle(.plain)

                    if let onCancelDownload {
                        Button(action: onCancelDownload) {
                            Text(strings.cancelAction)
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(colors.error)
                                .frame(maxWidth: .infinity)
                                .frame(height: 40)
                                .overlay(Capsule().stroke(colors.error.opacity(0.5), lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                case .readyToInstall:
                    Button(action: onInstall) {
                        Text(strings.installAction)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(colors.onAccent)
                            .frame(maxWidth: .infinity)
                            .frame(height: 42)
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
                            .frame(height: 40)
                            .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                case .failed:
                    Button(action: onRetry) {
                        Text(strings.retryAction)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(colors.onAccent)
                            .frame(maxWidth: .infinity)
                            .frame(height: 42)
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
                            Text(label)
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(colors.onAccent)
                                .frame(maxWidth: .infinity)
                                .frame(height: 42)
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
        .frame(width: DesktopDefaults.windowWidth, height: DesktopDefaults.windowHeight)
        .background(colors.background)
        .clipShape(RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(colors.outline, lineWidth: 1))
    }

    @ViewBuilder
    private func desktopSummaryCard(targetVersion: String) -> some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                if !currentVersion.isEmpty {
                    Text("v\(currentVersion.trimmingCharacters(in: CharacterSet(charactersIn: "v")))")
                        .font(.caption.weight(.semibold))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(colors.surfaceElevated)
                        .foregroundColor(colors.onSurfaceVariant)
                        .clipShape(Capsule())
                    Image(systemName: "arrow.right")
                        .font(.caption.weight(.bold))
                        .foregroundColor(colors.onSurfaceVariant)
                }
                Text("v\(targetVersion.trimmingCharacters(in: CharacterSet(charactersIn: "v")))")
                    .font(.caption.weight(.semibold))
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(colors.accentContainer)
                    .foregroundColor(colors.onAccentContainer)
                    .clipShape(Capsule())
            }

            Text(entries.count == 1 ? "1 new release" : "\(entries.count) new releases")
                .font(.subheadline.weight(.bold))
                .foregroundColor(colors.onBackground)

            UpdoraFlowLayout(spacing: 6) {
                ForEach(summaryCounts, id: \.0.id) { kind, count in
                    let isSelected = selectedFilter == kind
                    Button {
                        selectedFilter = isSelected ? nil : kind
                    } label: {
                        Text("\(count) \(kind.pluralLabel(count))")
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(colors.surfaceElevated)
                            .foregroundColor(isSelected ? colors.accent : colors.onSurfaceVariant)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(isSelected ? colors.accent : colors.outline, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }
                if selectedFilter != nil {
                    Button {
                        selectedFilter = nil
                    } label: {
                        Text("Clear")
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(colors.accentContainer)
                            .foregroundColor(colors.onAccentContainer)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(16)
        .background(colors.surface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(colors.outline, lineWidth: 1))
    }

    @ViewBuilder
    private func desktopReleaseCard(entry: ChangelogEntry, isFirst: Bool) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Text("v\(entry.version)")
                    .font(.headline.weight(.bold))
                    .foregroundColor(colors.onBackground)
                if isFirst {
                    Text("Latest")
                        .font(.caption2.weight(.semibold))
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(colors.accentContainer)
                        .foregroundColor(colors.onAccentContainer)
                        .clipShape(Capsule())
                }
                Spacer()
                if !entry.date.isEmpty {
                    Text(formatReleaseDate(entry.date))
                        .font(.caption)
                        .foregroundColor(colors.onSurfaceVariant)
                }
            }
            ForEach(entry.sections) { section in
                VStack(alignment: .leading, spacing: 4) {
                    Text(SectionKind.classify(section.category).title)
                        .font(.caption.weight(.bold))
                        .foregroundColor(colors.onSurfaceVariant)
                    ForEach(section.items, id: \.self) { item in
                        Text("• \(item)")
                            .font(.subheadline)
                            .foregroundColor(colors.onBackground.opacity(0.92))
                    }
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(colors.surface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(colors.outline, lineWidth: 1))
    }
}
#endif
