package com.clicklocal.vvn.android

import android.app.Application
import android.provider.Settings
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.platform.AssetFixtureReader
import com.clicklocal.vvn.android.platform.SharedPrefsPreferences
import com.clicklocal.vvn.data.FakeVvnDataSource
import com.clicklocal.vvn.data.HttpVvnDataSource
import com.clicklocal.vvn.data.VvnDataSource
import com.clicklocal.vvn.data.androidVisitorId
import com.clicklocal.vvn.data.makeHttpVvnDataSource
import com.clicklocal.vvn.repository.VvnPreferences
import com.clicklocal.vvn.repository.VvnRepository
import com.clicklocal.vvn.interop.makeRepository
import kotlinx.coroutines.delay

/**
 * Contenedor de dependencias a mano.
 *
 * No hay Hilt ni Koin: el grafo son tres objetos y meter un inyector aquí
 * costaría más (plugin, kapt/KSP, tiempo de build) de lo que resuelve. Cuando
 * el grafo crezca, este es el punto único por donde entra.
 */
class VvnApplication : Application(), SingletonImageLoader.Factory {

    lateinit var repository: VvnRepository
        private set

    var api: HttpVvnDataSource? = null
        private set

    lateinit var preferences: VvnPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = SharedPrefsPreferences(this)
        repository = makeRepository(dataSource())
    }

    private fun dataSource(): VvnDataSource {
        val baseUrl = BuildConfig.VVN_API_BASE_URL
        if (!BuildConfig.USE_FIXTURES) {
            val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
            val visitor = androidVisitorId(androidId = androidId, environment = BuildConfig.VVN_ENVIRONMENT)
            return makeHttpVvnDataSource(baseUrl, BuildConfig.VVN_ENVIRONMENT, visitor).also { api = it }
        }
        check(BuildConfig.DEBUG && BuildConfig.VVN_ENVIRONMENT == "staging")

        return FakeVvnDataSource(
            reader = AssetFixtureReader(assets),
            devOverlay = BuildConfig.DEBUG,
            latency = { if (BuildConfig.DEBUG) delay(350) },
        )
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .crossfade(true)
            .build()
}
