package com.clicklocal.vvn.repository

/**
 * Read result. SKIE bridges this `sealed class` to an exhaustively switched Swift enum.
 * This avoids Kotlin `Result` interop issues and makes the Swift compiler require error
 * handling.
 */
sealed class Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>()
    data class Failure(val error: VvnError) : Outcome<Nothing>()

    fun valueOrNull(): T? = (this as? Success)?.value
}

/** Error with a message suitable for residents. */
data class VvnError(
    val kind: Kind,
    /** Spanish text ready for display. */
    val message: String,
    /** True when the UI can offer "Reintentar". */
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
