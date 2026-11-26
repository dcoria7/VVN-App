package com.clicklocal.vvn.data

/**
 * Lee un fixture por nombre de archivo ("fracc-capital-norte.json").
 *
 * Los fixtures de datos pesan ~500 KB en total, así que no se incrustan como
 * constantes de Kotlin: cada app los lleva en sus propios recursos (assets en
 * Android, bundle en iOS) y le pasa al núcleo la implementación que sabe leerlos.
 * Así el núcleo no depende de ninguna API de recursos de plataforma.
 *
 * Esto desaparece junto con [FakeVvnDataSource] cuando la API esté conectada.
 */
fun interface FixtureReader {
    fun read(name: String): String?
}

/** Implementación en memoria, para tests. */
class MapFixtureReader(private val entries: Map<String, String>) : FixtureReader {
    override fun read(name: String): String? = entries[name]
}
