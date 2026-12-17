package com.hentaiverse.app

import android.Manifest
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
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
import com.hentaiverse.app.core.hv.i18n.EquipAffixDisplayMode
import com.hentaiverse.app.core.notification.HvNotificationManager
import com.hentaiverse.app.core.ui.components.LocalEquipAffixDisplayMode
import com.hentaiverse.app.core.ui.layout.LocalDisplayRotation
import com.hentaiverse.app.core.ui.layout.LocalIsLandscape
import com.hentaiverse.app.core.ui.localizedContext
import com.hentaiverse.app.core.ui.rotation.LocalUiRotationState
import com.hentaiverse.app.core.ui.rotation.LocalUiRotationTarget
import com.hentaiverse.app.core.ui.rotation.rememberDeviceUiRotation
import com.hentaiverse.app.core.ui.theme.AppThemeStyle
import com.hentaiverse.app.core.ui.theme.HentaiverseTheme
import com.hentaiverse.app.feature.news.presentation.LocalDawnHomeSession
import com.hentaiverse.app.navigation.HentaiverseNavHost
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

private data class RootUiPrefs(
    val language: String,
    val themeMode: String,
    val dynamicColor: Boolean,
    val fullscreenMode: Boolean,
    val landscapeRotationMode: String,
    val isekaiMode: Boolean,
    val equipAffixDisplay: String,
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    private lateinit var dawnHomeSessionId: String
    private val pendingEquipDeepLink = MutableStateFlow<Pair<Long, String>?>(null)
    private val pendingEnterEncounter = MutableStateFlow(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> /* Permission result handled gracefully in HvNotificationManager */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dawnHomeSessionId = savedInstanceState?.getString(DawnHomeSessionKey) ?: UUID.randomUUID().toString()
        parseEquipDeepLink(intent)?.let { pendingEquipDeepLink.value = it }
        consumeEncounterIntent(intent)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val rootPrefsFlow = remember(preferencesRepository) {
                preferencesRepository.prefs.map { p ->
                    RootUiPrefs(
                        language = p.language,
                        themeMode = p.themeMode,
                        dynamicColor = p.dynamicColor,
                        fullscreenMode = p.fullscreenMode,
                        landscapeRotationMode = p.landscapeRotationMode,
                        isekaiMode = p.isekaiMode,
                        equipAffixDisplay = p.equipAffixDisplay,
                    )
                }.distinctUntilChanged()
            }
            val prefs by rootPrefsFlow.collectAsStateWithLifecycle(initialValue = null)
            val currentPrefs = prefs ?: return@setContent
            val deepLink by pendingEquipDeepLink.collectAsStateWithLifecycle()
            val enterEncounter by pendingEnterEncounter.collectAsStateWithLifecycle()

            val useCameraRotation = currentPrefs.landscapeRotationMode == "camera"
            val useNativeLandscape = currentPrefs.landscapeRotationMode == "native"
            // 相机式旋转：锁定竖屏由传感器驱动；原生横屏 / 关闭：放开由 Android 系统正常横竖屏切换
            LaunchedEffect(useCameraRotation) {
                requestedOrientation = if (useCameraRotation) {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
            val (uiRotationState, uiRotationTarget) = rememberDeviceUiRotation(
                enabled = useCameraRotation,
            )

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

            val isIsekai = currentPrefs.isekaiMode
            val darkTheme = when {
                isIsekai -> true
                currentPrefs.themeMode == "light" -> false
                currentPrefs.themeMode == "dark"  -> true
                else -> isSystemInDarkTheme()
            }

            val isLandscape = when {
                useCameraRotation -> kotlin.math.abs(uiRotationTarget) == 90
                useNativeLandscape -> configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
                    configuration.screenWidthDp >= 600
                else -> false
            }
            val displayRotation = remember(configuration) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        display?.rotation
                    } else {
                        @Suppress("DEPRECATION")
                        windowManager.defaultDisplay.rotation
                    }
                }.getOrNull() ?: android.view.Surface.ROTATION_0
            }

            // 仅替换资源和配置，保留 Activity、导航栈及当前界面状态。
            CompositionLocalProvider(
                LocalConfiguration provides localized.resources.configuration,
                LocalContext provides localized,
                com.hentaiverse.app.core.data.preferences.LocalIsIsekai provides isIsekai,
                LocalDawnHomeSession provides dawnHomeSessionId,
                LocalEquipAffixDisplayMode provides EquipAffixDisplayMode.fromPref(currentPrefs.equipAffixDisplay),
                LocalUiRotationState provides uiRotationState,
                LocalUiRotationTarget provides uiRotationTarget,
                LocalIsLandscape provides isLandscape,
                LocalDisplayRotation provides displayRotation,
            ) {
                HentaiverseTheme(
                    themeStyle = if (isIsekai) AppThemeStyle.ISEKAI_STARRY else AppThemeStyle.MATERIAL,
                    darkTheme = darkTheme,
                    dynamicColor = if (isIsekai) false else currentPrefs.dynamicColor,
                ) {
                    HentaiverseNavHost(
                        pendingEquipDeepLink = deepLink,
                        onConsumeEquipDeepLink = { pendingEquipDeepLink.value = null },
                        pendingEnterEncounter = enterEncounter,
                        onConsumeEnterEncounter = { pendingEnterEncounter.value = false },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseEquipDeepLink(intent)?.let { pendingEquipDeepLink.value = it }
        consumeEncounterIntent(intent)
    }

    private fun consumeEncounterIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(HvNotificationManager.EXTRA_ENTER_ENCOUNTER, false) == true) {
            intent.removeExtra(HvNotificationManager.EXTRA_ENTER_ENCOUNTER)
            pendingEnterEncounter.value = true
        }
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
