package com.clicklocal.vvn.data

import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assume.assumeTrue
import kotlin.test.*

/** Opt-in integration against the local API, which identifies itself as staging. */
class LiveStagingApiTest {
    @Test fun `cliente real contra staging con fixtures aislados`() = runBlocking {
        val manifestPath = System.getenv("VVN_STAGING_FIXTURES")
        assumeTrue("Requiere manifiesto de vvn-pruebas y API local activa", manifestPath != null)
        val manifest = Json.parseToJsonElement(File(manifestPath!!).readText()).jsonObject
        assertEquals("https://msfrkqfvdhyjnktwuhzd.supabase.co", manifest["projectUrl"]!!.jsonPrimitive.content)
        val actors = manifest["actors"]!!.jsonArray
        fun fixtures(name: String) = actors.first { it.jsonObject["name"]!!.jsonPrimitive.content == name }.jsonObject["fixtures"]!!.jsonObject
        val own = fixtures("VVN"); val other = fixtures("OTHER")
        fun id(type: String) = own[type]!!.jsonObject["id"]!!.jsonPrimitive.content
        val slug = manifest["slug"]!!.jsonPrimitive.content
        val api = makeHttpVvnDataSource("http://127.0.0.1:3123/api/v1", "staging", UUID.randomUUID().toString())
        assertEquals("staging", api.config().environment)
        assertTrue(api.fraccionamientos().any { it.id == id("fracc") })
        val directory = assertNotNull(api.fraccionamiento(slug))
        assertEquals(id("fracc"), directory.fraccionamiento.id)
        val detail = assertNotNull(api.venueDetail(id("venue")))
        assertEquals(id("venue"), detail.venue.id)
        assertEquals(1, detail.menuItems.size); assertEquals(1, detail.services.size)
        assertEquals(1, detail.photos.size); assertEquals(1, detail.promotions.size)
        assertNotNull(detail.plaza)
        assertEquals(id("plaza"), api.plaza(id("plaza"))?.plaza?.id)
        assertEquals(id("parque"), api.parque(id("parque"))?.parque?.id)
        assertEquals(id("venue"), api.resolveVenue(id("venue"))?.id)
        assertEquals(id("venue"), api.resolveVenue("negocio-${id("venue").take(8)}")?.id)
        assertTrue(api.feed().total >= 1)
        assertTrue(api.coupons(slug).groups.any { it.venueId == id("venue") })
        assertTrue(api.blog().posts.any { it.id == id("blog") })
        assertEquals(id("blog"), api.blogPost(slug)?.post?.id)
        val foreignId = other["venue"]!!.jsonObject["id"]!!.jsonPrimitive.content
        assertNull(api.venueDetail(foreignId))
        assertNull(api.rating(foreignId))
        api.recordVenueStat(id("venue"), "view")
        api.recordVvnStat(id("plaza"), "plaza")
        assertEquals(1, api.recordPromotionStats(listOf(id("promo")), "view").recorded)
        assertNull(api.rating(id("venue"))?.mine)
        assertEquals(5, api.submitRating(id("venue"), 5).mine)
        assertEquals(4, api.submitRating(id("venue"), 4).mine)
        assertEquals(4, api.rating(id("venue"))?.mine)
        api.track("app_open", mapOf("test" to "mobile-staging"))
        assertEquals("unavailable", assertFailsWith<VvnApiException> { api.registerDevice("synthetic", emptyList()) }.code)
    }
}
