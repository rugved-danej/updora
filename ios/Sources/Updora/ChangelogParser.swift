import Foundation

public enum ChangelogMode: String, Sendable {
    case auto
    case markdownOnly
    case releaseNotesOnly
}

public struct ChangelogSection: Identifiable, Sendable {
    public let id = UUID()
    public let category: String
    public let items: [String]

    public init(category: String, items: [String]) {
        self.category = category
        self.items = items
    }
}

public struct ChangelogEntry: Identifiable, Sendable {
    public let id = UUID()
    public let version: String
    public let date: String
    public let isPrerelease: Bool
    public let sections: [ChangelogSection]
    public let rawNotes: String

    public init(version: String, date: String, isPrerelease: Bool, sections: [ChangelogSection], rawNotes: String) {
        self.version = version
        self.date = date
        self.isPrerelease = isPrerelease
        self.sections = sections
        self.rawNotes = rawNotes
    }
}

public enum MarkdownChangelogParser {
    private static let headerRegex = try! NSRegularExpression(
        pattern: #"^#{1,2}\s+\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?"#
    )

    public static func parse(_ markdown: String) -> [ChangelogEntry] {
        var entries: [ChangelogEntry] = []
        var currentVersion: String?
        var currentDate = ""
        var currentCategory = "Changes"
        var sections: [(String, [String])] = []
        var rawLines: [String] = []

        func appendItem(_ category: String, _ item: String) {
            if let idx = sections.firstIndex(where: { $0.0 == category }) {
                sections[idx].1.append(item)
            } else {
                sections.append((category, [item]))
            }
        }

        func flush() {
            guard let version = currentVersion else { return }
            let built = sections.filter { !$0.1.isEmpty }.map { ChangelogSection(category: $0.0, items: $0.1) }
            let sem = SemVer(version)
            entries.append(
                ChangelogEntry(
                    version: sem.normalized,
                    date: currentDate,
                    isPrerelease: sem.isPrerelease,
                    sections: built,
                    rawNotes: rawLines.joined(separator: "\n").trimmingCharacters(in: .whitespacesAndNewlines)
                )
            )
            currentVersion = nil
            currentDate = ""
            currentCategory = "Changes"
            sections = []
            rawLines = []
        }

        for line in markdown.split(separator: "\n", omittingEmptySubsequences: false).map(String.init) {
            let trimmed = line.trimmingCharacters(in: .whitespaces)
            let range = NSRange(trimmed.startIndex..<trimmed.endIndex, in: trimmed)
            if let match = headerRegex.firstMatch(in: trimmed, range: range),
               let verRange = Range(match.range(at: 1), in: trimmed) {
                flush()
                currentVersion = String(trimmed[verRange])
                if let dateRange = Range(match.range(at: 2), in: trimmed) {
                    currentDate = String(trimmed[dateRange])
                }
                continue
            }
            guard currentVersion != nil else { continue }
            rawLines.append(line)
            if trimmed.hasPrefix("### ") {
                currentCategory = String(trimmed.dropFirst(4)).trimmingCharacters(in: .whitespaces)
            } else if trimmed.hasPrefix("- ") || trimmed.hasPrefix("* ") {
                let item = String(trimmed.dropFirst(2)).trimmingCharacters(in: .whitespaces)
                if !item.isEmpty { appendItem(currentCategory, item) }
            }
        }
        flush()
        return entries
    }

    public static func fromReleaseNotes(_ release: ReleaseAsset) -> ChangelogEntry {
        var sections: [(String, [String])] = []
        var currentCategory = "Highlights"

        func appendItem(_ category: String, _ item: String) {
            if let idx = sections.firstIndex(where: { $0.0 == category }) {
                sections[idx].1.append(item)
            } else {
                sections.append((category, [item]))
            }
        }

        for line in release.notes.split(separator: "\n", omittingEmptySubsequences: false).map(String.init) {
            let trimmed = line.trimmingCharacters(in: .whitespaces)
            if trimmed.hasPrefix("### ") {
                currentCategory = String(trimmed.dropFirst(4)).trimmingCharacters(in: .whitespaces)
            } else if trimmed.hasPrefix("- ") || trimmed.hasPrefix("* ") {
                let item = String(trimmed.dropFirst(2)).trimmingCharacters(in: .whitespaces)
                if !item.isEmpty { appendItem(currentCategory, item) }
            }
        }

        let built: [ChangelogSection]
        if !sections.isEmpty {
            built = sections.map { ChangelogSection(category: $0.0, items: $0.1) }
        } else if !release.notes.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            built = [ChangelogSection(category: "Release Notes", items: [release.notes.trimmingCharacters(in: .whitespacesAndNewlines)])]
        } else {
            built = []
        }

        return ChangelogEntry(
            version: release.version,
            date: release.publishedAt,
            isPrerelease: release.isPrerelease,
            sections: built,
            rawNotes: release.notes
        )
    }
}
