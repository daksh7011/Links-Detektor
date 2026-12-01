import XCTest

final class LinksDetektorUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testTitleSitsBelowTheStatusBar() throws {
        let app = XCUIApplication()
        app.launch()
        let header = app.otherElements["detektor-header"]
        XCTAssertTrue(header.waitForExistence(timeout: 30), app.debugDescription)
        // Compose exposes the header as one element, so its top edge is the title's: the title is the first thing in it.
        // iPhone 17's Dynamic Island makes the top safe area about 62pt; 59 catches a title tucked under it.
        let statusBar: CGFloat = UIDevice.current.userInterfaceIdiom == .pad ? 20 : 59
        XCTAssertGreaterThanOrEqual(header.frame.minY, statusBar)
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
