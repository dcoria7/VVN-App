package com.clicklocal.vvn.data

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

private val androidIdPattern = Regex("[0-9a-f]{1,16}")

/** Aísla la identidad por ambiente y evita enviar ANDROID_ID en claro. */
fun androidVisitorId(androidId: String?, environment: String): String? {
    val id = androidId?.trim()?.lowercase()?.takeIf(androidIdPattern::matches) ?: return null
    val input = "vive-valle-norte:visitor:android:v1:$environment:$id"
    val digest = MessageDigest.getInstance("SHA-256").digest(input.encodeToByteArray())
    // UUID v8 (formato personalizado) con variante RFC, compatible con X-Visitor-Id.
    digest[6] = ((digest[6].toInt() and 0x0f) or 0x80).toByte()
    digest[8] = ((digest[8].toInt() and 0x3f) or 0x80).toByte()
    val bytes = ByteBuffer.wrap(digest)
    return UUID(bytes.long, bytes.long).toString()
}
