import CoreGraphics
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

    func testLibrarySurvivesRelaunch() {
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

        app.buttons["Увеличить число порций"].tap()
        // Bring the action below the ingredients into view without flinging past it.
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.75))
        let end = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.42))
        start.press(forDuration: 0.1, thenDragTo: end, withVelocity: .slow, thenHoldForDuration: 0.2)
        app.buttons["В список покупок"].tap()
        app.buttons["Открыть покупки"].tap()

        // Gin is already in the bar. Two servings need 300 ml of tonic.
        let tonic = app.descendants(matching: .any).matching(
            NSPredicate(format: "label CONTAINS %@ AND label CONTAINS %@", "Тоник", "300")
        ).firstMatch
        XCTAssertTrue(tonic.waitForExistence(timeout: 10), app.debugDescription)
        tonic.tap()
        XCTAssertTrue(app.staticTexts["1 из 3"].waitForExistence(timeout: 10))
        app.terminate()
        app.launch()
        find("tab-Shopping").tap()
        XCTAssertTrue(app.staticTexts["1 из 3"].waitForExistence(timeout: 10))
        XCTAssertTrue(tonic.exists)
        capture("Shopping")

        // Exercise the iPad popover as well as the iPhone share sheet without sending anything.
        app.buttons["Поделиться списком"].tap()
        // UIKit loads the activities asynchronously, even after the host app is idle.
        let activities = app.descendants(matching: .any).matching(NSPredicate(
            format: "identifier == %@ OR label BEGINSWITH %@ OR label IN %@",
            "ActivityListView", "Покупки для коктейлей", ["Copy", "Скопировать", "Копировать"] as NSArray
        )).firstMatch
        let isPresented = activities.waitForExistence(timeout: 45)
        capture("Share")
        XCTAssertTrue(isPresented, "Share sheet did not open\n\(app.debugDescription)")
        XCTAssertEqual(app.state, .runningForeground)
    }
}
