package com.hentaiverse.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.notification.HvNotificationManager
import com.hentaiverse.app.core.service.KeepAliveController
import com.hentaiverse.app.feature.news.domain.NewsMonitorManager
import coil3.ImageLoader
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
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
            preferencesRepository.prefs.map { it.language }.distinctUntilChanged().collect {
                notificationManager.createChannels(it)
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
        newsMonitorManager.startMonitoring()
        SingletonImageLoader.setSafe { imageLoader }
    }
}
