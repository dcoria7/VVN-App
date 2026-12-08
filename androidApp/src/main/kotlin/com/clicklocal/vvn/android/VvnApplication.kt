package com.clicklocal.vvn.android

import android.app.Application
import android.provider.Settings
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.android.platform.AssetFixtureReader
import com.clicklocal.vvn.android.push.PushNotifications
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
 * Dependency container. The graph currently has three objects, so Hilt or Koin would add
 * build tooling and cost for little benefit. Keep this as the entry point as the graph
 * grows.
 */
class VvnApplication : Application(), SingletonImageLoader.Factory {

    lateinit var repository: VvnRepository
        private set

    var api: HttpVvnDataSource? = null
        private set

    lateinit var preferences: VvnPreferences
        private set

    lateinit var push: PushNotifications
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = SharedPrefsPreferences(this)
        repository = makeRepository(dataSource())
        push = PushNotifications(this)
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
