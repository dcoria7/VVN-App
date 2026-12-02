package com.clicklocal.vvn.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

/**
 * Shared JSON configuration. `SnakeCase` maps idiomatic Kotlin names to API keys such as
 * `is_premium`, `opening_hours` and `logo_url`. Keep `ignoreUnknownKeys` enabled so
 * released apps can read responses with newly added fields.
 */
object VvnJson {
    val instance: Json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        isLenient = true
    }
}
