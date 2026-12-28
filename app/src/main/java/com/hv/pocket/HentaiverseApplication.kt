package com.hv.pocket

import android.app.Application
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.notification.HvNotificationManager
import com.hv.pocket.core.service.KeepAliveController
import com.hv.pocket.core.ui.localizedContext
import com.hv.pocket.feature.bazaar.domain.MailMonitorManager
import com.hv.pocket.feature.bazaar.domain.PendingMailQueueManager
import com.hv.pocket.feature.news.domain.NewsMonitorManager
import com.hv.pocket.feature.settings.data.WebDavAutoBackupScheduler
import coil3.ImageLoader
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class HentaiverseApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationManager: HvNotificationManager

    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    @Inject
    lateinit var newsMonitorManager: NewsMonitorManager

    @Inject
    lateinit var mailMonitorManager: MailMonitorManager

    @Inject
    lateinit var monsterLabMonitorManager: com.hv.pocket.feature.bazaar.domain.MonsterLabMonitorManager

    @Inject
    lateinit var pendingMailQueueManager: PendingMailQueueManager

    @Inject
    lateinit var imageLoader: ImageLoader

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            preferencesRepository.prefs.map { it.language }.distinctUntilChanged().collect { lang ->
                notificationManager.createChannels(lang)
                updateDynamicShortcuts(lang)
            }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            preferencesRepository.prefs.map { it.keepAliveEnabled }.distinctUntilChanged().collect { enabled ->
                if (enabled) {
                    KeepAliveController.start(applicationContext)
                } else {
                    KeepAliveController.stop(applicationContext)
                }
            }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            preferencesRepository.prefs
                .map {
                    listOf(
                        it.webdavAutoBackupEnabled,
                        it.webdavAutoBackupIntervalValue,
                        it.webdavAutoBackupIntervalUnit,
                        it.webdavUrl.isNotBlank(),
                    )
                }
                .distinctUntilChanged()
                .collect {
                    val enabled = it[0] as Boolean
                    val value = it[1] as Int
                    val unit = it[2] as String
                    val hasUrl = it[3] as Boolean
                    if (enabled && hasUrl) {
                        WebDavAutoBackupScheduler.scheduleNext(applicationContext, value, unit)
                    } else {
                        WebDavAutoBackupScheduler.cancel(applicationContext)
                    }
                }
        }
        newsMonitorManager.startMonitoring()
        mailMonitorManager.startMonitoring()
        monsterLabMonitorManager.startMonitoring()
        com.hv.pocket.feature.battle.data.JpxPlusStoreRepository.bindProxyProvider {
            val prefs = preferencesRepository.prefs.first()
            com.hv.pocket.core.network.ProxyConfig(
                enabled = prefs.proxyEnabled,
                type = if (prefs.proxyType.equals("socks5", ignoreCase = true)) {
                    com.hv.pocket.core.network.ProxyType.SOCKS
                } else {
                    com.hv.pocket.core.network.ProxyType.HTTP
                },
                targets = com.hv.pocket.core.network.ProxyTarget.parseScope(prefs.proxyScope),
                host = prefs.proxyHost.trim(),
                port = prefs.proxyPort,
                username = prefs.proxyUser.takeIf { it.isNotBlank() },
                password = prefs.proxyPass.takeIf { it.isNotBlank() },
            )
        }
        SingletonImageLoader.setSafe { imageLoader }
    }

    /**
     * 使用动态快捷方式注册桌面长按入口（莫古力邮局 / 主世界 / 异世界），使快捷方式名称实时跟随 APP 内语言设置切换。
     */
    private fun updateDynamicShortcuts(language: String) {
        runCatching {
            val sm = getSystemService(ShortcutManager::class.java) ?: return
            val localized = localizedContext(language)
            val mailIntent = Intent(this, MainActivity::class.java).apply {
                action = HvNotificationManager.ACTION_OPEN_MAIL
                putExtra(HvNotificationManager.EXTRA_OPEN_MAIL, true)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val mailShortcut = ShortcutInfo.Builder(this, "open_moogle_mail")
                .setShortLabel(localized.getString(R.string.shortcut_mail_short))
                .setLongLabel(localized.getString(R.string.shortcut_mail_long))
                .setIcon(Icon.createWithResource(this, R.drawable.ic_hv_favicon))
                .setIntent(mailIntent)
                .build()

            val persistentIntent = Intent(this, MainActivity::class.java).apply {
                action = ACTION_SWITCH_PERSISTENT
                putExtra(EXTRA_TARGET_ISEKAI, false)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val persistentShortcut = ShortcutInfo.Builder(this, "switch_world_persistent")
                .setShortLabel(localized.getString(R.string.shortcut_persistent_short))
                .setLongLabel(localized.getString(R.string.shortcut_persistent_long))
                .setIcon(Icon.createWithResource(this, R.drawable.ic_hv_favicon))
                .setIntent(persistentIntent)
                .build()

            val isekaiIntent = Intent(this, MainActivity::class.java).apply {
                action = ACTION_SWITCH_ISEKAI
                putExtra(EXTRA_TARGET_ISEKAI, true)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val isekaiShortcut = ShortcutInfo.Builder(this, "switch_world_isekai")
                .setShortLabel(localized.getString(R.string.shortcut_isekai_short))
                .setLongLabel(localized.getString(R.string.shortcut_isekai_long))
                .setIcon(Icon.createWithResource(this, R.drawable.ic_hv_favicon))
                .setIntent(isekaiIntent)
                .build()

            sm.dynamicShortcuts = listOf(mailShortcut, persistentShortcut, isekaiShortcut)
        }.onFailure { Timber.w(it, "Failed to update dynamic shortcuts") }
    }

    companion object {
        const val ACTION_SWITCH_WORLD = "com.hv.pocket.action.SWITCH_WORLD"
        const val ACTION_SWITCH_PERSISTENT = "com.hv.pocket.action.SWITCH_PERSISTENT"
        const val ACTION_SWITCH_ISEKAI = "com.hv.pocket.action.SWITCH_ISEKAI"
        const val EXTRA_TARGET_ISEKAI = "extra_target_isekai"
    }
}
