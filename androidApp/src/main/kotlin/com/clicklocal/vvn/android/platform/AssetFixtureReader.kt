package com.clicklocal.vvn.android.platform

import android.content.res.AssetManager
import com.clicklocal.vvn.data.FixtureReader

/**
 * Read fixtures from `assets/fixtures/`. At roughly 520 KB, they belong in APK assets. This
 * reader can go away with `FakeVvnDataSource` once API integration is complete.
 */
class AssetFixtureReader(private val assets: AssetManager) : FixtureReader {
    override fun read(name: String): String? = try {
        assets.open("fixtures/$name").bufferedReader().use { it.readText() }
    } catch (_: java.io.IOException) {
        null
    }
}
