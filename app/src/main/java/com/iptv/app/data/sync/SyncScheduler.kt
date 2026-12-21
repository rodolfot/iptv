package com.iptv.app.data.sync

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.iptv.app.data.db.SyncDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quando sincronizar (#48): ao abrir o app, alguns segundos depois de cada
 * alteração e a cada [INTERVAL_MS] enquanto o app está na tela — o outro
 * aparelho vê a mudança em até um minuto. Em segundo plano não sincroniza.
 */
@Singleton
class SyncScheduler @Inject constructor(
    private val sync: SyncManager,
    private val dao: SyncDao
) {
    @Volatile private var started = 0

    @OptIn(FlowPreview::class)
    fun start(app: Application, scope: CoroutineScope) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                if (started++ == 0) scope.launch { sync.syncNow() }
            }
            override fun onActivityStopped(activity: Activity) { started = (started - 1).coerceAtLeast(0) }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        scope.launch {
            sync.load()
            while (true) {
                delay(INTERVAL_MS)
                if (started > 0) sync.syncNow()
            }
        }
        scope.launch {
            dao.observePendingCount()
                .filter { it > 0 }
                .debounce(CHANGE_DEBOUNCE_MS)
                .collect {
                    // Progresso gravado a cada poucos segundos durante o vídeo: no máximo um envio a cada 15 s.
                    if (started > 0 && System.currentTimeMillis() - sync.lastAttemptAt > MIN_GAP_MS) sync.syncNow()
                }
        }
    }

    private companion object {
        const val INTERVAL_MS = 45_000L
        const val CHANGE_DEBOUNCE_MS = 3_000L
        const val MIN_GAP_MS = 15_000L
    }
}
