package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer

/**
 * Los fixtures reales tienen que deserializar.
 *
 * Vive en `androidHostTest` y no en `commonTest` porque necesita leer archivos
 * del disco, y commonTest no tiene forma portable de hacerlo. Corre en la JVM,
 * que es donde está el sistema de archivos.
 *
 * Esto atrapa el fallo más caro de esta capa: un campo que la API manda distinto
 * de como lo declara el modelo. Sin el test, eso se ve como una pantalla de
 * "respuesta que no entendimos" en el emulador y hay que adivinar cuál campo es.
 */
class FixtureDecodingTest {

    private val fixtures = File("../fixtures")

    private fun reader() = FixtureReader { name ->
        File(fixtures, name).takeIf { it.isFile }?.readText()
    }

    @Test
    fun `los fraccionamientos decodifican`() = runTest {
        val raw = File(fixtures, "fraccionamientos.json")
        assertTrue(raw.isFile, "Falta fixtures/fraccionamientos.json — corre scripts/capture_fixtures.py")
        val list = VvnJson.instance.decodeFromString(
            ListSerializer(Fraccionamiento.serializer()),
            raw.readText(),
        )
        assertTrue(list.isNotEmpty(), "No hay fraccionamientos")
    }

    @Test
    fun `el payload de cada fraccionamiento decodifica entero`() = runTest {
        val source = FakeVvnDataSource(reader())
        for (fracc in source.fraccionamientos()) {
            val payload = source.fraccionamiento(fracc.slug)
            assertTrue(payload != null, "No decodificó fracc-${fracc.slug}.json")
            assertTrue(payload.venues.isNotEmpty(), "${fracc.slug} sin negocios")
        }
    }

    @Test
    fun `todas las fichas decodifican`() = runTest {
        val source = FakeVvnDataSource(reader())
        var checked = 0
        for (fracc in source.fraccionamientos()) {
            val payload = source.fraccionamiento(fracc.slug) ?: continue
            for (venue in payload.venues) {
                val detail = source.venueDetail(venue.id)
                assertTrue(detail != null, "No decodificó la ficha de ${venue.name} (${venue.id})")
                checked++
            }
        }
        assertTrue(checked > 0, "No se revisó ninguna ficha")
    }

    @Test
    fun `el overlay de desarrollo decodifica`() = runTest {
        if (!File(fixtures, "dev-overlay.json").isFile) return@runTest
        val source = FakeVvnDataSource(reader(), devOverlay = true)
        val payload = source.fraccionamiento("capital-norte")
        assertTrue(payload != null, "No decodificó con overlay")
        assertTrue(
            payload.venues.any { it.isPremium },
            "El overlay debería marcar negocios como premium",
        )
        assertTrue(
            payload.venues.any { it.isPro == true && it.plazaId != null },
            "Un local de plaza marcado premium debe quedar is_pro = true",
        )
    }
}

/**
 * El camino Pro de la ficha, de extremo a extremo sobre los fixtures reales.
 *
 * Existe porque en la base real ninguna ficha es Pro: sin el overlay sintético,
 * las secciones de pago (menú, ofertas, acción de contacto) no se pintan nunca
 * y un fallo ahí pasa inadvertido hasta que un negocio paga.
 */
class ProPathFixtureTest {

    private val fixtures = java.io.File("../fixtures")

    private fun source() = FakeVvnDataSource(
        FixtureReader { name ->
            java.io.File(fixtures, name).takeIf { it.isFile }?.readText()
        },
        devOverlay = true,
    )

    @Test
    fun `un negocio del overlay queda Pro y con contacto`() = kotlinx.coroutines.test.runTest {
        val overlay = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .parseToJsonElement(java.io.File(fixtures, "dev-overlay.json").readText())
            .let { it as kotlinx.serialization.json.JsonObject }
        val ids = overlay.getValue("premium_venue_ids")
            .let { it as kotlinx.serialization.json.JsonArray }
            .map { element -> (element as kotlinx.serialization.json.JsonPrimitive).content }
        assertTrue(ids.isNotEmpty(), "El overlay no marca ningún negocio como premium")

        val detail = source().venueDetail(ids.first())
        assertTrue(detail != null, "No decodificó la ficha del negocio Pro")

        val venue = detail.venue
        assertTrue(venue.isPremium, "El overlay debió marcarlo premium")
        assertTrue(
            com.clicklocal.vvn.rules.VenueGate.isPro(venue),
            "Un premium no se capa",
        )
        assertTrue(
            !venue.contact.phone.isNullOrBlank(),
            "El overlay debió darle teléfono; sin él la barra de acción no se pinta. " +
                "contacto=${venue.contact}",
        )
        assertTrue(
            com.clicklocal.vvn.rules.WhatsAppPhone.chatUrl(venue.contact.phone) != null,
            "El teléfono del overlay no normaliza: ${venue.contact.phone}",
        )
    }
}

/**
 * La acción principal de la ficha, calculada por el ViewModel sobre datos reales.
 *
 * Separa el "¿el dato llega?" del "¿la vista lo pinta?": si esto pasa y la barra
 * no aparece en pantalla, el fallo es de la capa de UI, no del núcleo.
 */
class PrimaryActionFixtureTest {

    private val fixtures = java.io.File("../fixtures")

    @Test
    // runBlocking y no runTest: el ViewModel corre en un dispatcher real, y el
    // tiempo virtual de runTest nunca avanzaría hasta que termine.
    fun `un negocio Pro con telefono produce la accion de WhatsApp`() =
        kotlinx.coroutines.runBlocking {
            val source = FakeVvnDataSource(
                FixtureReader { name ->
                    java.io.File(fixtures, name).takeIf { it.isFile }?.readText()
                },
                devOverlay = true,
            )
            val repository = com.clicklocal.vvn.repository.VvnRepository(source)

            val overlay = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                .parseToJsonElement(java.io.File(fixtures, "dev-overlay.json").readText())
                .let { it as kotlinx.serialization.json.JsonObject }
            val id = overlay.getValue("premium_venue_ids")
                .let { it as kotlinx.serialization.json.JsonArray }
                .first()
                .let { (it as kotlinx.serialization.json.JsonPrimitive).content }

            val viewModel = com.clicklocal.vvn.presentation.VenueDetailViewModel(
                repository = repository,
                scope = kotlinx.coroutines.CoroutineScope(
                    kotlinx.coroutines.Dispatchers.Default,
                ),
            )
            viewModel.load(id)
            // El repositorio hace el trabajo en Dispatchers.Default, así que hay
            // que esperar a que el estado se asiente: leer `value` de inmediato
            // devuelve el estado inicial de carga.
            val state = kotlinx.coroutines.withTimeout(10_000) {
                viewModel.state.first { !it.isLoading }
            }

            assertTrue(state.isPro, "Debería ser Pro")
            assertTrue(
                state.primaryAction is com.clicklocal.vvn.presentation.PrimaryAction.WhatsApp,
                "La acción principal debería ser WhatsApp, fue ${state.primaryAction}",
            )
            viewModel.close()
        }
}
