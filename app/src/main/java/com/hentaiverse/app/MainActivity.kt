package com.hentaiverse.app

import android.Manifest
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.ui.localizedContext
import com.hentaiverse.app.core.ui.theme.AppThemeStyle
import com.hentaiverse.app.core.ui.theme.HentaiverseTheme
import com.hentaiverse.app.feature.news.presentation.LocalDawnHomeSession
import com.hentaiverse.app.navigation.HentaiverseNavHost
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    private lateinit var dawnHomeSessionId: String
    private val pendingEquipDeepLink = MutableStateFlow<Pair<Long, String>?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> /* Permission result handled gracefully in HvNotificationManager */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dawnHomeSessionId = savedInstanceState?.getString(DawnHomeSessionKey) ?: UUID.randomUUID().toString()
        parseEquipDeepLink(intent)?.let { pendingEquipDeepLink.value = it }
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val prefs by preferencesRepository.prefs.collectAsStateWithLifecycle(initialValue = null)
            val currentPrefs = prefs ?: return@setContent
            val deepLink by pendingEquipDeepLink.collectAsStateWithLifecycle()

            // 实时响应「全屏显示」设置：隐藏或显示安卓顶部状态栏与底部导航栏
            LaunchedEffect(currentPrefs.fullscreenMode) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                if (currentPrefs.fullscreenMode) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            val configuration = LocalConfiguration.current
            val localized = remember(configuration, currentPrefs.language) {
                val localizedResources = localizedContext(currentPrefs.language, configuration).resources
                // 保留 Activity 作为基上下文，供导航和 Hilt 查找。
                object : ContextWrapper(this@MainActivity) {
                    override fun getResources() = localizedResources
                }
            }

            val darkTheme = when (currentPrefs.themeMode) {
                "light" -> false
                "dark"  -> true
                else    -> isSystemInDarkTheme()
            }

            // 仅替换资源和配置，保留 Activity、导航栈及当前界面状态。
            CompositionLocalProvider(
                LocalConfiguration provides localized.resources.configuration,
                LocalContext provides localized,
                LocalDawnHomeSession provides dawnHomeSessionId,
            ) {
                HentaiverseTheme(
                    themeStyle = AppThemeStyle.MATERIAL,
                    darkTheme = darkTheme,
                    dynamicColor = currentPrefs.dynamicColor,
                ) {
                    HentaiverseNavHost(
                        pendingEquipDeepLink = deepLink,
                        onConsumeEquipDeepLink = { pendingEquipDeepLink.value = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseEquipDeepLink(intent)?.let { pendingEquipDeepLink.value = it }
    }

    private fun parseEquipDeepLink(intent: Intent?): Pair<Long, String>? {
        val uri = intent?.data ?: return null
        val match = EQUIP_LINK_REGEX.find(uri.toString()) ?: return null
        val eid = match.groupValues[1].toLongOrNull() ?: return null
        val key = match.groupValues[2]
        return eid to key
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(DawnHomeSessionKey, dawnHomeSessionId)
    }

    private companion object {
        const val DawnHomeSessionKey = "dawn_home_session_id"
        val EQUIP_LINK_REGEX = Regex("""/(?:isekai/)?equip/(\d+)/([A-Za-z0-9]+)""")
    }

    private fun requestNotificationPermissionIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
