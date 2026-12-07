package com.clicklocal.vvn.push

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PushOpenEvent(val campaignId: String, val receipt: String, val appVersion: String, val openedAtMs: Long)

/** Only voluntary push taps enter this bounded buffer. Platform adapters own encrypted storage. */
class PushOpenBuffer(private val environment: String, serialized: String, nowMillis: Long) {
    private val json = Json { ignoreUnknownKeys = true }
    private var events = try { json.decodeFromString<List<PushOpenEvent>>(serialized) }
        catch (_: Exception) { emptyList() }
    init { prune(nowMillis) }
    fun snapshot(): String = json.encodeToString(events)
    fun clear() { events = emptyList() }
    fun remove(receipt: String) { events = events.filterNot { it.receipt == receipt } }
    fun next(nowMillis: Long): PushOpenEvent? { prune(nowMillis); return events.firstOrNull() }
    fun recordTap(measurementEnabled: Boolean, notificationsEnabled: Boolean, payloadEnvironment: String,
                  campaignId: String, receipt: String, appVersion: String, nowMillis: Long): Boolean {
        if (!measurementEnabled || !notificationsEnabled || payloadEnvironment != environment ||
            !campaignId.matches(UUID) || !receipt.matches(RECEIPT) || !appVersion.matches(VERSION)) return false
        if (events.any { it.receipt == receipt }) return false
        prune(nowMillis)
        events = (events + PushOpenEvent(campaignId.lowercase(), receipt, appVersion, nowMillis)).takeLast(64)
        return true
    }
    private fun prune(now: Long) {
        events = events.filter { it.openedAtMs in (now - WINDOW)..(now + 300_000) &&
            it.campaignId.matches(UUID) && it.receipt.matches(RECEIPT) && it.appVersion.matches(VERSION) }.distinctBy { it.receipt }.takeLast(64)
    }
    companion object {
        private const val WINDOW = 30L * 24 * 60 * 60 * 1_000
        private val UUID = Regex("[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-4[a-fA-F0-9]{3}-[89aAbB][a-fA-F0-9]{3}-[a-fA-F0-9]{12}")
        private val RECEIPT = Regex("[a-f0-9]{64}")
        private val VERSION = Regex("[A-Za-z0-9.+_-]{1,32}")
    }
}
