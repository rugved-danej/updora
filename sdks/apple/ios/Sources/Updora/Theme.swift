#if canImport(SwiftUI)
import SwiftUI

public enum SheetStyle: String, CaseIterable, Sendable {
    case fullDialog = "FULL_DIALOG"
    case bottomSheet = "BOTTOM_SHEET"
}

public enum UpdoraTone: Sendable {
    case accent
    case success
    case warning
    case error
    case neutral
}

public struct UpdoraColors: Sendable {
    public let isDark: Bool
    public let background: Color
    public let surface: Color
    public let surfaceElevated: Color
    public let outline: Color
    public let onBackground: Color
    public let onSurfaceVariant: Color
    public let accent: Color
    public let onAccent: Color
    public let accentContainer: Color
    public let onAccentContainer: Color
    public let track: Color
    public let success: Color
    public let successContainer: Color
    public let warning: Color
    public let warningContainer: Color
    public let error: Color
    public let errorContainer: Color

    public init(
        isDark: Bool,
        background: Color,
        surface: Color,
        surfaceElevated: Color,
        outline: Color,
        onBackground: Color,
        onSurfaceVariant: Color,
        accent: Color,
        onAccent: Color,
        accentContainer: Color,
        onAccentContainer: Color,
        track: Color,
        success: Color,
        successContainer: Color,
        warning: Color,
        warningContainer: Color,
        error: Color,
        errorContainer: Color
    ) {
        self.isDark = isDark
        self.background = background
        self.surface = surface
        self.surfaceElevated = surfaceElevated
        self.outline = outline
        self.onBackground = onBackground
        self.onSurfaceVariant = onSurfaceVariant
        self.accent = accent
        self.onAccent = onAccent
        self.accentContainer = accentContainer
        self.onAccentContainer = onAccentContainer
        self.track = track
        self.success = success
        self.successContainer = successContainer
        self.warning = warning
        self.warningContainer = warningContainer
        self.error = error
        self.errorContainer = errorContainer
    }

    public static func obsidian(accent: Color = .white) -> UpdoraColors {
        UpdoraColors(
            isDark: true,
            background: Color(hex: 0x080808),
            surface: Color(hex: 0x111113),
            surfaceElevated: Color(hex: 0x18181B),
            outline: Color(hex: 0x27272A),
            onBackground: Color(hex: 0xFAFAFA),
            onSurfaceVariant: Color(hex: 0xA1A1AA),
            accent: accent,
            onAccent: Color(hex: 0x080808),
            accentContainer: accent.opacity(0.14),
            onAccentContainer: accent,
            track: Color(hex: 0x27272A),
            success: Color(hex: 0x22C55E),
            successContainer: Color(hex: 0x22C55E).opacity(0.16),
            warning: Color(hex: 0xF59E0B),
            warningContainer: Color(hex: 0xF59E0B).opacity(0.16),
            error: Color(hex: 0xEF4444),
            errorContainer: Color(hex: 0xEF4444).opacity(0.16)
        )
    }

    public static func light(accent: Color = Color(hex: 0x0A0A0B)) -> UpdoraColors {
        UpdoraColors(
            isDark: false,
            background: Color(hex: 0xF8F9FA),
            surface: Color(hex: 0xFFFFFF),
            surfaceElevated: Color(hex: 0xF1F3F5),
            outline: Color(hex: 0xE2E8F0),
            onBackground: Color(hex: 0x0A0A0B),
            onSurfaceVariant: Color(hex: 0x64748B),
            accent: accent,
            onAccent: Color(hex: 0xFFFFFF),
            accentContainer: accent.opacity(0.12),
            onAccentContainer: accent,
            track: Color(hex: 0xE2E8F0),
            success: Color(hex: 0x16A34A),
            successContainer: Color(hex: 0x16A34A).opacity(0.14),
            warning: Color(hex: 0xD97706),
            warningContainer: Color(hex: 0xD97706).opacity(0.14),
            error: Color(hex: 0xDC2626),
            errorContainer: Color(hex: 0xDC2626).opacity(0.14)
        )
    }

    public func containerColor(for tone: UpdoraTone) -> Color {
        switch tone {
        case .accent: return accentContainer
        case .success: return successContainer
        case .warning: return warningContainer
        case .error: return errorContainer
        case .neutral: return surfaceElevated
        }
    }

    public func contentColor(for tone: UpdoraTone) -> Color {
        switch tone {
        case .accent: return onAccentContainer
        case .success: return success
        case .warning: return warning
        case .error: return error
        case .neutral: return onSurfaceVariant
        }
    }
}

public struct UpdoraShapes: Sendable {
    public let bannerCorner: CGFloat
    public let cardCorner: CGFloat
    public let sectionCorner: CGFloat
    public let progressRingSize: CGFloat
    public let progressStrokeWidth: CGFloat
    public let progressWavelength: CGFloat
    public let sheetStyle: SheetStyle

    public init(
        bannerCorner: CGFloat = 22,
        cardCorner: CGFloat = 20,
        sectionCorner: CGFloat = 18,
        progressRingSize: CGFloat = 220,
        progressStrokeWidth: CGFloat = 10,
        progressWavelength: CGFloat = 30,
        sheetStyle: SheetStyle = .fullDialog
    ) {
        self.bannerCorner = bannerCorner
        self.cardCorner = cardCorner
        self.sectionCorner = sectionCorner
        self.progressRingSize = progressRingSize
        self.progressStrokeWidth = progressStrokeWidth
        self.progressWavelength = progressWavelength
        self.sheetStyle = sheetStyle
    }
}

public struct UpdoraStrings: Sendable {
    public var updateAvailableTitle: String
    public var downloadingTitle: String
    public var readyToInstallTitle: String
    public var installingTitle: String
    public var installFailedTitle: String
    public var updateCompletedTitle: String
    public var changelogTitle: String
    public var downloadAction: String
    public var installAction: String
    public var cancelAction: String
    public var minimizeAction: String
    public var closeAction: String
    public var retryAction: String
    public var releasePageAction: String

    public init(
        updateAvailableTitle: String = "Update available",
        downloadingTitle: String = "Downloading update",
        readyToInstallTitle: String = "Ready to install",
        installingTitle: String = "Installing update",
        installFailedTitle: String = "Update failed",
        updateCompletedTitle: String = "Update completed",
        changelogTitle: String = "Changelog",
        downloadAction: String = "Download",
        installAction: String = "Install",
        cancelAction: String = "Cancel",
        minimizeAction: String = "Minimize",
        closeAction: String = "Close",
        retryAction: String = "Retry",
        releasePageAction: String = "Release page"
    ) {
        self.updateAvailableTitle = updateAvailableTitle
        self.downloadingTitle = downloadingTitle
        self.readyToInstallTitle = readyToInstallTitle
        self.installingTitle = installingTitle
        self.installFailedTitle = installFailedTitle
        self.updateCompletedTitle = updateCompletedTitle
        self.changelogTitle = changelogTitle
        self.downloadAction = downloadAction
        self.installAction = installAction
        self.cancelAction = cancelAction
        self.minimizeAction = minimizeAction
        self.closeAction = closeAction
        self.retryAction = retryAction
        self.releasePageAction = releasePageAction
    }
}

public extension Color {
    init(hex: UInt32, opacity: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: opacity)
    }

    init?(hexString: String) {
        let clean = hexString.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "#", with: "")
        guard clean.count == 6, let value = UInt32(clean, radix: 16) else { return nil }
        self.init(hex: value)
    }
}
#endif
