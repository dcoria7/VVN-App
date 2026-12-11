package com.clicklocal.vvn.owner

import com.clicklocal.vvn.model.DayHours
import com.clicklocal.vvn.model.HoursInterval
import com.clicklocal.vvn.rules.VenueHours
import kotlin.test.*
import kotlin.time.Instant
import kotlinx.serialization.json.*

class OwnerFormsTest {
    @Test fun onlyChangedFieldsAreSent() {
        val original=OwnerRecord("v","""{"name":"Café","type":"food","description":"Antes","cover_url":"https://legacy.invalid/cover.webp"}""")
        val patch=Json.parseToJsonElement(OwnerForms.patch("info",original,mapOf("description" to "Después"),false)).jsonObject
        assertEquals(setOf("description"),patch.keys)
        assertEquals("Después",patch["description"]!!.jsonPrimitive.content)
    }
    @Test fun noAdminFieldsAreAvailable() {
        val all=OwnerForms.sections.flatMap { OwnerForms.fields(it.key) }.map { it.key }
        assertFalse(OwnerForms.fields("info").any { it.key == "is_active" })
        assertFalse(OwnerForms.sections.any { it.key == "location" })
        for(key in listOf("is_premium","paid_until","brand_id","plaza_id","owner_id","bot_phone","type","status",
            "address","lat","lng","catalog_updated_on")) assertFalse(key in all)
        assertEquals(setOf("name", "category", "description", "tags"), OwnerForms.fields("info").map { it.key }.toSet())
        assertEquals(
            setOf("phone", "instagram", "contact_cta", "website_url", "rappi_url", "didi_url", "uber_eats_url"),
            OwnerForms.fields("contact").map { it.key }.toSet(),
        )
    }
    @Test fun numbersAndBooleansKeepTheirTypes() {
        val old=OwnerForms.defaults("services")
        val json=Json.parseToJsonElement(OwnerForms.patch("services",old,mapOf("name" to "Consulta","price" to "25.50","duration" to "30","is_available" to "true"),true)).jsonObject
        assertEquals(30,json["duration"]!!.jsonPrimitive.int)
        assertEquals(25.5,json["price"]!!.jsonPrimitive.double)
        assertTrue(json["is_available"]!!.jsonPrimitive.boolean)
    }
    @Test fun imageRemovalUsesNull() {
        val old=OwnerRecord("v","""{"logo_url":"https://legacy.invalid/logo.png"}""")
        val json=Json.parseToJsonElement(OwnerForms.patch("branding",old,mapOf("logo_url" to ""),false)).jsonObject
        assertEquals(JsonNull,json["logo_url"])
    }
    @Test fun promotionDatesUseTheBusinessTimezone() {
        val record=OwnerRecord("promo", """{"ends_at":"2026-11-28T05:59:59Z","starts_at":"2026-11-27T06:00:00Z"}""")
        assertEquals("2026-11-27",record.text("ends_at"))
        assertEquals("2026-11-27",record.text("starts_at"))
    }
    @Test fun splitHoursCloseAtLunchAndReopen() {
        val hours=List(7){DayHours(false,"09:00","13:00",listOf(HoursInterval("09:00","13:00"),HoursInterval("16:00","20:00")))}
        assertTrue(VenueHours.isOpenByHours(hours,Instant.parse("2026-11-27T16:00:00Z"))) // 10:00 local
        assertFalse(VenueHours.isOpenByHours(hours,Instant.parse("2026-11-27T20:00:00Z"))) // 14:00
        assertTrue(VenueHours.isOpenByHours(hours,Instant.parse("2026-11-27T23:00:00Z"))) // 17:00
        assertEquals("Hoy 09:00–13:00 / 16:00–20:00",VenueHours.todayHoursLabel(hours,Instant.parse("2026-11-27T23:00:00Z")))
    }
    @Test fun splitHoursSpillOverMidnight() {
        val hours=List(7){DayHours(false,"09:00","13:00",listOf(HoursInterval("09:00","13:00"),HoursInterval("22:00","02:00")))}
        assertTrue(VenueHours.isOpenByHours(hours,Instant.parse("2026-11-28T07:00:00Z")))
        assertFalse(VenueHours.isOpenByHours(hours,Instant.parse("2026-11-28T08:00:00Z")))
    }
    private fun doc(extra: String, venue: String) = OwnerDocument.fromJson(Json.parseToJsonElement(
        """{"venue":{"id":"v",$venue},"revision":3,"menu":[],"services":[],"photos":[],"promotions":[]$extra}""").jsonObject)
    @Test fun statusUsesTheServerEffectiveState() {
        val week = (1..7).joinToString(",") { """{"closed":false,"open":"09:00","close":"20:00"}""" }
        val manual = doc(""","effective_status":"closed","override_until":"2026-12-12T06:00:00Z"""", """"status":"open","opening_hours":[$week]""").status
        assertFalse(manual.isOpen); assertTrue(manual.hasHours); assertEquals("2026-12-12T06:00:00Z", manual.overrideUntil)
        assertEquals("Cerrado ahora", manual.title)
        assertTrue(manual.note.contains("Mañana vuelve"))
        val bySchedule = doc(""","effective_status":"open","override_until":null""", """"status":"closed","opening_hours":[$week]""").status
        assertTrue(bySchedule.isOpen); assertNull(bySchedule.overrideUntil)
        assertTrue(bySchedule.note.startsWith("Se calcula con tu horario"))
    }
    @Test fun statusWithoutScheduleOrOldApiUsesStoredStatus() {
        val status = doc("", """"status":"open","opening_hours":null""").status
        assertTrue(status.isOpen); assertFalse(status.hasHours)
        assertTrue(status.note.contains("hasta que lo cambies"))
    }
    @Test fun statusPatchOnlySendsStatus() {
        assertEquals("hours", OwnerForms.STATUS_SECTION)
        assertEquals(mapOf("status" to JsonPrimitive("closed")), Json.parseToJsonElement(OwnerForms.statusPatch(false)).jsonObject.toMap())
        assertEquals("open", Json.parseToJsonElement(OwnerForms.statusPatch(true)).jsonObject["status"]!!.jsonPrimitive.content)
    }
}
