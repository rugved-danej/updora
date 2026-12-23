import Foundation

public struct ReleaseAsset: Sendable {
    public let version: String
    public let tag: String
    public let name: String
    public let downloadUrl: URL?
    public let pageUrl: URL?
    public let sizeBytes: Int64
    public let sha256: String?
    public let notes: String
    public let isPrerelease: Bool
    public let publishedAt: String
}

public enum UpdateCheckResult: Sendable {
    case available(ReleaseAsset, [ChangelogEntry])
    case upToDate([ChangelogEntry])
    case failed(Error)
}

public final class UpdoraClient: Sendable {
    private let owner: String?
    private let repo: String?
    private let manifestUrl: URL?
    private let stableBranch: String
    private let prereleaseBranch: String
    private let changelogPath: String
    private let changelogMode: ChangelogMode
    private let session: URLSession

    public init(
        owner: String,
        repo: String,
        stableBranch: String = "main",
        prereleaseBranch: String = "dev",
        changelogPath: String = "CHANGELOG.md",
        changelogMode: ChangelogMode = .auto,
        session: URLSession = .shared
    ) {
        self.owner = owner
        self.repo = repo
        self.manifestUrl = nil
        self.stableBranch = stableBranch
        self.prereleaseBranch = prereleaseBranch
        self.changelogPath = changelogPath
        self.changelogMode = changelogMode
        self.session = session
    }

    public init(
        manifestUrl: URL,
        changelogMode: ChangelogMode = .auto,
        session: URLSession = .shared
    ) {
        self.owner = nil
        self.repo = nil
        self.manifestUrl = manifestUrl
        self.stableBranch = "main"
        self.prereleaseBranch = "dev"
        self.changelogPath = "CHANGELOG.md"
        self.changelogMode = changelogMode
        self.session = session
    }

    public func check(
        currentVersion: String,
        includePrereleases: Bool = false
    ) async -> UpdateCheckResult {
        do {
            if let manifestUrl {
                return try await checkManifest(manifestUrl, currentVersion: currentVersion)
            }
            guard let owner, let repo else {
                return .upToDate([])
            }
            let releases = try await fetchGitHubReleases(
                owner: owner,
                repo: repo,
                includePrereleases: includePrereleases
            )
            let latest = releases.max { SemVer($0.version) < SemVer($1.version) }
            let entries = try await loadChangelog(
                owner: owner,
                repo: repo,
                releases: releases,
                latest: latest,
                includePrereleases: includePrereleases
            )
            if let latest, SemVer.isNewer(latest.version, than: currentVersion) {
                return .available(latest, entries)
            }
            return .upToDate(entries)
        } catch {
            return .failed(error)
        }
    }

    private func fetchGitHubReleases(
        owner: String,
        repo: String,
        includePrereleases: Bool
    ) async throws -> [ReleaseAsset] {
        let url = URL(string: "https://api.github.com/repos/\(owner)/\(repo)/releases?per_page=15")!
        var req = URLRequest(url: url)
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        req.setValue("Updora-iOS/1.0", forHTTPHeaderField: "User-Agent")
        let (data, _) = try await session.data(for: req)
        let json = try JSONSerialization.jsonObject(with: data) as? [[String: Any]] ?? []
        return json.compactMap { obj in
            if (obj["draft"] as? Bool) == true { return nil }
            let pre = (obj["prerelease"] as? Bool) == true
            if !includePrereleases && pre { return nil }
            guard let tag = obj["tag_name"] as? String, !tag.isEmpty else { return nil }
            let assets = obj["assets"] as? [[String: Any]] ?? []
            let preferred = assets.first {
                let name = ($0["name"] as? String ?? "").lowercased()
                return name.hasSuffix(".ipa") || name.hasSuffix(".dmg") || name.hasSuffix(".zip")
            } ?? assets.first
            let dl = (preferred?["browser_download_url"] as? String).flatMap(URL.init(string:))
            let page = (obj["html_url"] as? String).flatMap(URL.init(string:))
            let digest = (preferred?["digest"] as? String)?.replacingOccurrences(of: "sha256:", with: "")
            return ReleaseAsset(
                version: SemVer(tag).normalized,
                tag: tag,
                name: preferred?["name"] as? String ?? "",
                downloadUrl: dl,
                pageUrl: page,
                sizeBytes: (preferred?["size"] as? NSNumber)?.int64Value ?? 0,
                sha256: digest,
                notes: (obj["body"] as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines),
                isPrerelease: pre,
                publishedAt: String((obj["published_at"] as? String ?? "").prefix(10))
            )
        }
    }

    private func loadChangelog(
        owner: String,
        repo: String,
        releases: [ReleaseAsset],
        latest: ReleaseAsset?,
        includePrereleases: Bool
    ) async throws -> [ChangelogEntry] {
        switch changelogMode {
        case .releaseNotesOnly:
            return releases.map(MarkdownChangelogParser.fromReleaseNotes)
        case .markdownOnly:
            return await fetchMarkdownChangelog(owner: owner, repo: repo, pre: includePrereleases)
        case .auto:
            let md = await fetchMarkdownChangelog(owner: owner, repo: repo, pre: includePrereleases)
            if !md.isEmpty { return md }
            if let latest { return [MarkdownChangelogParser.fromReleaseNotes(latest)] }
            return releases.map(MarkdownChangelogParser.fromReleaseNotes)
        }
    }

    private func fetchMarkdownChangelog(owner: String, repo: String, pre: Bool) async -> [ChangelogEntry] {
        let branch = pre ? prereleaseBranch : stableBranch
        guard let url = URL(string: "https://raw.githubusercontent.com/\(owner)/\(repo)/\(branch)/\(changelogPath)") else {
            return []
        }
        guard let (data, resp) = try? await session.data(from: url),
              (resp as? HTTPURLResponse)?.statusCode == 200,
              let text = String(data: data, encoding: .utf8) else {
            return []
        }
        return MarkdownChangelogParser.parse(text)
    }

    private func checkManifest(_ url: URL, currentVersion: String) async throws -> UpdateCheckResult {
        let (data, _) = try await session.data(from: url)
        let obj = try JSONSerialization.jsonObject(with: data) as? [String: Any] ?? [:]
        let platforms = obj["platforms"] as? [String: Any]
        let ios = platforms?["ios"] as? [String: Any]
        let version = (ios?["version"] as? String) ?? (obj["version"] as? String) ?? ""
        let rawUrl = (ios?["url"] as? String) ?? (obj["url"] as? String) ?? ""
        let page = (ios?["pageUrl"] as? String) ?? (obj["pageUrl"] as? String) ?? rawUrl
        let notes = (ios?["notes"] as? String) ?? (obj["description"] as? String) ?? ""
        let asset = ReleaseAsset(
            version: SemVer(version).normalized,
            tag: version,
            name: (ios?["name"] as? String) ?? "",
            downloadUrl: URL(string: rawUrl),
            pageUrl: URL(string: page),
            sizeBytes: (ios?["sizeBytes"] as? NSNumber)?.int64Value ?? 0,
            sha256: ios?["sha256"] as? String,
            notes: notes,
            isPrerelease: SemVer(version).isPrerelease,
            publishedAt: (obj["publishedAt"] as? String) ?? ""
        )
        let entries = [MarkdownChangelogParser.fromReleaseNotes(asset)]
        if !version.isEmpty && SemVer.isNewer(version, than: currentVersion) {
            return .available(asset, entries)
        }
        return .upToDate(entries)
    }
}
