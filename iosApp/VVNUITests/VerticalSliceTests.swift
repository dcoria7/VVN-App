import XCTest
import Foundation

/// Read-only check on an already linked device; does not create or revoke access.
final class LinkedOwnerPassportTests: XCTestCase {
    func testPassportEntryOnLinkedDevice() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launch()
        XCTAssertTrue(app.tabBars.buttons["Más"].waitForExistence(timeout: 20))
        app.tabBars.buttons["Más"].tap()
        XCTAssertTrue(app.buttons["owner-entry"].waitForExistence(timeout: 10))
        app.buttons["owner-entry"].tap()
        let entry = app.buttons["owner-passport-entry"]
        let appeared = entry.waitForExistence(timeout: 20)
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = "linked-owner-passport-entry"
        attachment.lifetime = .keepAlways
        add(attachment)
        XCTAssertTrue(appeared, "Pasaporte must remain visible for a linked owner")
        XCTAssertTrue(entry.isHittable)
        XCTAssertGreaterThanOrEqual(entry.frame.height, 80, "Passport must appear as a full section card")
        entry.tap()
        XCTAssertTrue(app.navigationBars["Pasaporte VVN"].waitForExistence(timeout: 10))
    }
}

/// Smoke test for the Explore to venue detail flow.
///
/// Verify that fixture data renders grouped results, opens a venue and displays the
/// expected Pro sections. This catches broken bindings or loading views that never resolve.
/// Shared tests cover the rules.
///
/// Attach screenshots for later inspection. Export with:
///   xcrun xcresulttool export attachments --path <path>.xcresult --output-path <dir>
final class VerticalSliceTests: XCTestCase {

    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "1"
        app.launch()
        XCTAssertTrue(app.buttons["today-coupons"].waitForExistence(timeout: 10))
        app.tabBars.buttons["Explorar"].tap()
    }

    private func snap(_ name: String) {
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = name
        shot.lifetime = .keepAlways
        add(shot)
    }

    func testMasSinSelectorYAccesoMiNegocio() {
        app.tabBars.buttons["Más"].tap()
        XCTAssertTrue(app.buttons["owner-entry"].waitForExistence(timeout: 10))
        XCTAssertFalse(app.staticTexts["Fraccionamiento"].exists)
        XCTAssertFalse(app.buttons["fracc-capital-norte"].exists)
        XCTAssertFalse(app.buttons["fracc-valle-imperial"].exists)
        snap("more-without-neighborhood-selector")
        app.buttons["owner-entry"].tap()
        XCTAssertTrue(app.staticTexts["owner-welcome"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Escanear QR de acceso"].exists)
        snap("owner-neutral-welcome")
    }

    func testExplorarMuestraNegociosAgrupados() {
        XCTAssertTrue(
            app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20),
            "Explorar no llegó a pintar el grupo de abiertos",
        )
        // The shared layer builds the subtitle from the actual fixture counts.
        XCTAssertTrue(
            app.staticTexts.containing(
                NSPredicate(format: "label CONTAINS 'negocios'"),
            ).firstMatch.exists,
            "Falta el subtítulo con los conteos",
        )
        // Category chips follow the order of the curated catalog.
        XCTAssertTrue(app.buttons["Todos"].exists, "Falta el chip Todos")
        snap("01-explorar")
    }

    func testCambiarFraccionamientoDesdeSegmento() {
        XCTAssertTrue(app.images["vvn-navigation-logo"].waitForExistence(timeout: 10))
        let capital = app.buttons["fracc-capital-norte"]
        let valle = app.buttons["fracc-valle-imperial"]
        XCTAssertTrue(capital.waitForExistence(timeout: 20))
        XCTAssertTrue(valle.exists)
        valle.tap()

        XCTAssertTrue(app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20))
        XCTAssertTrue(valle.isSelected)
        snap("12-segmento-valle-imperial")
        capital.tap()

        XCTAssertTrue(app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20))
        XCTAssertTrue(capital.isSelected)
        snap("13-segmento-capital-norte")
    }

    // Delivery cases run against the isolated local API fixture; never submit an order.
    private func selectDeliveryFixtureMode(_ mode: String) {
        let ready = expectation(description: "API local de entrega lista")
        URLSession.shared.dataTask(with: URL(string: "http://127.0.0.1:3124/test/mode?case=\(mode)")!) { _, response, error in
            XCTAssertNil(error)
            XCTAssertEqual((response as? HTTPURLResponse)?.statusCode, 200)
            ready.fulfill()
        }.resume()
        wait(for: [ready], timeout: 10)
    }

    private func openFeaturedDeliveryVenue() {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        let card = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'today-featured-'")).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 25))
        for _ in 0..<4 {
            if card.isHittable { break }
            app.swipeUp()
        }
        card.tap()
        XCTAssertTrue(app.buttons["Compartir negocio"].waitForExistence(timeout: 20))
    }

    func testDomicilioVariasPlataformasMuestraSelector() {
        selectDeliveryFixtureMode("two")
        openFeaturedDeliveryVenue()
        let delivery = app.buttons["venue-delivery-cta"]
        XCTAssertTrue(delivery.waitForExistence(timeout: 15))
        XCTAssertTrue(app.buttons["WhatsApp"].exists)
        snap("domicilio-dos-ctas")
        delivery.tap()
        XCTAssertTrue(app.buttons["Pedir en Rappi"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Pedir en DiDi Food"].exists)
        snap("domicilio-selector")
        if app.buttons["Cancelar"].exists { app.buttons["Cancelar"].tap() }
        else { app.coordinate(withNormalizedOffset: CGVector(dx: 0.05, dy: 0.5)).tap() }
    }

    func testDomicilioUnaPlataformaSinContactoMantieneCTA() {
        selectDeliveryFixtureMode("single")
        openFeaturedDeliveryVenue()
        let delivery = app.buttons["venue-delivery-cta"]
        XCTAssertTrue(delivery.waitForExistence(timeout: 15))
        XCTAssertTrue(delivery.label.contains("Pedir en Rappi"))
        XCTAssertFalse(app.buttons["WhatsApp"].exists)
        XCTAssertFalse(app.buttons["Contactar por WhatsApp"].exists)
        XCTAssertGreaterThan(delivery.frame.width, app.frame.width * 0.8)
        snap("domicilio-solo-entrega")
    }

    func testDomicilioProduccionDanyPizza() {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        app.tabBars.buttons["Explorar"].tap()
        let directoryCard = app.buttons.containing(NSPredicate(format: "label CONTAINS[c] 'abierto' OR label CONTAINS[c] 'cerrado'")).firstMatch
        XCTAssertTrue(directoryCard.waitForExistence(timeout: 20))
        let search = app.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 20))
        search.tap()
        if !app.keyboards.firstMatch.waitForExistence(timeout: 3) { search.tap() }
        search.typeText("Dany Pizza")
        let venue = app.buttons.containing(NSPredicate(format: "label CONTAINS[c] 'Dany Pizza'")).firstMatch
        XCTAssertTrue(venue.waitForExistence(timeout: 20))
        venue.tap()
        XCTAssertTrue(app.buttons["venue-delivery-cta"].waitForExistence(timeout: 20))
        snap("domicilio-produccion-dany")
        app.buttons["venue-delivery-cta"].tap()
        XCTAssertTrue(app.buttons["Pedir en Rappi"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Pedir en DiDi Food"].exists)
        snap("domicilio-produccion-selector")
    }

    func testDescubrePatrocinadosIdentificadosEnCarrusel() throws {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        let card = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'today-sponsored-'")).firstMatch
        for _ in 0..<8 {
            if card.exists && card.isHittable { break }
            app.swipeUp()
        }
        guard card.exists && card.isHittable else {
            throw XCTSkip("Este ambiente no tiene campañas activas; validar con una respuesta de pruebas o campaña del admin.")
        }
        app.swipeUp()
        XCTAssertTrue(app.staticTexts["Patrocinado"].firstMatch.exists)
        XCTAssertLessThan(card.frame.width, app.frame.width * 0.85)
        snap("descubre-patrocinados")
        card.tap()
        XCTAssertTrue(app.buttons["today-sponsored-close"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["today-sponsored-destination"].exists)
        snap("descubre-patrocinado-detalle")
        app.buttons["today-sponsored-close"].tap()
        XCTAssertTrue(card.waitForExistence(timeout: 5))
        card.swipeLeft()
        snap("descubre-patrocinados-scroll")
    }

    // Run with the isolated offers fixture: a short title followed by a long offer.
    func testOfertasCarruselSinRecorte() {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        let first = app.buttons["today-offer-offer-short"]
        XCTAssertTrue(first.waitForExistence(timeout: 20))
        let lane = app.scrollViews["today-offers-lane"]
        XCTAssertTrue(lane.exists)
        let firstHeight = first.frame.height
        XCTAssertGreaterThan(firstHeight, 180)
        XCTAssertLessThan(firstHeight, 230)
        snap("offers-short-complete")
        lane.swipeLeft()
        let second = app.buttons["today-offer-offer-long"]
        XCTAssertTrue(second.waitForExistence(timeout: 5))
        XCTAssertEqual(firstHeight, second.frame.height, accuracy: 1)
        XCTAssertLessThanOrEqual(second.frame.maxY, lane.frame.maxY + 1)
        XCTAssertTrue(second.label.contains("Coca-Cola"))
        snap("offers-long-complete")
    }

    // Run only with the isolated read-only API fixture on localhost; no production writes.
    func testZonaEmprendedoresSoloDescubreYHojaNativa() {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        let card = app.buttons["today-entrepreneur-11111111-1111-4111-8111-111111111111"]
        XCTAssertTrue(card.waitForExistence(timeout: 20))
        XCTAssertTrue(app.staticTexts["Zona emprendedores"].exists)
        XCTAssertEqual(card.frame.width, (app.frame.width - 44) / 2, accuracy: 1)
        XCTAssertGreaterThan(card.frame.height, card.frame.width * 0.75 + 30)
        XCTAssertLessThan(card.frame.height, card.frame.width * 0.75 + 65)
        snap("entrepreneurs-cards")
        card.tap()
        XCTAssertTrue(app.buttons["entrepreneur-close"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.staticTexts["Emprendimiento de prueba"].exists)
        XCTAssertTrue(app.staticTexts["Primer párrafo.\n\nSegundo párrafo."].exists)
        XCTAssertTrue(app.buttons["entrepreneur-whatsapp"].exists)
        XCTAssertTrue(app.buttons["entrepreneur-contact"].exists)
        snap("entrepreneurs-detail")
        app.buttons["entrepreneur-close"].tap()
        XCTAssertTrue(card.waitForExistence(timeout: 5))
        app.tabBars.buttons["Explorar"].tap()
        XCTAssertTrue(app.images["vvn-navigation-logo"].waitForExistence(timeout: 5))
        XCTAssertFalse(card.exists)
        XCTAssertFalse(app.staticTexts["Emprendimiento de prueba"].exists)
        snap("entrepreneurs-explore-separated")
    }

    func testDescubreDestacadosAbreFichaNativa() throws {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        let heading = app.staticTexts["Negocios destacados"]
        guard heading.waitForExistence(timeout: 20) else {
            throw XCTSkip("Este ambiente no tiene destacados activos; validar con selección configurada en el admin.")
        }
        let card = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'today-featured-'")).firstMatch
        for _ in 0..<5 {
            if card.exists && card.isHittable { break }
            app.swipeUp()
        }
        XCTAssertTrue(card.exists && card.isHittable)
        XCTAssertLessThan(card.frame.width, app.frame.width * 0.8)
        let featuredSize = card.frame.size
        snap("descubre-destacados")
        app.tabBars.buttons["Explorar"].tap()
        let directoryCard = app.buttons.matching(NSPredicate(format: "label CONTAINS[c] 'abierto' OR label CONTAINS[c] 'cerrado'")).firstMatch
        XCTAssertTrue(directoryCard.waitForExistence(timeout: 20))
        XCTAssertEqual(featuredSize.width, directoryCard.frame.width, accuracy: 1)
        XCTAssertEqual(featuredSize.height, directoryCard.frame.height, accuracy: 1)
        snap("explorar-tamano-comparado")
        app.tabBars.buttons["Descubre"].tap()
        XCTAssertTrue(card.waitForExistence(timeout: 20))
        card.tap()
        XCTAssertTrue(app.buttons["Compartir negocio"].waitForExistence(timeout: 20),
                      "El destacado debe abrir la ficha nativa con su acción de compartir")
        XCTAssertTrue(app.staticTexts["venue-updated-label"].waitForExistence(timeout: 10))
        snap("ficha-keywords-grandes")
        for _ in 0..<4 {
            if app.buttons["5 estrellas"].exists && app.buttons["5 estrellas"].isHittable { break }
            app.swipeUp()
        }
        XCTAssertTrue(app.staticTexts["Calificación"].exists)
        XCTAssertTrue(app.buttons["5 estrellas"].exists)
        let readyToRate = expectation(for: NSPredicate(format: "enabled == true"), evaluatedWith: app.buttons["5 estrellas"])
        wait(for: [readyToRate], timeout: 15)
        snap("descubre-destacado-ficha-nativa")
        let daily = app.staticTexts["Actualización del día"]
        for _ in 0..<10 {
            if daily.exists && daily.isHittable { break }
            app.swipeUp()
        }
        if daily.exists && daily.isHittable {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.75))
                .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.55)))
            snap("ficha-actualizacion-separada")
        }
    }

    func testFichaProduccionPermiteDesplazarseHastaElFinal() {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        app.tabBars.buttons["Explorar"].tap()
        let search = app.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 20))
        search.tap()
        search.typeText("Laboratorio Del Valle")
        let venue = app.buttons.containing(NSPredicate(format: "label CONTAINS[c] 'Laboratorio Del Valle'")).firstMatch
        XCTAssertTrue(venue.waitForExistence(timeout: 20))
        venue.tap()
        XCTAssertTrue(app.staticTexts["venue-updated-label"].waitForExistence(timeout: 20))
        snap("ficha-keywords-grandes")
        for _ in 0..<10 {
            let daily = app.staticTexts["Actualización del día"]
            if daily.exists && daily.isHittable { snap("ficha-actualizacion-separada") }
            app.swipeUp()
        }
        XCTAssertTrue(app.buttons["Compartir negocio"].isHittable)
        snap("ficha-final-scroll")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(search.waitForExistence(timeout: 10))
    }

    func testFotosDelVenueAbrenVistaPrevia() {
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        app.tabBars.buttons["Explorar"].tap()
        let search = app.searchFields.firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 20))
        search.tap()
        search.typeText("Laboratorio Del Valle")
        let venue = app.buttons.containing(NSPredicate(format: "label CONTAINS[c] 'Laboratorio Del Valle'")).firstMatch
        XCTAssertTrue(venue.waitForExistence(timeout: 20))
        venue.tap()
        XCTAssertTrue(app.staticTexts["venue-updated-label"].waitForExistence(timeout: 20))
        let photo = app.buttons["venue-photo-0"]
        for _ in 0..<12 {
            if photo.exists && photo.isHittable { break }
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.7))
                .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.4)))
        }
        XCTAssertTrue(photo.isHittable)
        photo.tap()
        let counter = app.staticTexts["venue-photo-counter"]
        XCTAssertTrue(counter.waitForExistence(timeout: 10))
        XCTAssertTrue(counter.label.hasPrefix("1 de"))
        snap("fotos-vista-previa")
        let center = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        center.doubleTap()
        snap("fotos-zoom")
        center.doubleTap()
        app.swipeLeft()
        let second = expectation(for: NSPredicate(format: "label BEGINSWITH '2 de'"), evaluatedWith: counter)
        wait(for: [second], timeout: 5)
        app.swipeRight()
        let first = expectation(for: NSPredicate(format: "label BEGINSWITH '1 de'"), evaluatedWith: counter)
        wait(for: [first], timeout: 5)
        center.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.85)))
        let closed = expectation(for: NSPredicate(format: "exists == false"), evaluatedWith: counter)
        wait(for: [closed], timeout: 5)
        XCTAssertTrue(photo.waitForExistence(timeout: 10))
    }

    func testDescubreAvisosEnCarruselYLecturaCompleta() {
        // Captured directory fixtures contain no announcements. Exercise the
        // live API, as this test verifies the complete reading flow.
        app.terminate()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "0"
        app.launch()
        XCTAssertTrue(app.buttons["today-coupons"].waitForExistence(timeout: 10))
        app.tabBars.buttons["Descubre"].tap()
        let notice = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'today-notice-'")).firstMatch
        for _ in 0..<10 {
            if notice.exists && notice.isHittable { break }
            app.swipeUp()
        }
        XCTAssertTrue(notice.exists && notice.isHittable)
        XCTAssertLessThan(notice.frame.width, app.frame.width * 0.85)
        snap("descubre-avisos-carrusel")
        notice.tap()
        XCTAssertTrue(app.navigationBars["Aviso de la comunidad"].waitForExistence(timeout: 5))
        snap("descubre-aviso-completo")
        app.buttons["Cerrar"].tap()
        XCTAssertTrue(notice.waitForExistence(timeout: 5))
        let lane = app.scrollViews["today-community-lane"]
        XCTAssertTrue(lane.exists)
        lane.swipeLeft()
        snap("descubre-avisos-scroll-horizontal")
    }

    func testDescubrePublicacionesPlanesYPasaporte() {
        app.tabBars.buttons["Descubre"].tap()
        XCTAssertFalse(app.staticTexts["Historias de negocios"].exists)
        let post = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'today-post-'")).firstMatch
        for _ in 0..<14 {
            if post.exists && post.isHittable { break }
            app.swipeUp()
        }
        XCTAssertTrue(post.exists && post.isHittable, "No aparecieron publicaciones de VVN-API")
        XCTAssertLessThan(post.frame.width, app.frame.width * 0.8)
        snap("14-descubre-publicaciones")
        post.tap()
        XCTAssertTrue(app.navigationBars["Publicación"].waitForExistence(timeout: 10))
        let loaded = NSPredicate { _, _ in !self.app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Cargando publicación")).firstMatch.exists }
        let ready = expectation(for: loaded, evaluatedWith: app)
        wait(for: [ready], timeout: 20)
        snap("15-lector-publicacion")
        app.buttons["Cerrar"].tap()
        let plans = app.staticTexts["Planes para el fin de semana"]
        for _ in 0..<12 {
            if plans.exists && plans.isHittable { break }
            app.swipeUp()
        }
        XCTAssertTrue(plans.exists && plans.isHittable)
        XCTAssertTrue(app.staticTexts["Por el momento no hay planes publicados para este fin de semana."].exists)
        snap("16-descubre-planes")
        let passport = app.staticTexts["Tu pasaporte VVN"]
        for _ in 0..<12 {
            if passport.exists && passport.isHittable { break }
            app.swipeUp()
        }
        XCTAssertTrue(passport.exists && passport.isHittable)
        XCTAssertTrue(app.staticTexts["Próximamente. Estamos preparando tu pasaporte para descubrir la zona."].exists)
        snap("17-descubre-pasaporte")
    }

    func testBuscarFiltraYOfreceSalida() {
        _ = app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20)
        let field = app.searchFields.firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 5), "No hay campo de búsqueda")
        field.tap()
        field.typeText("zzzzqqq")
        XCTAssertTrue(
            app.buttons["Limpiar búsqueda"].waitForExistence(timeout: 10),
            "El estado vacío debe ofrecer una salida, no dejar la pantalla muerta",
        )
        snap("02-busqueda-sin-resultados")
    }

    func testAbrirFichaYVerElGatePro() {
        _ = app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20)

        // Each card exposes one accessible label assembled by the view.
        let card = app.buttons.containing(
            NSPredicate(format: "label CONTAINS 'abierto'"),
        ).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 10), "No hay ninguna tarjeta de negocio")
        card.tap()

        XCTAssertTrue(
            app.staticTexts["Ubicación"].waitForExistence(timeout: 15),
            "La ficha no llegó a pintar la sección de ubicación",
        )
        snap("03-ficha-arriba")

        // Most real venue fixtures are limited, so the locked section should appear after
        // scrolling.
        app.swipeUp()
        app.swipeUp()
        snap("04-ficha-abajo")

        let locked = app.staticTexts["Esta ficha apenas empieza"]
        let menu = app.staticTexts["Ofertas del negocio"]
        XCTAssertTrue(
            locked.exists || menu.exists || app.staticTexts["Horario"].exists,
            "La ficha debería mostrar o el bloque de candados o contenido Pro",
        )
    }

    func testPlazaAbreDesdeFichaYRegresaSinApilarPantallas() throws {
        let field = app.searchFields.firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 20))
        field.tap()
        field.typeText("plaza\n")
        let card = app.buttons.containing(NSPredicate(format: "label CONTAINS 'en Plaza'")).firstMatch
        guard card.waitForExistence(timeout: 10) else { throw XCTSkip("Requiere un negocio dentro de una plaza") }
        card.tap()
        let banner = app.buttons["venue-plaza"]
        func scrollTo(_ element: XCUIElement) {
            for _ in 0..<8 where !(element.exists && element.isHittable) { app.swipeUp() }
        }
        XCTAssertTrue(app.staticTexts["Ubicación"].waitForExistence(timeout: 15))
        scrollTo(banner)
        banner.tap()
        let heading = app.staticTexts["Plaza comercial"]
        XCTAssertTrue(heading.waitForExistence(timeout: 10), "La ficha no abrió su plaza")
        snap("plaza-arriba")
        let local = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'plaza-venue-'")).firstMatch
        scrollTo(local)
        snap("plaza-locales")
        local.tap()
        XCTAssertTrue(banner.waitForExistence(timeout: 10), "El local no abrió su ficha")
        scrollTo(banner)
        banner.tap()
        XCTAssertTrue(local.waitForExistence(timeout: 10), "El banner debe regresar a la misma plaza")
        XCTAssertTrue(local.isHittable, "La plaza debe conservar su posición")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(banner.waitForExistence(timeout: 10), "Atrás debe volver a la primera ficha")
        XCTAssertFalse(heading.exists)
    }

    func testLasTresPestanasNavegan() {
        _ = app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20)
        XCTAssertFalse(app.tabBars.buttons["Cupones"].exists)
        app.tabBars.buttons["Descubre"].tap()
        XCTAssertTrue(app.buttons["today-coupons"].waitForExistence(timeout: 8))
        app.tabBars.buttons["Más"].tap()
        XCTAssertTrue(app.buttons["owner-entry"].waitForExistence(timeout: 8))
        snap("05-pestana-mas")
        app.tabBars.buttons["Explorar"].tap()
        XCTAssertTrue(app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 10))
    }

    func testHoyNavigation() {
        app.tabBars.buttons["Descubre"].tap()
        XCTAssertTrue(app.buttons["today-coupons"].waitForExistence(timeout: 10))
        let finished = NSPredicate { _, _ in
            !self.app.staticTexts["Cargando historias"].exists && !self.app.staticTexts["Cargando ofertas"].exists
        }
        let ready = expectation(for: finished, evaluatedWith: app)
        wait(for: [ready], timeout: 30)
        snap("08-hoy")
        XCTAssertFalse(app.searchFields.firstMatch.exists)
        XCTAssertFalse(app.staticTexts["Tu comunidad, todos los días."].exists)
        XCTAssertFalse(app.tabBars.buttons["Cupones"].exists)
        app.tabBars.buttons["Explorar"].tap()
        XCTAssertTrue(app.searchFields.firstMatch.waitForExistence(timeout: 10))
        app.tabBars.buttons["Descubre"].tap()
        app.buttons["today-coupons"].tap()
        XCTAssertTrue(app.navigationBars["Cupones de la zona"].waitForExistence(timeout: 10))
        app.navigationBars["Cupones de la zona"].buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.buttons["today-coupons"].waitForExistence(timeout: 10))
        snap("09-hoy-regreso")
    }

    func testHistoriasDesdeActualizacionDelDia() throws {
        app.tabBars.buttons["Descubre"].tap()
        let story = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'today-story-'")).firstMatch
        guard story.waitForExistence(timeout: 20) else {
            throw XCTSkip("Requiere una actualización del día con foto vigente")
        }
        story.tap()
        let pause = app.buttons["story-pause"]
        guard pause.waitForExistence(timeout: 5) else {
            print(app.debugDescription)
            snap("historia-apertura-diagnostico")
            XCTFail("El visor debe exponer el control de pausa")
            return
        }
        pause.tap()
        XCTAssertEqual(pause.label, "Reanudar historia")
        snap("10-historia-pausada")
        pause.tap()
        let closed = expectation(for: NSPredicate(format: "exists == false"), evaluatedWith: app.buttons["story-close"])
        wait(for: [closed], timeout: 25)
        XCTAssertTrue(story.waitForExistence(timeout: 5))
        XCTAssertEqual(story.value as? String, "Vista")
        story.tap()
        XCTAssertTrue(pause.waitForExistence(timeout: 5))
        pause.tap()
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.45))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.8)))
        let closedByDrag = expectation(for: NSPredicate(format: "exists == false"), evaluatedWith: pause)
        wait(for: [closedByDrag], timeout: 5)
        story.tap()
        XCTAssertTrue(app.buttons["story-open-venue"].waitForExistence(timeout: 5))
        app.buttons["story-open-venue"].tap()
        XCTAssertTrue(app.buttons["Compartir negocio"].waitForExistence(timeout: 15))
        snap("11-historia-abre-ficha")
    }
}

