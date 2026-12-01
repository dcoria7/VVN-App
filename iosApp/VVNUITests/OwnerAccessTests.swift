import XCTest

final class OwnerAccessTests: XCTestCase {
    func testOwnerEntryAndReturnToMore() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "1"
        app.launch()
        let more = app.tabBars.buttons["Más"]
        XCTAssertTrue(more.waitForExistence(timeout: 15))
        more.tap()
        let entry = app.buttons["owner-entry"]
        XCTAssertTrue(entry.waitForExistence(timeout: 10))
        entry.tap()
        XCTAssertTrue(app.staticTexts["owner-welcome"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Escanear QR de acceso"].exists)
        let screenshot = XCTAttachment(screenshot: app.screenshot())
        screenshot.name = "owner-access-welcome"; screenshot.lifetime = .keepAlways; add(screenshot)
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(entry.waitForExistence(timeout: 10))
    }
}
