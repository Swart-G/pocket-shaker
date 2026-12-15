import XCTest

final class PocketShakerUITests: XCTestCase {
    private let app = XCUIApplication()

    private func find(_ identifier: String) -> XCUIElement {
        let element = app.descendants(matching: .any).matching(identifier: identifier).firstMatch
        XCTAssertTrue(element.waitForExistence(timeout: 25), "Missing \(identifier)\n\(app.debugDescription)")
        return element
    }

    private func capture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    func testBarAndFavoritesSurviveRelaunch() {
        continueAfterFailure = false
        app.launchArguments = ["-UITesting", "-ResetTestLibrary"]
        app.launch()
        let home = find("home-bar")
        capture("Catalog")
        home.tap()

        find("product-799").tap()
        let save = find("save-bar")
        XCTAssertTrue(save.label.contains("44"), save.label)
        capture("Selection")
        save.tap()

        let ginTonic = find("recipe-368")
        XCTAssertTrue(ginTonic.label.contains("Джин тоник"), ginTonic.label)
        find("favorite-368").tap()
        capture("Bar")
        app.terminate()

        app.launchArguments = ["-UITesting"]
        app.launch()
        let restored = find("home-bar")
        XCTAssertTrue(restored.label.contains("44"), restored.label)
        find("tab-Favorites").tap()
        find("recipe-368").tap()
        XCTAssertTrue(app.staticTexts["Gin and Tonic"].waitForExistence(timeout: 10))
        capture("Recipe")
    }
}
