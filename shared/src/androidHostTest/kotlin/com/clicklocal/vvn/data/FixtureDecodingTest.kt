package com.clicklocal.vvn.data

import com.clicklocal.vvn.model.Fraccionamiento
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer

/**
 * Real fixtures must decode. androidHostTest runs on the JVM to read files from disk, which
 * commonTest cannot do portably. This catches schema mismatches before they surface as a
 * generic response error on the emulator.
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
 * Exercise the Pro detail flow with real fixtures and the synthetic overlay. The captured
 * catalog has no Pro listings, so the overlay is needed to cover paid sections such as
 * menus, offers and contact actions.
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
 * Verify that the ViewModel derives the primary action from real data. A missing action bar
 * after this passes points to the UI layer.
 */
class PrimaryActionFixtureTest {

    private val fixtures = java.io.File("../fixtures")

    @Test
    // Use runBlocking. The ViewModel uses a real dispatcher that runTest's virtual
    // scheduler cannot advance.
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
            // The repository runs on Dispatchers.Default. Wait for the loaded state because
            // reading `value` immediately returns the initial loading state.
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
