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

    private func header(_ text: String) -> XCUIElement {
        app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
    }

    /// The header and the page on screen both have this number. A long page scrolls, so its number
    /// can sit below the screen; pages beside it are off to the left or right.
    private func assertShowing(page: Int) {
        XCTAssertTrue(header("Page \(page)").waitForExistence(timeout: 5), "Header is not on page \(page)")
        Thread.sleep(forTimeInterval: 2)
        shot("12-page-\(page)", wait: 0)
        let window = app.windows.firstMatch.frame
        let numbers = app.staticTexts.matching(identifier: "\(page)").allElementsBoundByIndex
        XCTAssertTrue(numbers.contains { $0.frame.minX >= 0 && $0.frame.maxX <= window.width }, "Page \(page) is not on screen; numbers shown: \(shownNumbers(in: window))")
    }

    private func shownNumbers(in window: CGRect) -> [String] {
        app.staticTexts.matching(NSPredicate(format: "label MATCHES %@", "[0-9]{1,3}")).allElementsBoundByIndex
            .map { "\($0.label) at \(Int($0.frame.midX)),\(Int($0.frame.midY)) in \(Int(window.width))x\(Int(window.height))" }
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
        assertShowing(page: 562)
        shot("04-mushaf")
        // The next page is on the left, as in a printed mushaf.
        app.swipeRight()
        assertShowing(page: 563)
        tap("Reading settings")
        shot("05-settings")
        // A new layout has other page numbers but stays on the same ayah.
        tap("15 lines")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.2)).tap()
        XCTAssertTrue(header("15 lines").waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Al-Mulk"].exists)
        shot("10-indopak-15", wait: 3)
        tap("Reading settings")
        tap("Mushaf Tajweed")
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.2)).tap()
        shot("11-tajweed", wait: 8)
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
