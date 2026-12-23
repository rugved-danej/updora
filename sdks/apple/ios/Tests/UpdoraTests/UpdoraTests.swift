import XCTest
@testable import Updora

final class UpdoraTests: XCTestCase {
    func testSemVerOrderingAndNormalization() {
        let alpha = SemVer("v1.0.0-alpha.1+build.5")
        let beta = SemVer("1.0.0-beta.2")
        let stable = SemVer("1.0.0")
        let minor = SemVer("1.2.0")

        XCTAssertTrue(alpha < beta)
        XCTAssertTrue(beta < stable)
        XCTAssertTrue(stable < minor)
        XCTAssertEqual(alpha.normalized, "1.0.0-alpha.1")
        XCTAssertTrue(SemVer.isNewer("v1.2.0", than: "1.0.0"))
        XCTAssertFalse(SemVer.isNewer("1.0.0-alpha.1", than: "1.0.0"))
    }

    func testChangelogParserParsesSecurityAndBreaking() {
        let md = """
        # Changelog

        ## [2.1.0] (2026-12-23)

        ### Security
        - Hardened signature verification
        ### Breaking Changes
        - Removed deprecated config fields
        """
        let entries = MarkdownChangelogParser.parse(md)
        XCTAssertEqual(entries.count, 1)
        XCTAssertEqual(entries[0].version, "2.1.0")
        XCTAssertEqual(entries[0].date, "2026-12-23")
        XCTAssertEqual(SectionKind.classify(entries[0].sections[0].category), .security)
        XCTAssertEqual(SectionKind.classify(entries[0].sections[1].category), .breaking)
    }

    func testRelativeReleaseDateFormatting() {
        let now = Date(timeIntervalSince1970: 1_798_012_800) // 2026-12-23T08:00:00Z
        let sameMinute = formatReleaseDate("2026-12-23T07:59:45Z", now: now, locale: Locale(identifier: "en_US_POSIX"))
        XCTAssertTrue(sameMinute.hasPrefix("Just now ·"))

        let twoDaysAgo = formatReleaseDate("2026-12-21", now: now, locale: Locale(identifier: "en_US_POSIX"))
        XCTAssertTrue(twoDaysAgo.hasPrefix("2 days ago ·"))
    }

    func testExtensionHostDiscoversJsonPluginInCustomDirectory() throws {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("updora_ios_ext_\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: tempDir) }

        let pluginFile = tempDir.appendingPathComponent("custom.updora.json")
        let json = """
        {
          "id": "custom-ios-plugin",
          "name": "Custom Plugin",
          "version": "1.0.0",
          "strings": { "updateAvailableTitle": "Plugin Update" }
        }
        """
        try json.write(to: pluginFile, atomically: true, encoding: .utf8)

        let host = UpdoraExtensionHost(directory: tempDir)
        let ctx = UpdoraExtensionContext(currentVersion: "1.0.0", extensionsDirectory: tempDir)
        host.reload(context: ctx)

        XCTAssertEqual(host.allExtensions.count, 1)
        XCTAssertEqual(host.allExtensions[0].id, "custom-ios-plugin")
        XCTAssertEqual(host.allExtensions[0].overrideTitle("Update available"), "Plugin Update")
    }
}
