package com.clicklocal.vvn.rules

import com.clicklocal.vvn.model.DayHours
import com.clicklocal.vvn.model.Promotion
import com.clicklocal.vvn.model.VenueStatus
import com.clicklocal.vvn.data.VvnJson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Paridad con el repo web.
 *
 * `fixtures/rules.json` lo genera `scripts/export-rule-fixtures.ts` **ejecutando
 * las implementaciones de TypeScript que usa el sitio**. Aquí se corre el puerto
 * de Kotlin contra esos mismos pares entrada→salida.
 *
 * Es la pieza que más vale de todo el núcleo: si alguien cambia una regla en la
 * web y regenera el JSON, estos tests se caen y las apps no se quedan viejas en
 * silencio. Si el JSON no existe todavía, los tests se saltan en vez de fallar,
 * para que un clon nuevo del repo no esté roto de entrada.
 *
 * Fuera de alcance a propósito: `formatPromoValidity` y `normalizeWhatsAppPhone`
 * viven dentro de `VenueDetail.tsx` (componente cliente con imports de CSS) y no
 * se pueden importar desde un script de Node sin extraerlas antes a `src/lib/`.
 * Su paridad depende de los tests a mano de [PromotionsTest] y
 * [WhatsAppPhoneTest]. Extraerlas en la web cerraría ese hueco.
 */
class GoldenParityTest {

    private val cases: JsonObject? by lazy {
        if (!GoldenFixtures.isAvailable) return@lazy null
        VvnJson.instance.parseToJsonElement(GoldenFixtures.json)
            .jsonObject["cases"]?.jsonObject
    }

    private val constants: JsonObject? by lazy {
        if (!GoldenFixtures.isAvailable) return@lazy null
        VvnJson.instance.parseToJsonElement(GoldenFixtures.json)
            .jsonObject["constants"]?.jsonObject
    }

    /** Corre un bloque por cada caso; si no hay fixtures, no hace nada. */
    private fun forEachCase(rule: String, block: (JsonObject) -> Unit) {
        val list = cases?.get(rule)?.jsonArray ?: return
        assertTrue(list.isNotEmpty(), "El golden de '$rule' está vacío")
        list.forEachIndexed { index, element ->
            try {
                block(element.jsonObject)
            } catch (failure: AssertionError) {
                throw AssertionError("$rule[$index]: ${failure.message}\n  caso: $element")
            }
        }
    }

    private fun JsonObject.instant(key: String): Instant =
        Instant.parse(getValue(key).jsonPrimitive.content)

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private fun JsonElement.toDayHours(): List<DayHours>? {
        if (this !is JsonArray) return null
        return map { day ->
            // El jsonb de la web puede traer huecos: [día, null, {closed:true}].
            if (day is JsonNull) return@map DayHours(closed = true)
            val obj = day.jsonObject
            DayHours(
                closed = obj["closed"]?.jsonPrimitive?.booleanOrNull ?: false,
                open = obj["open"]?.jsonPrimitive?.contentOrNull ?: "09:00",
                close = obj["close"]?.jsonPrimitive?.contentOrNull ?: "18:00",
            )
        }
    }

    // ── Constantes ───────────────────────────────────────────────────────────

    @Test
    fun constantes() {
        val source = constants ?: return
        assertEquals(
            source.getValue("DAY_LABELS").jsonArray.map { it.jsonPrimitive.content },
            VenueHours.DAY_LABELS,
        )
        assertEquals(
            source.getValue("MIN_RATINGS_TO_SHOW").jsonPrimitive.int,
            VenueRating.MIN_RATINGS_TO_SHOW,
        )
        assertEquals(
            source.getValue("DAILY_UPDATE_TTL_MS").jsonPrimitive.long(),
            DailyUpdateFreshness.TTL.inWholeMilliseconds,
        )
        assertEquals(
            source.getValue("SUGGESTION_THRESHOLD").jsonPrimitive.double,
            VenueSearch.SUGGESTION_THRESHOLD,
        )
        // El orden del arreglo de giros define el orden de los chips del filtro.
        assertEquals(
            source.getValue("VENUE_CATEGORY_VALUES").jsonArray.map { it.jsonPrimitive.content },
            VenueCategory.ALL.map { it.value },
        )
    }

