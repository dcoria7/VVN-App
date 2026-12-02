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
 * Verify parity with the web repository. `scripts/export-rule-fixtures.ts` generates
 * `fixtures/rules.json` by running the TypeScript implementations. Run the Kotlin ports
 * against the same input/output pairs and skip if the export is absent.
 * `formatPromoValidity` and `normalizeWhatsAppPhone` live in `VenueDetail.tsx`; its CSS
 * imports prevent direct use from Node. [PromotionsTest] and [WhatsAppPhoneTest] cover them
 * until they can be moved to `src/lib/`.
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

    /** Run once per fixture case. Do nothing if fixtures are absent. */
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
            // The web's jsonb may contain gaps, such as [day, null, {closed:true}].
            if (day is JsonNull) return@map DayHours(closed = true)
            val obj = day.jsonObject
            DayHours(
                closed = obj["closed"]?.jsonPrimitive?.booleanOrNull ?: false,
                open = obj["open"]?.jsonPrimitive?.contentOrNull ?: "09:00",
                close = obj["close"]?.jsonPrimitive?.contentOrNull ?: "18:00",
            )
        }
    }

    // ── Constants ────────────────────────────────────────────────────────────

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
        // Category array order sets the filter chip order.
        assertEquals(
            source.getValue("VENUE_CATEGORY_VALUES").jsonArray.map { it.jsonPrimitive.content },
            VenueCategory.ALL.map { it.value },
        )
    }

    private fun JsonPrimitive.long(): Long = content.toLong()

    // ── Opening hours ────────────────────────────────────────────────────────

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
        // The web receives `unknown` jsonb values and tolerates malformed input such as
        // numeric `open`. Kotlin serialization has already rejected or sanitized those
        // inputs, so compare only representable cases.
        if (raw !is JsonArray && raw !is JsonNull) return@forEachCase
        val input = raw.toDayHours()
        val actual = VenueHours.sanitize(input)
        val expected = case.getValue("expected")
        if (expected is JsonNull) {
            assertNull(actual)
        } else {
            val expectedDays = expected.toDayHours()!!
            assertEquals(expectedDays.size, actual?.size, "cantidad de días")
            // Compare only days that the web did not replace with its own default after
            // invalid input, such as numeric `open`.
            expectedDays.forEachIndexed { index, day ->
                if (input?.getOrNull(index) != null) {
                    assertEquals(day.closed, actual!![index].closed, "día $index closed")
                }
            }
        }
    }

    // ── Promotions ───────────────────────────────────────────────────────────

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

    // ── Ratings ──────────────────────────────────────────────────────────────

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

    // ── Daily update freshness ───────────────────────────────────────────────

    @Test
    fun isDailyUpdateFresh() = forEachCase("isDailyUpdateFresh") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.boolean,
            DailyUpdateFreshness.isFresh(case.str("updatedAt"), case.instant("now")),
        )
    }

    // ── Slugs and routes ─────────────────────────────────────────────────────

    @Test
    fun slugifyName() = forEachCase("slugifyName") { case ->
        assertEquals(
            case.getValue("expected").jsonPrimitive.content,
            // The web trims before generating the slug in normalizeVenueNameSlug.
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

    // ── Search ───────────────────────────────────────────────────────────────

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

    // ── Categories ───────────────────────────────────────────────────────────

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
