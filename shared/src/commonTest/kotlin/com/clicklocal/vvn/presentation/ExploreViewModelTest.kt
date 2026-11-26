package com.clicklocal.vvn.presentation

import com.clicklocal.vvn.T
import com.clicklocal.vvn.data.FraccionamientoPayload
import com.clicklocal.vvn.data.RatingSummary
import com.clicklocal.vvn.data.VenueDetailPayload
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.data.VvnWriteDataSource
import com.clicklocal.vvn.model.Fraccionamiento
import com.clicklocal.vvn.model.Venue
import com.clicklocal.vvn.repository.InMemoryPreferences
import com.clicklocal.vvn.repository.VvnRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Tests del ViewModel de Explorar.
 *
 * La capa de presentación es donde el proyecto puso **las decisiones** (orden,
 * agrupación, paginación, filtros) y no tenía ni un test: los golden fixtures
 * cubren las reglas puras, pero no el ciclo de vida ni las carreras entre
 * cargas, que es justo donde estaban los defectos.
 *
 * Dos detalles de montaje que importan:
 *
 *  - El scope del ViewModel es **propio** y no el `TestScope`. Si fuera el del
 *    test, `runTest` esperaría a que terminen sus hijos y el ticker del minuto
 *    es un bucle infinito: el test se cuelga. Comparte el *scheduler*, que es lo
 *    que hace falta para que `advanceUntilIdle` lo controle.
 *  - Se entra por [ExploreViewModel.retry], no por `onAppear`, porque `retry`
 *    carga **sin** encender el ticker. Los tests que sí necesitan el ticker
 *    acotan el tiempo virtual a mano.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    /** Fuente controlable: responde con el coto que se le pida y puede tardar. */
    private class FakeSource(
        private val venuesBySlug: Map<String, List<Venue>>,
        private val delays: Map<String, Long> = emptyMap(),
    ) : VvnDataSource {
        var fraccionamientoCalls = 0
            private set

        override suspend fun fraccionamientos(): List<Fraccionamiento> =
            venuesBySlug.keys.map { slug -> Fraccionamiento(id = slug, name = slug, slug = slug) }

        override suspend fun fraccionamiento(slug: String): FraccionamientoPayload? {
            fraccionamientoCalls++
            delays[slug]?.let { delay(it) }
            val venues = venuesBySlug[slug] ?: return null
            return FraccionamientoPayload(
                fraccionamiento = Fraccionamiento(id = slug, name = slug, slug = slug),
                venues = venues,
            )
        }

        override suspend fun venueDetail(id: String): VenueDetailPayload? = null

        override suspend fun coupons(fraccionamiento: String?, cursor: String?, limit: Int) =
            error("Explorar no consulta cupones")

        override suspend fun feed(cursor: String?, limit: Int) =
            error("Explorar no consulta el feed")
    }

    /**
     * Monta el ViewModel sobre el scheduler del test.
     *
     * `scope` es el del propio test: así `advanceUntilIdle` controla las cargas.
     * Sirve para todo lo que entra por [ExploreViewModel.retry], que carga sin
     * encender el ticker; el test del ticker usa [tickerFixture].
     */
    private fun TestScope.fixture(
        source: VvnDataSource,
        preferences: InMemoryPreferences = InMemoryPreferences(),
    ): ExploreViewModel = ExploreViewModel(
        repository = VvnRepository(source, dispatcher = UnconfinedTestDispatcher(testScheduler)),
        preferences = preferences,
        clock = { T.MON_09 },
        scope = this,
    )

    /**
     * Igual, pero en `backgroundScope`: `runTest` lo cancela al terminar y no
     * espera a sus hijos, que es lo único que permite montar un ViewModel con el
     * ticker encendido (un bucle infinito) sin colgar el test.
     */
    private fun TestScope.tickerFixture(
        source: VvnDataSource,
        preferences: InMemoryPreferences = InMemoryPreferences(),
    ): ExploreViewModel = ExploreViewModel(
        repository = VvnRepository(source, dispatcher = UnconfinedTestDispatcher(testScheduler)),
        preferences = preferences,
        clock = { T.MON_09 },
        scope = backgroundScope,
    )

    private fun openEveryDay() = T.onlyDay(0, "08:00", "20:00")

    @Test
    fun `la carga publica los grupos ya ordenados`() = runTest {
        val source = FakeSource(
            mapOf(
                "coto" to listOf(
                    T.venue(id = "abierto", name = "Abierto", openingHours = openEveryDay()),
                    T.venue(id = "cerrado", name = "Cerrado", openingHours = T.closedAllWeek()),
                ),
            ),
        )
        val viewModel = fixture(source, InMemoryPreferences("coto"))

        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(1, state.openTotal, "el abierto va al grupo de abiertos")
        assertEquals(1, state.closedTotal, "el cerrado va al suyo")
        assertEquals("abierto", state.openVenues.single().id)
        assertFalse(state.isLoading)
    }

    @Test
    fun `una carga vieja no sobrescribe a la nueva`() = runTest {
        // La carrera real: el primer coto tarda, el vecino cambia de selector y
        // la respuesta lenta llegaba después, pintando los negocios del coto que
        // ya había abandonado.
        val source = FakeSource(
            venuesBySlug = mapOf(
                "lento" to listOf(T.venue(id = "del-lento", name = "Del lento")),
                "rapido" to listOf(T.venue(id = "del-rapido", name = "Del rápido")),
            ),
            delays = mapOf("lento" to 5_000L),
        )
        val viewModel = fixture(source, InMemoryPreferences("lento"))

        viewModel.retry()
        viewModel.selectFraccionamiento("rapido")
        advanceUntilIdle()

        assertEquals("rapido", viewModel.state.value.fraccionamiento?.slug)
        assertEquals(
            listOf("del-rapido"),
            viewModel.state.value.openVenues.map { it.id } +
                viewModel.state.value.closedVenues.map { it.id },
        )
    }

    @Test
    fun `un coto vacio limpia las tarjetas del anterior`() = runTest {
        // El early return de `recompute` conservaba el estado viejo cuando el
        // coto nuevo no traía negocios: se veían las tarjetas del otro coto.
        val source = FakeSource(
            mapOf(
                "con-negocios" to listOf(T.venue(id = "uno", name = "Uno")),
                "vacio" to emptyList(),
            ),
        )
        val viewModel = fixture(source, InMemoryPreferences("con-negocios"))

        viewModel.retry()
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.openTotal + viewModel.state.value.closedTotal)

        viewModel.selectFraccionamiento("vacio")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isEmpty, "el coto vacío debe quedar vacío")
        assertTrue(viewModel.state.value.openVenues.isEmpty())
        assertTrue(viewModel.state.value.closedVenues.isEmpty())
    }

    @Test
    fun `un coto guardado que ya no ofrece la API se reemplaza por el primero disponible`() = runTest {
        val preferences = InMemoryPreferences("capital-norte")
        val source = FakeSource(mapOf("zona-prueba" to emptyList()))
        val viewModel = fixture(source, preferences)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals("zona-prueba", viewModel.state.value.fraccionamiento?.slug)
        assertEquals("zona-prueba", preferences.fraccionamientoSlug)
    }

    @Test
    fun `la seleccion de Mas reemplaza el coto al volver a Explorar`() = runTest {
        val preferences = InMemoryPreferences("capital-norte")
        val source = FakeSource(
            mapOf(
                "capital-norte" to listOf(T.venue(id = "capital")),
                "valle-imperial" to listOf(T.venue(id = "imperial")),
            ),
        )
        val explore = fixture(source, preferences)
        val more = MoreViewModel(VvnRepository(source, UnconfinedTestDispatcher(testScheduler)), preferences, this)

        explore.retry()
        more.onAppear()
        advanceUntilIdle()
        more.selectFraccionamiento("inexistente")
        assertEquals("capital-norte", preferences.fraccionamientoSlug)
        more.selectFraccionamiento("valle-imperial")
        assertEquals("valle-imperial", more.state.value.selectedSlug)

        explore.onAppear()
        explore.onDisappear()
        advanceUntilIdle()
        assertEquals("valle-imperial", preferences.fraccionamientoSlug)
        assertEquals("valle-imperial", explore.state.value.fraccionamiento?.slug)
        val cards = explore.state.value.openVenues + explore.state.value.closedVenues
        assertEquals(listOf("imperial"), cards.map { it.id })
    }

    @Test
    fun `pedir mas paginas no vuelve a la red`() = runTest {
        val many = (1..25).map { i ->
            T.venue(id = "v$i", name = "Negocio $i", openingHours = openEveryDay())
        }
        val source = FakeSource(mapOf("coto" to many))
        val viewModel = fixture(source, InMemoryPreferences("coto"))

        viewModel.retry()
        advanceUntilIdle()
        assertEquals(10, viewModel.state.value.openVenues.size, "la primera página son 10")
        assertTrue(viewModel.state.value.hasMoreOpen)

        viewModel.loadMoreOpen()
        assertEquals(20, viewModel.state.value.openVenues.size)
        viewModel.loadMoreOpen()
        assertEquals(25, viewModel.state.value.openVenues.size)
        assertFalse(viewModel.state.value.hasMoreOpen)
        assertEquals(1, source.fraccionamientoCalls, "paginar es local, no pega a la red")
    }

    @Test
    fun `escribir en el buscador reinicia la paginacion`() = runTest {
        val many = (1..25).map { i ->
            T.venue(id = "v$i", name = "Negocio $i", openingHours = openEveryDay())
        }
        val source = FakeSource(mapOf("coto" to many))
        val viewModel = fixture(source, InMemoryPreferences("coto"))

        viewModel.retry()
        advanceUntilIdle()
        viewModel.loadMoreOpen()
        assertEquals(20, viewModel.state.value.openVenues.size)

        viewModel.onQueryChange("negocio")
        assertEquals(10, viewModel.state.value.openVenues.size, "vuelve a la primera página")
    }

    @Test
    fun `la busqueda espera el debounce y registra la demanda una vez por coto`() = runTest {
        val catalog = FakeSource(
            mapOf(
                "primero" to listOf(
                    T.venue(id = "cafe", name = "Café", category = "cafeteria"),
                    T.venue(id = "pan", name = "La Espiga", category = "panaderia"),
                ),
                "segundo" to emptyList(),
            ),
            delays = mapOf("primero" to 1_000),
        )
        val events = mutableListOf<Triple<String, String, String>>()
        val source = object : VvnDataSource by catalog, VvnWriteDataSource {
            override suspend fun track(event: String, meta: Map<String, String>, fraccionamientoId: String?) {
                events += Triple(event, meta.getValue("q"), requireNotNull(fraccionamientoId))
            }

            override suspend fun recordVenueStat(venueId: String, kind: String) = error("No es una búsqueda")
            override suspend fun recordPromotionStats(ids: List<String>, kind: String) = error("No es una búsqueda")
            override suspend fun rating(venueId: String): RatingSummary? = error("No es una búsqueda")
            override suspend fun submitRating(venueId: String, stars: Int) = error("No es una búsqueda")
            override suspend fun registerDevice(token: String, topics: List<String>) = error("No es una búsqueda")
        }
        val viewModel = fixture(source, InMemoryPreferences("primero"))

        viewModel.retry()
        viewModel.onQueryChange("caf")
        advanceTimeBy(500)
        viewModel.onQueryChange("  CAFÉ  ")
        advanceTimeBy(1_399)
        runCurrent()
        assertTrue(events.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(Triple("search", "cafe", "primero")), events)

        viewModel.onChipSelect("panaderia")
        viewModel.onQueryChange("café molido")
        viewModel.onQueryChange("cafe")
        advanceUntilIdle()
        assertEquals(1, events.size)

        viewModel.onQueryChange("espiga")
        viewModel.onChipSelect("cafeteria")
        advanceUntilIdle()
        assertEquals(Triple("search", "espiga", "primero"), events.last())
        assertEquals(2, events.size)

        viewModel.onQueryChange("farmacia")
        viewModel.onDisappear()
        advanceUntilIdle()
        assertEquals(2, events.size)

        viewModel.selectFraccionamiento("segundo")
        advanceUntilIdle()
        viewModel.onQueryChange("cafe")
        advanceUntilIdle()
        assertEquals(
            listOf(
                Triple("search", "cafe", "primero"),
                Triple("search", "espiga", "primero"),
                Triple("search", "cafe", "segundo"),
                Triple("search_no_results", "cafe", "segundo"),
            ),
            events,
        )
    }

    @Test
    fun `el ticker se apaga al salir de la pantalla`() = runTest {
        // Importa para la batería: el recálculo por minuto no debe seguir
        // corriendo cuando la pantalla ya no está visible.
        val source = FakeSource(mapOf("coto" to listOf(T.venue(id = "uno", name = "Uno"))))
        val viewModel = tickerFixture(source, InMemoryPreferences("coto"))

        viewModel.onAppear()
        // Acotado a propósito: con el ticker encendido, `advanceUntilIdle`
        // avanzaría el tiempo virtual para siempre.
        advanceTimeBy(2.minutes)
        runCurrent()
        assertTrue(viewModel.state.value.openTotal + viewModel.state.value.closedTotal > 0)

        viewModel.onDisappear()
        // Ahora sí puede terminar: si el ticker siguiera vivo, esta línea se
        // colgaría avanzando minutos virtuales sin fin.
        advanceUntilIdle()
    }
}
