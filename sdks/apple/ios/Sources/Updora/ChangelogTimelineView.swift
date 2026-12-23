import Foundation
#if canImport(SwiftUI)
import SwiftUI
#endif

public enum SectionKind: String, CaseIterable, Sendable, Identifiable {
    case features
    case fixes
    case security
    case breaking
    case performance
    case improvements
    case other

    public var id: String { rawValue }

    public var title: String {
        switch self {
        case .features: return "Features"
        case .fixes: return "Bug Fixes"
        case .security: return "Security"
        case .breaking: return "Breaking"
        case .performance: return "Performance"
        case .improvements: return "Improvements"
        case .other: return "Notes"
        }
    }

    public func pluralLabel(_ count: Int) -> String {
        switch self {
        case .features: return count == 1 ? "feature" : "features"
        case .fixes: return count == 1 ? "fix" : "fixes"
        case .security: return count == 1 ? "patch" : "patches"
        case .breaking: return count == 1 ? "breaking change" : "breaking changes"
        case .performance: return "perf"
        case .improvements: return count == 1 ? "improvement" : "improvements"
        case .other: return count == 1 ? "note" : "notes"
        }
    }

    public var symbolName: String {
        switch self {
        case .features: return "sparkles"
        case .fixes: return "ladybug.fill"
        case .security: return "shield.fill"
        case .breaking: return "exclamationmark.triangle.fill"
        case .performance: return "gauge.with.dots.needle.67percent"
        case .improvements: return "slider.horizontal.3"
        case .other: return "doc.text"
        }
    }

    public static func classify(_ category: String) -> SectionKind {
        let low = category.lowercased()
        if low.contains("break") || low.contains("remov") || low.contains("deprecat") { return .breaking }
        if low.contains("secur") || low.contains("cve") || low.contains("vuln") || low.contains("privac") { return .security }
        if low.contains("feat") || low.contains("new") || low.contains("added") { return .features }
        if low.contains("fix") || low.contains("bug") { return .fixes }
        if low.contains("perf") || low.contains("speed") { return .performance }
        if low.contains("improv") || low.contains("change") || low.contains("refactor") || low.contains("ui") { return .improvements }
        return .other
    }
}

public func formatReleaseDate(_ raw: String, now: Date = Date(), locale: Locale = .current) -> String {
    let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
    guard !trimmed.isEmpty else { return "" }

    let iso = ISO8601DateFormatter()
    iso.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
    let isoBasic = ISO8601DateFormatter()
    isoBasic.formatOptions = [.withInternetDateTime]

    let parsedInstant = iso.date(from: trimmed) ?? isoBasic.date(from: trimmed)
    let calendar = Calendar.current
    let formatter = DateFormatter()
    formatter.locale = locale
    formatter.dateStyle = .medium
    formatter.timeStyle = .none

    if let instant = parsedInstant {
        let dateText = formatter.string(from: instant)
        let elapsed = now.timeIntervalSince(instant)
        if elapsed >= 0 && elapsed < 86_400 {
            let mins = Int(elapsed / 60)
            let hours = Int(elapsed / 3600)
            let rel = mins < 1 ? "Just now" : (mins < 60 ? "\(mins)m ago" : "\(hours)h ago")
            return "\(rel) · \(dateText)"
        }
        let dayDiff = calendar.dateComponents([.day], from: calendar.startOfDay(for: instant), to: calendar.startOfDay(for: now)).day ?? 999
        return combineRelative(dayDiff: dayDiff, formattedDate: dateText)
    }

    let dayFmt = DateFormatter()
    dayFmt.locale = Locale(identifier: "en_US_POSIX")
    dayFmt.dateFormat = "yyyy-MM-dd"
    guard let dayDate = dayFmt.date(from: String(trimmed.prefix(10))) else {
        return raw
    }
    let dateText = formatter.string(from: dayDate)
    let dayDiff = calendar.dateComponents([.day], from: calendar.startOfDay(for: dayDate), to: calendar.startOfDay(for: now)).day ?? 999
    return combineRelative(dayDiff: dayDiff, formattedDate: dateText)
}

private func combineRelative(dayDiff: Int, formattedDate: String) -> String {
    switch dayDiff {
    case 0: return "Today · \(formattedDate)"
    case 1: return "Yesterday · \(formattedDate)"
    case 2...6: return "\(dayDiff) days ago · \(formattedDate)"
    case 7...29:
        let weeks = dayDiff / 7
        let label = weeks == 1 ? "1 week ago" : "\(weeks) weeks ago"
        return "\(label) · \(formattedDate)"
    default:
        return formattedDate
    }
}

