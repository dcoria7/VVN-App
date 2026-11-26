package com.clicklocal.vvn.android.platform

import android.content.res.AssetManager
import com.clicklocal.vvn.data.FixtureReader

/**
 * Lee los fixtures de `assets/fixtures/`.
 *
 * Los fixtures pesan ~520 KB, así que viven en los assets del APK y no como
 * constantes de Kotlin en el núcleo. Esto desaparece junto con el
 * `FakeVvnDataSource` cuando la API esté conectada.
 */
class AssetFixtureReader(private val assets: AssetManager) : FixtureReader {
    override fun read(name: String): String? = try {
        assets.open("fixtures/$name").bufferedReader().use { it.readText() }
    } catch (_: java.io.IOException) {
        null
    }
}
