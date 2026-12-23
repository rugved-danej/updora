import Foundation
#if canImport(CryptoKit)
import CryptoKit
#endif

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

    public init(
        version: String,
        tag: String,
        name: String,
        downloadUrl: URL? = nil,
        pageUrl: URL? = nil,
        sizeBytes: Int64 = 0,
        sha256: String? = nil,
        notes: String = "",
        isPrerelease: Bool = false,
        publishedAt: String = ""
    ) {
        self.version = version
        self.tag = tag
        self.name = name
        self.downloadUrl = downloadUrl
        self.pageUrl = pageUrl
        self.sizeBytes = sizeBytes
        self.sha256 = sha256
        self.notes = notes
        self.isPrerelease = isPrerelease
        self.publishedAt = publishedAt
    }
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
        includePrereleases: Bool = false,
        preferredExtensions: [String] = [".ipa", ".dmg", ".pkg", ".zip"]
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
                includePrereleases: includePrereleases,
                preferredExtensions: preferredExtensions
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
        includePrereleases: Bool,
        preferredExtensions: [String]
    ) async throws -> [ReleaseAsset] {
        let url = URL(string: "https://api.github.com/repos/\(owner)/\(repo)/releases?per_page=15")!
        var req = URLRequest(url: url)
        req.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        req.setValue("Updora/1.0", forHTTPHeaderField: "User-Agent")
        let (data, _) = try await session.data(for: req)
        let json = try JSONSerialization.jsonObject(with: data) as? [[String: Any]] ?? []
        return json.compactMap { obj in
            if (obj["draft"] as? Bool) == true { return nil }
            let pre = (obj["prerelease"] as? Bool) == true
            if !includePrereleases && pre { return nil }
            guard let tag = obj["tag_name"] as? String, !tag.isEmpty else { return nil }
            let assets = obj["assets"] as? [[String: Any]] ?? []
            let preferred = assets.first { asset in
                let name = (asset["name"] as? String ?? "").lowercased()
                return preferredExtensions.contains { ext in name.hasSuffix(ext) }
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
                publishedAt: obj["published_at"] as? String ?? ""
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

    public func downloadAndVerify(
        asset: ReleaseAsset,
        destinationDirectory: URL,
        onProgress: (@Sendable (Int64, Int64) -> Void)? = nil
    ) async throws -> URL {
        guard let url = asset.downloadUrl else {
            throw NSError(domain: "Updora", code: 1, userInfo: [NSLocalizedDescriptionKey: "Missing download URL"])
        }
        try FileManager.default.createDirectory(at: destinationDirectory, withIntermediateDirectories: true)
        let fileName = asset.name.isEmpty ? "update-\(asset.version)" : asset.name
        let dest = destinationDirectory.appendingPathComponent(fileName)
        let part = destinationDirectory.appendingPathComponent("\(fileName).part")
        try? FileManager.default.removeItem(at: part)

        let (bytes, resp) = try await session.bytes(from: url)
        let total = resp.expectedContentLength > 0 ? resp.expectedContentLength : asset.sizeBytes
        FileManager.default.createFile(atPath: part.path, contents: nil)
        let handle = try FileHandle(forWritingTo: part)
        defer { try? handle.close() }

        #if canImport(CryptoKit)
        var hasher = SHA256()
        #endif
        var buffer = Data()
        buffer.reserveCapacity(65536)
        var downloaded: Int64 = 0

        for try await byte in bytes {
            buffer.append(byte)
            if buffer.count >= 65536 {
                try handle.write(contentsOf: buffer)
                #if canImport(CryptoKit)
                hasher.update(data: buffer)
                #endif
                downloaded += Int64(buffer.count)
                onProgress?(downloaded, total)
                buffer.removeAll(keepingCapacity: true)
            }
        }
        if !buffer.isEmpty {
            try handle.write(contentsOf: buffer)
            #if canImport(CryptoKit)
            hasher.update(data: buffer)
            #endif
            downloaded += Int64(buffer.count)
            onProgress?(downloaded, total)
        }

        #if canImport(CryptoKit)
        if let expected = asset.sha256, !expected.isEmpty {
            let actual = hasher.finalize().map { String(format: "%02x", $0) }.joined()
            if actual.lowercased() != expected.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
                try? FileManager.default.removeItem(at: part)
                throw NSError(domain: "Updora", code: 2, userInfo: [NSLocalizedDescriptionKey: "SHA-256 mismatch"])
            }
        }
        #endif

        try? FileManager.default.removeItem(at: dest)
        try FileManager.default.moveItem(at: part, to: dest)
        return dest
    }
}