#if canImport(SwiftUI)
public struct ChangelogTimelineView: View {
    public let currentVersion: String
    public let targetVersion: String?
    public let entries: [ChangelogEntry]
    public let colors: UpdoraColors
    public let shapes: UpdoraShapes

    @State private var selectedFilter: SectionKind?

    public init(
        currentVersion: String,
        targetVersion: String?,
        entries: [ChangelogEntry],
        colors: UpdoraColors,
        shapes: UpdoraShapes = UpdoraShapes()
    ) {
        self.currentVersion = currentVersion
        self.targetVersion = targetVersion
        self.entries = entries
        self.colors = colors
        self.shapes = shapes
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
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 18) {
                if let targetVersion, !entries.isEmpty {
                    summaryCard(targetVersion: targetVersion)
                }

                ForEach(Array(filteredEntries.enumerated()), id: \.element.id) { index, entry in
                    releaseRow(entry: entry, isFirst: index == 0, isLast: index == filteredEntries.count - 1)
                }
            }
            .frame(maxWidth: 720)
            .padding(.horizontal, 20)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity)
        }
    }

    private func tone(for kind: SectionKind) -> UpdoraTone {
        switch kind {
        case .features: return .accent
        case .fixes: return .warning
        case .security: return .accent
        case .breaking: return .error
        case .performance: return .success
        case .improvements, .other: return .neutral
        }
    }

    @ViewBuilder
    private func summaryCard(targetVersion: String) -> some View {
        VStack(spacing: 14) {
            HStack(spacing: 10) {
                if !currentVersion.isEmpty {
                    Text("v\(currentVersion.trimmingCharacters(in: CharacterSet(charactersIn: "v")))")
                        .font(.caption.weight(.semibold))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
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
                    .padding(.vertical, 5)
                    .background(colors.accentContainer)
                    .foregroundColor(colors.onAccentContainer)
                    .clipShape(Capsule())
            }

            Text(entries.count == 1 ? "1 new release" : "\(entries.count) new releases")
                .font(.headline.weight(.bold))
                .foregroundColor(colors.onBackground)

            if !summaryCounts.isEmpty {
                UpdoraFlowLayout(spacing: 8) {
                    ForEach(summaryCounts, id: \.0.id) { kind, count in
                        let t = tone(for: kind)
                        let isSelected = selectedFilter == kind
                        let isDimmed = selectedFilter != nil && !isSelected
                        Button {
                            selectedFilter = isSelected ? nil : kind
                        } label: {
                            HStack(spacing: 6) {
                                Image(systemName: kind.symbolName)
                                    .font(.caption.weight(.semibold))
                                Text("\(count) \(kind.pluralLabel(count))")
                                    .font(.caption.weight(.semibold))
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(colors.containerColor(for: t))
                            .foregroundColor(colors.contentColor(for: t))
                            .clipShape(Capsule())
                            .overlay(
                                Capsule()
                                    .stroke(isSelected ? colors.contentColor(for: t) : .clear, lineWidth: 1.5)
                            )
                            .opacity(isDimmed ? 0.45 : 1.0)
                        }
                        .buttonStyle(.plain)
                    }

                    if selectedFilter != nil {
                        Button {
                            selectedFilter = nil
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: "xmark")
                                    .font(.caption2.weight(.bold))
                                Text("Clear")
                                    .font(.caption.weight(.semibold))
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(colors.surfaceElevated)
                            .foregroundColor(colors.onSurfaceVariant)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(colors.outline, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(20)
        .background(colors.surface)
        .clipShape(RoundedRectangle(cornerRadius: shapes.cardCorner))
        .overlay(
            RoundedRectangle(cornerRadius: shapes.cardCorner)
                .stroke(colors.outline, lineWidth: 1)
        )
    }

    @ViewBuilder
    private func releaseRow(entry: ChangelogEntry, isFirst: Bool, isLast: Bool) -> some View {
        HStack(alignment: .top, spacing: 12) {
            VStack(spacing: 0) {
                Circle()
                    .fill(colors.accentContainer)
                    .frame(width: 20, height: 20)
                    .overlay(
                        Circle()
                            .fill(colors.accent)
                            .frame(width: 11, height: 11)
                    )
                if !isLast {
                    Rectangle()
                        .fill(colors.outline)
                        .frame(width: 2)
                        .frame(maxHeight: .infinity)
                }
            }
            .frame(width: 20)

            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 8) {
                    Text("v\(entry.version)")
                        .font(.title3.weight(.bold))
                        .foregroundColor(colors.onBackground)
                    if isFirst {
                        badgeView("Latest", tone: .accent)
                    }
                    if entry.isPrerelease {
                        badgeView("Pre-release", tone: .warning)
                    }
                    if !currentVersion.isEmpty && SemVer(entry.version) == SemVer(currentVersion) {
                        badgeView("Installed", tone: .success)
                    }
                }

                if !entry.date.isEmpty {
                    Text(formatReleaseDate(entry.date))
                        .font(.caption)
                        .foregroundColor(colors.onSurfaceVariant)
                }

                ForEach(entry.sections) { section in
                    let kind = SectionKind.classify(section.category)
                    let t = tone(for: kind)
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 8) {
                            Image(systemName: kind.symbolName)
                                .font(.caption.weight(.bold))
                                .frame(width: 26, height: 26)
                                .background(colors.containerColor(for: t))
                                .foregroundColor(colors.contentColor(for: t))
                                .clipShape(RoundedRectangle(cornerRadius: 8))
                            Text(kind == .other ? section.category : kind.title)
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(colors.onBackground)
                        }

                        ForEach(section.items, id: \.self) { item in
                            HStack(alignment: .top, spacing: 8) {
                                Circle()
                                    .fill(colors.accent.opacity(0.75))
                                    .frame(width: 6, height: 6)
                                    .padding(.top, 6)
                                Text(item)
                                    .font(.subheadline)
                                    .foregroundColor(colors.onBackground.opacity(0.92))
                            }
                        }
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(colors.surface)
                    .clipShape(RoundedRectangle(cornerRadius: shapes.sectionCorner))
                    .overlay(
                        RoundedRectangle(cornerRadius: shapes.sectionCorner)
                            .stroke(colors.outline, lineWidth: 1)
                    )
                }
            }
        }
    }

    private func badgeView(_ text: String, tone: UpdoraTone) -> some View {
        Text(text)
            .font(.caption2.weight(.semibold))
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(colors.containerColor(for: tone))
            .foregroundColor(colors.contentColor(for: tone))
            .clipShape(Capsule())
    }
}

public struct UpdoraFlowLayout: Layout {
    public let spacing: CGFloat

    public init(spacing: CGFloat = 8) {
        self.spacing = spacing
    }

    public func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var rowWidth: CGFloat = 0
        var rowHeight: CGFloat = 0
        var totalWidth: CGFloat = 0
        var totalHeight: CGFloat = 0

        for view in subviews {
            let size = view.sizeThatFits(.unspecified)
            if rowWidth > 0 && rowWidth + spacing + size.width > maxWidth {
                totalWidth = max(totalWidth, rowWidth)
                totalHeight += rowHeight + spacing
                rowWidth = size.width
                rowHeight = size.height
            } else {
                rowWidth = rowWidth == 0 ? size.width : rowWidth + spacing + size.width
                rowHeight = max(rowHeight, size.height)
            }
        }
        totalWidth = max(totalWidth, rowWidth)
        totalHeight += rowHeight
        return CGSize(width: totalWidth, height: totalHeight)
    }

    public func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var rows: [[(LayoutSubviews.Element, CGSize)]] = [[]]
        var rowWidth: CGFloat = 0

        for view in subviews {
            let size = view.sizeThatFits(.unspecified)
            if rowWidth > 0 && rowWidth + spacing + size.width > bounds.width {
                rows.append([(view, size)])
                rowWidth = size.width
            } else {
                rows[rows.count - 1].append((view, size))
                rowWidth = rowWidth == 0 ? size.width : rowWidth + spacing + size.width
            }
        }

        var y = bounds.minY
        for row in rows {
            let totalRowW = row.reduce(CGFloat(0)) { $0 + $1.1.width } + spacing * CGFloat(max(0, row.count - 1))
            var x = bounds.minX + max(0, (bounds.width - totalRowW) / 2)
            let rowH = row.map { $0.1.height }.max() ?? 0
            for (view, size) in row {
                view.place(at: CGPoint(x: x, y: y + (rowH - size.height) / 2), proposal: ProposedViewSize(size))
                x += size.width + spacing
            }
            y += rowH + spacing
        }
    }
}
#endif
