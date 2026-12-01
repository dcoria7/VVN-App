package com.clicklocal.vvn.repository

/**
 * Preferencias que persisten entre arranques.
 *
 * El selector de fraccionamiento de la web es un segmented control que navega;
 * en la app se vuelve **preferencia persistente**, cambiable desde la barra de
 * navegación. Por eso vive aquí y no en el estado de una pantalla.
 *
 * Cada plataforma la implementa con lo suyo (DataStore en Android, UserDefaults
 * en iOS) porque no vale la pena arrastrar una dependencia de almacenamiento al
 * núcleo para guardar un string.
 */
interface VvnPreferences {
    /** Slug del fraccionamiento elegido. `null` = nunca eligió. */
    var fraccionamientoSlug: String?

    /** Sanitized incoming link context; no raw URLs or visitor identifiers. */
    var firstIncomingLink: String?
    var latestIncomingLink: String?
}

/** Para tests y previews. */
class InMemoryPreferences(
    override var fraccionamientoSlug: String? = null,
    override var firstIncomingLink: String? = null,
    override var latestIncomingLink: String? = null,
) : VvnPreferences
