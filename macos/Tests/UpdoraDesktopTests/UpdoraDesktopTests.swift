import XCTest
@testable import UpdoraDesktop
import Updora

final class UpdoraDesktopTests: XCTestCase {
    func testDesktopDefaultsMatchCrossPlatformDesktopSpec() {
        XCTAssertEqual(DesktopDefaults.preferredExtensions, [".dmg", ".pkg", ".zip"])
        XCTAssertEqual(DesktopDefaults.windowWidth, 520)
        XCTAssertEqual(DesktopDefaults.windowHeight, 660)
        XCTAssertEqual(DesktopThemeMode.allCases.count, 2)
    }

    func testClientAndReleaseAssetShareRelativeDateAndSemVerLogic() {
        let now = Date(timeIntervalSince1970: 1_798_012_800)
        let formatted = formatReleaseDate("2026-12-23T07:50:00Z", now: now, locale: Locale(identifier: "en_US_POSIX"))
        XCTAssertTrue(formatted.hasPrefix("10m ago ·"))
        XCTAssertTrue(SemVer.isNewer("2.0.0", than: "1.9.9"))
    }
}
