package com.hentaiverse.app.core.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * 设备重启或应用更新后自动恢复后台监测与保活服务。
 */
@AndroidEntryPoint
class HvBootReceiver : BroadcastReceiver() {

    @Inject lateinit var preferencesRepository: AppPreferencesRepository
    @Inject lateinit var newsMonitorManager: NewsMonitorManager

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                newsMonitorManager.scheduleNextBackgroundCheck(delayMinutes = 10L)
                val prefs = preferencesRepository.prefs.first()
                if (prefs.keepAliveEnabled) {
                    Timber.i("Restoring HvKeepAliveService after $action")
                    KeepAliveController.start(context.applicationContext)
                }
            } catch (t: Throwable) {
                Timber.w(t, "HvBootReceiver failed")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
