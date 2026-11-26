package com.clicklocal.vvn.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

/**
 * Configuración única de JSON para todo el núcleo.
 *
 * `SnakeCase` es lo que permite escribir el modelo en camelCase idiomático y que
 * de todas formas calce con los nombres de la API, que espejean los tipos de
 * TypeScript (`is_premium`, `opening_hours`, `logo_url`).
 *
 * `ignoreUnknownKeys` no es opcional: la API va a crecer con campos nuevos y una
 * app ya publicada tiene que seguir funcionando sin actualizarse.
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
