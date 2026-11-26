package com.clicklocal.vvn.repository

/**
 * Resultado de una lectura. Se usa una `sealed class` en vez del `Result` de
 * Kotlin porque `Result` no cruza bien a Swift, y SKIE convierte las sealed
 * classes en enums con `switch` exhaustivo: en iOS el compilador obliga a
 * manejar el error, que es justo lo que queremos (cero pantallas muertas).
 */
sealed class Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>()
    data class Failure(val error: VvnError) : Outcome<Nothing>()

    fun valueOrNull(): T? = (this as? Success)?.value
}

/** Error ya traducido a algo que se le puede mostrar a un vecino. */
data class VvnError(
    val kind: Kind,
    /** Texto en español, listo para pantalla. */
    val message: String,
    /** `true` si tiene sentido ofrecer "Reintentar". */
    val isRetryable: Boolean = true,
) {
    enum class Kind { NETWORK, NOT_FOUND, SERVER, DECODING, UNKNOWN }

    companion object {
        fun network() = VvnError(
            Kind.NETWORK,
            "No pudimos conectarnos. Revisa tu internet e inténtalo de nuevo.",
        )

        fun notFound(what: String = "Esto") = VvnError(
            Kind.NOT_FOUND,
            "$what ya no está disponible.",
            isRetryable = false,
        )

        fun decoding() = VvnError(
            Kind.DECODING,
            "Recibimos una respuesta que no entendimos. Vuelve a intentarlo.",
        )

        fun unknown() = VvnError(
            Kind.UNKNOWN,
            "Algo salió mal. Vuelve a intentarlo.",
        )
    }
}
