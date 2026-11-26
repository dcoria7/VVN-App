import XCTest

/// Smoke test de la rebanada vertical: Explorar → Ficha.
///
/// No reemplaza a los tests del núcleo (esos cubren las reglas); verifica que
/// la UI **se arma** con datos reales: que la lista agrupa, que se puede abrir
/// una ficha, y que el gate Pro pinta lo que debe. Es lo que atrapa un binding
/// roto o una pantalla que se queda en el esqueleto, que un test de Kotlin
/// nunca vería.
///
/// Adjunta capturas al resultado para poder revisarlas después:
///   xcrun xcresulttool export attachments --path <ruta>.xcresult --output-path <dir>
final class VerticalSliceTests: XCTestCase {

    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "1"
        app.launch()
    }

    private func snap(_ name: String) {
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = name
        shot.lifetime = .keepAlways
        add(shot)
    }

    func testExplorarMuestraNegociosAgrupados() {
        XCTAssertTrue(
            app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20),
            "Explorar no llegó a pintar el grupo de abiertos",
        )
        // El subtítulo lo arma el núcleo con los conteos reales del fixture.
        XCTAssertTrue(
            app.staticTexts.containing(
                NSPredicate(format: "label CONTAINS 'negocios'"),
            ).firstMatch.exists,
            "Falta el subtítulo con los conteos",
        )
        // La fila de giros sale del catálogo curado, en su orden.
        XCTAssertTrue(app.buttons["Todos"].exists, "Falta el chip Todos")
        snap("01-explorar")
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

        // Las tarjetas exponen una sola etiqueta accesible armada por la vista.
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

        // En la base real casi todas las fichas están capadas, así que el bloque
        // de candados tiene que aparecer al bajar.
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

    func testLasCuatroPestanasNavegan() {
        _ = app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 20)
        app.tabBars.buttons["Cupones"].tap()
        XCTAssertTrue(app.navigationBars["Cupones de la zona"].waitForExistence(timeout: 8))
        app.tabBars.buttons["Hoy"].tap()
        XCTAssertTrue(app.navigationBars["Hoy en Valle Norte"].waitForExistence(timeout: 8))
        app.tabBars.buttons["Más"].tap()
        XCTAssertTrue(app.buttons["Preguntas frecuentes"].waitForExistence(timeout: 8))
        snap("05-pestana-mas")
        app.tabBars.buttons["Explorar"].tap()
        XCTAssertTrue(app.staticTexts["Abiertos ahora"].waitForExistence(timeout: 10))
    }
}

/// Camino Pro de la ficha.
///
/// Vive aparte porque depende del overlay sintético de desarrollo: en la base
/// real no hay ningún negocio premium, ni menús, ni promociones, ni teléfonos,
/// así que sin él estas secciones no se pintan nunca y nadie se enteraría de
/// que están rotas. Cuando existan negocios Pro reales, el overlay se borra y
/// este test apunta a uno de verdad.
final class ProFichaTests: XCTestCase {

    override func setUp() {
        // Sin esto, una aserción fallida deja al test siguiendo adelante y
        // barriendo el árbol de accesibilidad entero una y otra vez: una corrida
        // fallida tardó 2.4 horas en vez de 20 segundos.
        continueAfterFailure = false
    }

    func testFichaProMuestraMenuOfertasYAccion() {
        let app = XCUIApplication()
        app.launchEnvironment["VVN_USE_FIXTURES"] = "1"
        app.launch()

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
        // El promedio sí se muestra: el overlay le da 9 votos, arriba del umbral.
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = "06-ficha-pro-arriba"
        shot.lifetime = .keepAlways
        add(shot)

        // La barra de acción vive en el safe area, visible sin hacer scroll.
        // Por identificador, no por predicado sobre todos los botones: una
        // consulta amplia recorre el árbol completo y es órdenes de magnitud
        // más lenta.
        XCTAssertTrue(
            app.otherElements["accion-principal"].waitForExistence(timeout: 10)
                || app.buttons["accion-principal"].exists,
            "Un negocio Pro con teléfono debe ofrecer la acción de contacto",
        )
        // Y **no** debe salir el bloque de candados.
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
