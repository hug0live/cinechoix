import XCTest

final class PrototypeUITests: XCTestCase {
    override func setUp() {
        super.setUp()
        continueAfterFailure = false
    }

    func testCardTrailerAndNext() {
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.wait(for: .runningForeground, timeout: 15))
        chooseFamily(app, label: "Famille")
        let title = app.staticTexts["Big Buck Bunny"].firstMatch
        XCTAssertTrue(title.waitForExistence(timeout: 60), "La première fiche n’est pas apparue")
        XCTAssertTrue(app.staticTexts["Cineligia"].firstMatch.exists)
        capture("fiche")
        #if os(tvOS)
        XCTAssertTrue(app.buttons["OK  Regarder"].wait(for: \.hasFocus, toEqual: true, timeout: 10))
        XCUIRemote.shared.press(.playPause)
        #else
        tapWhenReady(app.buttons["▶  Bande-annonce"])
        #endif
        let close = app.buttons["Retour à la fiche"]
        XCTAssertTrue(close.waitForExistence(timeout: 15), "Le lecteur local ne s’est pas ouvert")
        let firstFrame = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Premier rendu vidéo")).firstMatch
        XCTAssertTrue(firstFrame.waitForExistence(timeout: 25), "Le lecteur n’a dessiné aucune image")
        XCTAssertTrue(app.staticTexts["Vidéo en cours"].firstMatch.waitForExistence(timeout: 10))
        print(firstFrame.label)
        capture("video")
        #if os(tvOS)
        XCUIRemote.shared.press(.menu)
        #else
        tapWhenReady(close)
        #endif
        XCTAssertTrue(close.waitForNonExistence(timeout: 10), "Le lecteur est toujours ouvert")
        XCTAssertTrue(title.waitForExistence(timeout: 10))
        #if os(tvOS)
        XCTAssertTrue(app.buttons["OK  Regarder"].wait(for: \.hasFocus, toEqual: true, timeout: 10))
        XCUIRemote.shared.press(.down)
        #else
        tapWhenReady(app.buttons["Film suivant"])
        #endif
        XCTAssertTrue(app.staticTexts["La ville après minuit"].firstMatch.waitForExistence(timeout: 10))
        XCTAssertTrue(app.staticTexts["5 fiche(s) d’avance"].firstMatch.waitForExistence(timeout: 10))
        capture("transition")
        #if os(tvOS)
        XCUIRemote.shared.press(.up)
        XCTAssertTrue(app.buttons["Retour à la fiche"].wait(for: \.hasFocus, toEqual: true, timeout: 10))
        XCUIRemote.shared.press(.down)
        XCTAssertTrue(app.buttons["English"].wait(for: \.hasFocus, toEqual: true, timeout: 10))
        XCUIRemote.shared.press(.select)
        #else
        tapWhenReady(app.buttons["Réglages"])
        tapWhenReady(app.buttons["English"])
        #endif
        XCTAssertTrue(app.staticTexts["Interface language · English"].waitForExistence(timeout: 10))
        #if os(tvOS)
        XCUIRemote.shared.press(.menu)
        #else
        tapWhenReady(app.buttons["Back to film"])
        #endif
        XCTAssertTrue(app.staticTexts["The City After Midnight"].firstMatch.waitForExistence(timeout: 10))
        let unavailable = app.buttons["▶  Trailer"]
        XCTAssertTrue(unavailable.exists)
        XCTAssertFalse(unavailable.isEnabled)

        app.terminate()
        app.launch()
        chooseFamily(app, label: "Family")
        XCTAssertTrue(app.staticTexts["5 movies ahead"].firstMatch.waitForExistence(timeout: 30))
        #if os(tvOS)
        XCUIRemote.shared.press(.up)
        let back = app.buttons["Back to film"]
        XCTAssertTrue(back.wait(for: \.hasFocus, toEqual: true, timeout: 10))
        XCUIRemote.shared.press(.down)
        XCTAssertTrue(app.buttons["Français"].wait(for: \.hasFocus, toEqual: true, timeout: 10))
        XCUIRemote.shared.press(.select)
        #else
        tapWhenReady(app.buttons["Settings"])
        tapWhenReady(app.buttons["Français"])
        #endif
        XCTAssertTrue(app.staticTexts["Langue de l’interface · Français"].waitForExistence(timeout: 10))
    }

    private func chooseFamily(_ app: XCUIApplication, label: String) {
        let family = app.buttons[label]
        #if os(tvOS)
        XCTAssertTrue(family.wait(for: \.hasFocus, toEqual: true, timeout: 60))
        XCUIRemote.shared.press(.select)
        #else
        tapWhenReady(family, timeout: 60)
        #endif
    }

    #if os(iOS)
    private func tapWhenReady(_ button: XCUIElement, timeout: TimeInterval = 10) {
        XCTAssertTrue(button.wait(for: \.isHittable, toEqual: true, timeout: timeout), "Le bouton n’est pas accessible")
        button.tap()
    }
    #endif

    private func capture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
