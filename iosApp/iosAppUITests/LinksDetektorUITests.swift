import XCTest

final class LinksDetektorUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testTitleSitsBelowTheStatusBar() throws {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.otherElements["detektor-header"].waitForExistence(timeout: 30), app.debugDescription)
        // The tree holds the app, a full-screen container and the title under this label; the title is the last, innermost one.
        let titles = app.otherElements.matching(NSPredicate(format: "label == %@", "Links Detektor")).allElementsBoundByIndex
        let title = try XCTUnwrap(titles.last, app.debugDescription)
        let statusBar: CGFloat = UIDevice.current.userInterfaceIdiom == .pad ? 20 : 44
        XCTAssertGreaterThanOrEqual(title.frame.minY, statusBar)
    }

    func testTypingALinkListsItAndWideScreensShowTheDetailBesideIt() {
        let app = XCUIApplication()
        app.launch()
        let input = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label BEGINSWITH %@", "Your text")).firstMatch
        XCTAssertTrue(input.waitForExistence(timeout: 30), app.debugDescription)
        input.tap()
        input.typeText("read https://example.com/docs today")
        XCTAssertTrue(label(app, "1 link found").waitForExistence(timeout: 15), app.debugDescription)
        let wide = app.windows.firstMatch.frame.width >= 768
        XCTAssertEqual(label(app, "Pick a link").exists, wide, app.debugDescription)
        keepScreenshot(named: "typed")
    }

    func testPickingALinkShowsItsDetail() {
        let app = XCUIApplication()
        app.launch()
        let input = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label BEGINSWITH %@", "Your text")).firstMatch
        XCTAssertTrue(input.waitForExistence(timeout: 30), app.debugDescription)
        input.tap()
        input.typeText("read https://example.com/docs today")
        let row = app.descendants(matching: .any)["result-0"]
        XCTAssertTrue(row.waitForExistence(timeout: 15), app.debugDescription)
        row.tap()
        XCTAssertTrue(app.descendants(matching: .any)["detektor-detail"].waitForExistence(timeout: 15), app.debugDescription)
        keepScreenshot(named: "detail")
    }

    // Compose exposes some texts as StaticText and others (headings, counts) as Other, so match on the label alone.
    private func label(_ app: XCUIApplication, _ text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", text)).firstMatch
    }

    private func keepScreenshot(named name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
