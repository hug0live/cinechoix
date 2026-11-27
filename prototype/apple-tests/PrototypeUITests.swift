import XCTest

final class PrototypeUITests: XCTestCase {
    func testCardTrailerAndNext() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.staticTexts["Big Buck Bunny"].waitForExistence(timeout: 30))
        capture("fiche")
        #if os(tvOS)
        XCTAssertTrue(app.buttons["OK  Regarder"].isFocused)
        XCUIRemote.shared.press(.playPause)
        #else
        app.buttons["▶  Bande-annonce"].tap()
        #endif
        XCTAssertTrue(app.staticTexts["Vidéo en cours"].waitForExistence(timeout: 25))
        let firstFrame = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Premier rendu vidéo")).firstMatch
        XCTAssertTrue(firstFrame.waitForExistence(timeout: 10))
        print(firstFrame.label)
        capture("video")
        #if os(tvOS)
        XCUIRemote.shared.press(.menu)
        #else
        app.buttons["Retour à la fiche"].tap()
        #endif
        XCTAssertTrue(app.staticTexts["Big Buck Bunny"].waitForExistence(timeout: 10))
        #if os(tvOS)
        XCUIRemote.shared.press(.down)
        #else
        app.buttons["Film suivant"].tap()
        #endif
        XCTAssertTrue(app.staticTexts["La ville après minuit"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.staticTexts["5 fiche(s) d’avance"].waitForExistence(timeout: 10))
        capture("transition")
    }

    private func capture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
