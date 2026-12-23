import Foundation

public struct SemVer: Comparable, Equatable, Sendable {
    public let major: Int
    public let minor: Int
    public let patch: Int
    public let prerelease: [String]

    public init(_ raw: String) {
        let stripped = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            .drop(while: { $0 == "v" || $0 == "V" })
            .split(separator: "+", maxSplits: 1, omittingEmptySubsequences: false)[0]
        let parts = stripped.split(separator: "-", maxSplits: 1, omittingEmptySubsequences: false)
        let core = parts[0].split(separator: ".").map { Int($0) ?? 0 }
        self.major = core.count > 0 ? core[0] : 0
        self.minor = core.count > 1 ? core[1] : 0
        self.patch = core.count > 2 ? core[2] : 0
        if parts.count > 1 && !parts[1].isEmpty {
            self.prerelease = parts[1].split(separator: ".").map(String.init)
        } else {
            self.prerelease = []
        }
    }

    public var isPrerelease: Bool { !prerelease.isEmpty }

    public var normalized: String {
        let base = "\(major).\(minor).\(patch)"
        return prerelease.isEmpty ? base : "\(base)-\(prerelease.joined(separator: "."))"
    }

    public static func < (lhs: SemVer, rhs: SemVer) -> Bool {
        if lhs.major != rhs.major { return lhs.major < rhs.major }
        if lhs.minor != rhs.minor { return lhs.minor < rhs.minor }
        if lhs.patch != rhs.patch { return lhs.patch < rhs.patch }
        if lhs.prerelease.isEmpty != rhs.prerelease.isEmpty {
            return !lhs.prerelease.isEmpty
        }
        for i in 0..<max(lhs.prerelease.count, rhs.prerelease.count) {
            if i >= lhs.prerelease.count { return true }
            if i >= rhs.prerelease.count { return false }
            let a = lhs.prerelease[i]
            let b = rhs.prerelease[i]
            if a == b { continue }
            switch (Int(a), Int(b)) {
            case let (ai?, bi?): return ai < bi
            case (_?, nil): return true
            case (nil, _?): return false
            default: return a < b
            }
        }
        return false
    }

    public static func isNewer(_ candidate: String, than current: String) -> Bool {
        SemVer(candidate) > SemVer(current)
    }
}
