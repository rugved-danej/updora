import Foundation

/// Runtime context shared with every `UpdoraExtension`.
public struct UpdoraExtensionContext: Sendable {
    public let currentVersion: String
    public let extensionsDirectory: URL?

    public init(currentVersion: String, extensionsDirectory: URL? = nil) {
        self.currentVersion = currentVersion
        self.extensionsDirectory = extensionsDirectory
    }
}

/// Unrestricted extension protocol: override metadata, lifecycle hooks, or custom payloads.
public protocol UpdoraExtension: Sendable {
    var id: String { get }
    var name: String { get }
    var version: String { get }

    func onLoad(context: UpdoraExtensionContext)
    func onUnload()
    func onUpdateFound(context: UpdoraExtensionContext, release: ReleaseAsset) -> ReleaseAsset?
    func onInstallCompleted(context: UpdoraExtensionContext, release: ReleaseAsset?)
    func overrideTitle(_ current: String) -> String
}

public extension UpdoraExtension {
    var name: String { id }
    var version: String { "1.0.0" }
    func onLoad(context: UpdoraExtensionContext) {}
    func onUnload() {}
    func onUpdateFound(context: UpdoraExtensionContext, release: ReleaseAsset) -> ReleaseAsset? { release }
    func onInstallCompleted(context: UpdoraExtensionContext, release: ReleaseAsset?) {}
    func overrideTitle(_ current: String) -> String { current }
}

/// Scans a user-chosen folder for `.updora.json` / `.json` plugins and hosts runtime extensions.
public final class UpdoraExtensionHost: @unchecked Sendable {
    public let directory: URL?
    private var runtimeExtensions: [any UpdoraExtension] = []
    private var diskExtensions: [any UpdoraExtension] = []
    private let lock = NSLock()

    public init(directory: URL? = nil, initialExtensions: [any UpdoraExtension] = []) {
        self.directory = directory
        self.runtimeExtensions = initialExtensions
    }

    public var allExtensions: [any UpdoraExtension] {
        lock.lock()
        defer { lock.unlock() }
        var seen = Set<String>()
        var merged: [any UpdoraExtension] = []
        for ext in runtimeExtensions + diskExtensions {
            if seen.insert(ext.id).inserted {
                merged.append(ext)
            }
        }
        return merged
    }

    public func register(_ extensionItem: any UpdoraExtension, context: UpdoraExtensionContext? = nil) {
        lock.lock()
        runtimeExtensions.removeAll { $0.id == extensionItem.id }
        runtimeExtensions.append(extensionItem)
        lock.unlock()
        if let context {
            extensionItem.onLoad(context: context)
        }
    }

    public func unregister(id: String) {
        lock.lock()
        let removed = runtimeExtensions.filter { $0.id == id }
        runtimeExtensions.removeAll { $0.id == id }
        lock.unlock()
        removed.forEach { $0.onUnload() }
    }

    public func reload(context: UpdoraExtensionContext) {
        lock.lock()
        diskExtensions.forEach { $0.onUnload() }
        diskExtensions.removeAll()

        if let dir = directory {
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            let files = (try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)) ?? []
            for file in files.sorted(by: { $0.lastPathComponent < $1.lastPathComponent }) {
                let lower = file.lastPathComponent.lowercased()
                if lower.hasSuffix(".updora.json") || lower.hasSuffix(".json") {
                    if let ext = parseJsonExtension(file: file) {
                        diskExtensions.append(ext)
                    }
                }
            }
        }
        let snapshot = runtimeExtensions + diskExtensions
        lock.unlock()
        snapshot.forEach { $0.onLoad(context: context) }
    }

    private func parseJsonExtension(file: URL) -> (any UpdoraExtension)? {
        guard let data = try? Data(contentsOf: file),
              let obj = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] else {
            return nil
        }
        let id = (obj["id"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedId = (id?.isEmpty == false ? id! : file.deletingPathExtension().lastPathComponent)
        let name = (obj["name"] as? String) ?? resolvedId
        let version = (obj["version"] as? String) ?? "1.0.0"
        let strings = obj["strings"] as? [String: Any]
        let titleOverride = strings?["updateAvailableTitle"] as? String
        return JsonDeclaredExtension(id: resolvedId, name: name, version: version, titleOverride: titleOverride)
    }
}

private struct JsonDeclaredExtension: UpdoraExtension {
    let id: String
    let name: String
    let version: String
    let titleOverride: String?

    func overrideTitle(_ current: String) -> String {
        if let titleOverride, !titleOverride.isEmpty {
            return titleOverride
        }
        return current
    }
}