/// Pro venue detail flow.
///
/// Run separately with the synthetic development overlay. The captured fixtures had no Pro
/// venues, menus, promotions or phone numbers, so they cannot exercise these sections.
/// Switch to a real Pro fixture once one is available.
final class ProFichaTests: XCTestCase {

    override func setUp() {
        // Stop on the first failed assertion. Repeatedly scanning the full accessibility
        // tree turned a 20-second run into a 2.4-hour failure.
        continueAfterFailure = false
    }

    func testFichaProMuestraMenuOfertasYAccion() {
        let app = XCUIApplication()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "1"
        app.launch()
        XCTAssertTrue(app.buttons["today-coupons"].waitForExistence(timeout: 10))
        app.tabBars.buttons["Explorar"].tap()

        _ = app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20)
        let field = app.searchFields.firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 5))
        field.tap()
        field.typeText("FRAISELA")

        let card = app.buttons.containing(
            NSPredicate(format: "label CONTAINS 'FRAISELA'"),
        ).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 10), "La búsqueda no encontró el negocio Pro")
        card.tap()

        XCTAssertTrue(
            app.staticTexts["Ubicación"].waitForExistence(timeout: 15),
            "La ficha no cargó",
        )
        // The overlay supplies nine votes, so the average is shown.
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = "06-ficha-pro-arriba"
        shot.lifetime = .keepAlways
        add(shot)

        // The action bar is visible in the safe area without scrolling. Query by identifier
        // to avoid a much slower scan of every button in the accessibility tree.
        XCTAssertTrue(
            app.otherElements["accion-principal"].waitForExistence(timeout: 10)
                || app.buttons["accion-principal"].exists,
            "Un negocio Pro con teléfono debe ofrecer la acción de contacto",
        )
        // The locked section must be absent for a Pro venue.
        XCTAssertFalse(
            app.staticTexts["Esta ficha apenas empieza"].exists,
            "Una ficha Pro no se capa",
        )

        for _ in 0..<4 { app.swipeUp() }
        let pro = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        pro.name = "07-ficha-pro-abajo"
        pro.lifetime = .keepAlways
        add(pro)

        XCTAssertTrue(
            app.staticTexts["Ofertas del negocio"].exists || app.staticTexts["Menú"].exists,
            "Una ficha Pro con menú y promos debe pintarlos",
        )
    }
}
