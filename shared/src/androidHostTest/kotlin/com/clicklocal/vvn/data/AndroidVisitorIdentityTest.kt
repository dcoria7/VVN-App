package com.clicklocal.vvn.data

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AndroidVisitorIdentityTest {
    @Test
    fun sameDeviceKeepsIdentityAndEnvironmentsStaySeparate() {
        val id = assertNotNull(androidVisitorId("0123456789abcdef", "staging"))
        assertEquals(id, androidVisitorId(" 0123456789ABCDEF ", "staging"))
        assertNotEquals(id, androidVisitorId("0123456789abcdef", "production"))
        assertNotEquals(id, androidVisitorId("fedcba9876543210", "staging"))
        assertEquals(8, UUID.fromString(id).version())
        assertEquals(2, UUID.fromString(id).variant())
    }

    @Test
    fun missingDeviceIdentityDoesNotCreateARandomVisitor() {
        assertNull(androidVisitorId(null, "staging"))
        assertNull(androidVisitorId("", "staging"))
        assertNull(androidVisitorId("invalid-id", "staging"))
    }
}
