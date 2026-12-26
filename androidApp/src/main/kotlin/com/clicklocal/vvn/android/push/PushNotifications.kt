package com.clicklocal.vvn.android.push

import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import com.clicklocal.vvn.android.VvnApplication
import com.clicklocal.vvn.android.passport.existingPassportCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID
import com.clicklocal.vvn.BuildConfig
import com.clicklocal.vvn.push.PushOpenBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

internal const val PUSH_CHANNEL = "vvn_updates"

class PushNotifications(private val app: VvnApplication) {
    private val prefs = app.getSharedPreferences("vvn_push", 0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private var lastToken: String? = null
    private var lastPassport: String? = null
    private var lastSync = 0L
    private val current = MutableStateFlow(Status())
    val status = current.asStateFlow()

    data class Status(val optedIn: Boolean = false, val busy: Boolean = false, val message: String? = null,
                      val measurementEnabled: Boolean = false)
    private val openStore = PushOpenStore(app)
    private val openBuffer by lazy {
        PushOpenBuffer(BuildConfig.VVN_ENVIRONMENT, if (measurementEnabled) openStore.read() else "[]", System.currentTimeMillis())
    }
    private var flushingOpens = false
    private val measurementEnabled get() = prefs.getBoolean("measure_opens", false)

    fun setMeasurement(enabled: Boolean) {
        val allowed = enabled && optedIn && systemAllows
        prefs.edit().putBoolean("measure_opens", allowed).apply()
        if (!allowed) { openBuffer.clear(); openStore.clear() }
        current.value = current.value.copy(measurementEnabled = allowed)
    }

    fun recordOpen(campaign: String, receipt: String, environment: String) {
        if (openBuffer.recordTap(measurementEnabled, canDisplay, environment, campaign, receipt,
                                 BuildConfig.VERSION_NAME, System.currentTimeMillis())) {
            try { openStore.save(openBuffer.snapshot()) } catch (_: Exception) { /* Never block opening VVN. */ }
            flushOpens()
        }
    }

    private fun flushOpens() {
        if (!measurementEnabled || !canDisplay || flushingOpens) return
        val api = app.api ?: return
        flushingOpens = true
        scope.launch {
            try {
                while (measurementEnabled && canDisplay) {
                    val event = openBuffer.next(System.currentTimeMillis()) ?: break
                    if (!api.submitPushOpen(event)) break
                    openBuffer.remove(event.receipt)
                    if (measurementEnabled && canDisplay) openStore.save(openBuffer.snapshot())
                }
                if (measurementEnabled && canDisplay) openStore.save(openBuffer.snapshot())
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* A future foreground sync retries the bounded buffer. */ }
            finally { flushingOpens = false }
        }
    }

    val available: Boolean
        get() = app.api != null && FirebaseApp.getApps(app).isNotEmpty()

    val canDisplay: Boolean
        get() = optedIn && systemAllows

    private val optedIn get() = prefs.getBoolean("opted_in", false)
    private val systemAllows
        get() = NotificationManagerCompat.from(app).areNotificationsEnabled() &&
            manager.getNotificationChannel(PUSH_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    init {
        manager.createNotificationChannel(
            NotificationChannel(PUSH_CHANNEL, "Notificaciones y ofertas de VVN", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun setEnabled(measureOpens: Boolean) {
        if (!systemAllows) {
            current.value = Status(optedIn, message = "Permite las notificaciones de Vive Valle Norte en Ajustes.",
                measurementEnabled = measurementEnabled)
            return
        }
        prefs.edit().putBoolean("opted_in", true).apply()
        setMeasurement(measureOpens)
        sync()
    }

    fun disable() {
        setConsent(false)
    }

    private fun setConsent(value: Boolean) {
        prefs.edit().putBoolean("opted_in", value).apply()
        if (!value) { manager.cancelAll(); setMeasurement(false) }
        sync()
    }

    fun sync() {
        if (!available) return
        if (!systemAllows) setMeasurement(false) else flushOpens()
        scope.launch {
            lock.withLock {
                current.value = Status(optedIn, busy = true, measurementEnabled = measurementEnabled)
                val optedInNow = optedIn
                val existingKey = prefs.getString("key", null)
                try {
                    val api = checkNotNull(app.api)
                    if (canDisplay) {
                        val key = existingKey ?: UUID.randomUUID().toString().also {
                            prefs.edit().putString("key", it).apply()
                        }
                        val token = FirebaseMessaging.getInstance().token.await()
                        val passport = existingPassportCredential(app)
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (canDisplay && (token != lastToken || passport != lastPassport || now - lastSync >= 15 * 60 * 1_000)) {
                            api.setPushSubscription(key, token, passport)
                            lastToken = token
                            lastPassport = passport
                            lastSync = now
                        }
                    } else if (existingKey != null) {
                        api.setPushSubscription(existingKey, null, null)
                        prefs.edit().remove("key").apply()
                        lastToken = null
                    }
                    current.value = Status(optedIn, message = if (optedIn && !systemAllows) {
                        "Permite las notificaciones de Vive Valle Norte en Ajustes."
                    } else null, measurementEnabled = measurementEnabled)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (!optedInNow && existingKey != null) {
                        // Invalidate the FCM token even if the API could not record the opt-out.
                        FirebaseMessaging.getInstance().deleteToken().addOnFailureListener { }
                    }
                    current.value = Status(optedIn, message = "No pudimos sincronizar tu preferencia.", measurementEnabled = measurementEnabled)
                }
            }
        }
    }
}
