package com.clicklocal.vvn.push

import kotlin.test.*

class PushOpenBufferTest {
    private val campaign = "b927300f-930e-4bb4-9ab4-d01b9855a4de"
    private val receipt = "a".repeat(64)
    private val now = 1_800_000_000_000L
    @Test fun `tap requires separate consent and the matching environment`() {
        val buffer = PushOpenBuffer("production", "[]", now)
        assertFalse(buffer.recordTap(false, true, "production", campaign, receipt, "1.0.0", now))
        assertFalse(buffer.recordTap(true, false, "production", campaign, receipt, "1.0.0", now))
        assertFalse(buffer.recordTap(true, true, "staging", campaign, receipt, "1.0.0", now))
        assertNull(buffer.next(now))
        assertTrue(buffer.recordTap(true, true, "production", campaign, receipt, "1.0.0", now))
        assertFalse(buffer.recordTap(true, true, "production", campaign, receipt, "1.0.0", now))
        assertEquals(campaign, buffer.next(now)?.campaignId)
    }
    @Test fun `persisted events restore without adding identifiers and can be purged`() {
        val buffer = PushOpenBuffer("production", "[]", now)
        buffer.recordTap(true, true, "production", campaign, receipt, "1.0.0", now)
        val restored = PushOpenBuffer("production", buffer.snapshot(), now + 10)
        assertEquals(receipt, restored.next(now)?.receipt)
        restored.clear()
        assertEquals("[]", restored.snapshot())
    }
    @Test fun `old malformed and duplicate records cannot grow the buffer`() {
        assertNull(PushOpenBuffer("production", "corrupt", now).next(now))
        val buffer = PushOpenBuffer("production", "[]", now)
        assertFalse(buffer.recordTap(true, true, "production", "bad", receipt, "1.0.0", now))
        assertFalse(buffer.recordTap(true, true, "production", campaign, "bad", "1.0.0", now))
        repeat(80) { n -> buffer.recordTap(true, true, "production", campaign, n.toString(16).padStart(64, '0'), "1.0.0", now) }
        var count = 0
        while (buffer.next(now) != null) { buffer.remove(buffer.next(now)!!.receipt); count++ }
        assertEquals(64, count)
        buffer.recordTap(true, true, "production", campaign, receipt, "1.0.0", now)
        assertNull(buffer.next(now + 31L * 24 * 60 * 60 * 1_000))
    }
}