    private fun JsonPrimitive.long(): Long = content.toLong()

    // ── Horarios ─────────────────────────────────────────────────────────────

    @Test
    fun nowInGuadalajara() = forEachCase("nowInGuadalajara") { case ->
        val expected = case.getValue("expected").jsonObject
        val actual = VenueHours.nowInGuadalajara(case.instant("now"))
        assertEquals(expected.getValue("day").jsonPrimitive.int, actual.day, "día")
        assertEquals(expected.getValue("minutes").jsonPrimitive.int, actual.minutes, "minutos")
        assertEquals(expected.getValue("seconds").jsonPrimitive.int, actual.seconds, "segundos")
    }

    @Test
    fun isOpenByHours() = forEachCase("isOpenByHours") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.boolean,
            VenueHours.isOpenByHours(
                case.getValue("hours").toDayHours(),
                case.instant("now"),
            ),
        )
    }

    @Test
    fun getEffectiveStatus() = forEachCase("getEffectiveStatus") { case ->
        val raw = case.getValue("venue").jsonObject
        val venue = com.clicklocal.vvn.T.venue(
            status = raw.str("status").toStatus(),
            openingHours = raw["opening_hours"]?.toDayHours(),
            statusOverride = raw.str("status_override")?.toStatus(),
            statusOverrideUntil = raw.str("status_override_until"),
        )
        val now = case.instant("now")
        assertEquals(
            case.getValue("expected").jsonPrimitive.content.toStatus(),
            VenueHours.effectiveStatus(venue, now),
            "estado efectivo",
        )
        assertEquals(
            case.getValue("expectedHasOverride").jsonPrimitive.boolean,
            VenueHours.hasActiveOverride(venue, now),
            "override vigente",
        )
    }

    private fun String?.toStatus(): VenueStatus =
        if (this == "open") VenueStatus.OPEN else VenueStatus.CLOSED

    @Test
    fun todayHoursLabel() = forEachCase("todayHoursLabel") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.content,
            VenueHours.todayHoursLabel(
                case.getValue("hours").toDayHours(),
                case.instant("now"),
            ),
        )
    }

    @Test
    fun parseOpeningHours() = forEachCase("parseOpeningHours") { case ->
        val raw = case.getValue("raw")
        // La web recibe `unknown` del jsonb y tolera basura (un string, un número
        // en `open`). Aquí eso no puede llegar: kotlinx-serialization ya falló o
        // ya saneó antes. Solo se comparan los casos que sí son representables.
        if (raw !is JsonArray && raw !is JsonNull) return@forEachCase
        val input = raw.toDayHours()
        val actual = VenueHours.sanitize(input)
        val expected = case.getValue("expected")
        if (expected is JsonNull) {
            assertNull(actual)
        } else {
            val expectedDays = expected.toDayHours()!!
            assertEquals(expectedDays.size, actual?.size, "cantidad de días")
            // Solo se comparan los días que la web no rellenó con su propio
            // default por dato inválido (un `open` numérico, p. ej.).
            expectedDays.forEachIndexed { index, day ->
                if (input?.getOrNull(index) != null) {
                    assertEquals(day.closed, actual!![index].closed, "día $index closed")
                }
            }
        }
    }

    // ── Promociones ──────────────────────────────────────────────────────────

    @Test
    fun isPromotionLive() = forEachCase("isPromotionLive") { case ->
        val promo = VvnJson.instance.decodeFromJsonElement(
            Promotion.serializer(),
            case.getValue("promotion"),
        )
        assertEquals(
            case.getValue("expected").jsonPrimitive.boolean,
            Promotions.isLive(promo, Instant.parse(case.getValue("nowIso").jsonPrimitive.content)),
        )
    }

    // ── Calificaciones ───────────────────────────────────────────────────────

    @Test
    fun buildVenueRating() = forEachCase("buildVenueRating") { case ->
        val expected = case.getValue("expected").jsonObject
        val actual = VenueRating.build(
            sum = case.getValue("sum").jsonPrimitive.int,
            count = case.getValue("count").jsonPrimitive.int,
        )
        val expectedAvg = expected.getValue("avg").jsonPrimitive.double
        assertTrue(
            abs(expectedAvg - actual.avg) < 1e-12,
            "promedio: esperado $expectedAvg, obtenido ${actual.avg}",
        )
        assertEquals(expected.getValue("count").jsonPrimitive.int, actual.count, "conteo")
        assertEquals(expected.getValue("show").jsonPrimitive.boolean, actual.show, "show")
    }

    // ── Frescura del día ─────────────────────────────────────────────────────

    @Test
    fun isDailyUpdateFresh() = forEachCase("isDailyUpdateFresh") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.boolean,
            DailyUpdateFreshness.isFresh(case.str("updatedAt"), case.instant("now")),
        )
    }

    // ── Slug y rutas ─────────────────────────────────────────────────────────

    @Test
    fun slugifyName() = forEachCase("slugifyName") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.content,
            // La web hace trim antes de slugificar (normalizeVenueNameSlug).
            VenuePath.slugify(case.getValue("input").jsonPrimitive.content.trim()),
        )
    }

    @Test
    fun buildVenuePath() = forEachCase("buildVenuePath") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.content,
            VenuePath.webPath(case.getValue("id").jsonPrimitive.content, case.str("name")),
        )
    }

    @Test
    fun isUuid() = forEachCase("isUuid") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.boolean,
            VenuePath.isUuid(case.getValue("value").jsonPrimitive.content),
        )
    }

    // ── Búsqueda ─────────────────────────────────────────────────────────────

    @Test
    fun normalizeSearchText() = forEachCase("normalizeSearchText") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.content,
            VenueSearch.normalize(case.getValue("input").jsonPrimitive.content),
        )
    }

    @Test
    fun venueSearchText() = forEachCase("venueSearchText") { case ->
        val fields = case.getValue("fields").jsonObject
        assertEquals(
            case.getValue("expected").jsonPrimitive.content,
            VenueSearch.haystackOfFields(
                name = fields.getValue("name").jsonPrimitive.content,
                plazaName = fields.str("plazaName"),
                sub = fields.str("sub"),
                category = fields.str("category"),
                categoryLabel = fields.str("categoryLabel"),
                description = fields.str("description"),
                address = fields.str("address"),
                tags = fields["tags"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(),
            ),
        )
    }

    @Test
    fun matchesSearchTokens() = forEachCase("matchesSearchTokens") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.boolean,
            VenueSearch.matches(
                case.getValue("queryNorm").jsonPrimitive.content,
                case.getValue("haystack").jsonPrimitive.content,
            ),
        )
    }

    @Test
    fun searchSuggestionScore() = forEachCase("searchSuggestionScore") { case ->
        val expected = case.getValue("expected").jsonPrimitive.double
        val actual = VenueSearch.suggestionScore(
            case.getValue("queryNorm").jsonPrimitive.content,
            case.getValue("haystack").jsonPrimitive.content,
        )
        assertTrue(
            abs(expected - actual) < 1e-12,
            "score: esperado $expected, obtenido $actual",
        )
    }

    // ── Giros ────────────────────────────────────────────────────────────────

    @Test
    fun venueCategoryLabel() = forEachCase("venueCategoryLabel") { case ->
        assertEquals(
            case.str("expected"),
            VenueCategory.label(case.getValue("value").jsonPrimitive.content),
        )
    }

    @Test
    fun normalizeVenueCategory() = forEachCase("normalizeVenueCategory") { case ->
        assertEquals(
            case.str("expected"),
            VenueCategory.normalize(case.str("raw")),
        )
    }
}
