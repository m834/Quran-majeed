import XCTest

/// Walks through the main screens on a simulator and keeps a screenshot of each for the App Store listing.
final class StoreScreenshots: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = false
        app.launch()
        let ready = app.buttons["Open the Quran"].waitForExistence(timeout: 30)
        XCTAssertTrue(ready, "Hub did not open; app state \(app.state.rawValue)")
    }

    private func shot(_ name: String, wait: TimeInterval = 1.5) {
        Thread.sleep(forTimeInterval: wait)
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    private func tap(_ label: String) {
        let e = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", label)).firstMatch
        XCTAssertTrue(e.waitForExistence(timeout: 10), "No button \(label)")
        e.tap()
    }

    private func openQuran() { app.buttons["Open the Quran"].tap() }

    func testHubAndAbout() {
        shot("01-hub")
        tap("About")
        XCTAssertTrue(app.staticTexts["About"].waitForExistence(timeout: 5))
        shot("09-about")
    }

    func testReaderAndMushaf() {
        openQuran()
        shot("02-quran-home")
        tap("Mulk")
        XCTAssertTrue(app.buttons["Mushaf view"].waitForExistence(timeout: 10))
        shot("03-translation")
        tap("Mushaf view")
        XCTAssertTrue(app.buttons["Translation view"].waitForExistence(timeout: 10))
        shot("04-mushaf", wait: 4)
        tap("Reading settings")
        shot("05-settings")
    }

    func testSearch() {
        openQuran()
        tap("Search")
        let field = app.textFields.firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 5))
        field.tap()
        field.typeText("mercy")
        XCTAssertFalse(app.staticTexts["No ayahs found for “mercy”"].waitForExistence(timeout: 3))
        shot("06-search")
    }

    func testHifz() {
        openQuran()
        tap("Hifz")
        XCTAssertTrue(app.buttons["Back"].waitForExistence(timeout: 10))
        shot("07-hifz")
        tap("Test yourself")
        shot("08-self-test")
    }
}
