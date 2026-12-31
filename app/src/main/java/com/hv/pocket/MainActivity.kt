package com.hv.pocket

import android.Manifest
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.hv.i18n.EquipAffixDisplayMode
import com.hv.pocket.core.notification.HvNotificationManager
import com.hv.pocket.core.ui.components.LocalEquipAffixDisplayMode
import com.hv.pocket.core.ui.layout.LocalDisplayRotation
import com.hv.pocket.core.ui.layout.LocalIsLandscape
import com.hv.pocket.core.ui.localizedContext
import com.hv.pocket.core.ui.resolveEffectiveLanguage
import com.hv.pocket.core.ui.rotation.LocalUiRotationState
import com.hv.pocket.core.ui.rotation.LocalUiRotationTarget
import com.hv.pocket.core.ui.rotation.rememberDeviceUiRotation
import com.hv.pocket.core.ui.theme.AppThemeStyle
import com.hv.pocket.core.ui.theme.HentaiverseTheme
import com.hv.pocket.feature.news.presentation.LocalDawnHomeSession
import com.hv.pocket.navigation.HentaiverseNavHost
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale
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

    @Inject
    lateinit var battleWorldSession: com.hv.pocket.feature.battle.data.BattleWorldSession

    private lateinit var dawnHomeSessionId: String
    private val pendingEquipDeepLink = MutableStateFlow<Pair<Long, String>?>(null)
    private val pendingEnterEncounter = MutableStateFlow(false)
    private val pendingOpenMailToken = MutableStateFlow(0L)
    private val pendingNavigateRoute = MutableStateFlow<Pair<String, Long>?>(null)
    private val isInPipModeFlow = MutableStateFlow(false)

    /** 供 BattleScreen 在 Android 8~11 上注册切后台自动进小窗回调（Android 12+ 由 setAutoEnterEnabled 接管）。 */
    @Volatile
    var pipAutoEnterCallback: (() -> Unit)? = null

    // 同步覆写 Activity 自身的 Resources，使 AlertDialog / Dialog / ModalBottomSheet / DropdownMenu 等独立窗口也能继承 APP 语言设置
    @Volatile
    private var activeAppLanguage: String? = null
    private var cachedLocaleLang: String? = null
    private var cachedLocaleConfig: Configuration? = null
    private var cachedLocaleResources: Resources? = null
    private var resolvingResources: Boolean = false

    override fun getResources(): Resources {
        val base = super.getResources()
        val lang = activeAppLanguage ?: return base
        if (resolvingResources) return base
        val baseConfig = base.configuration
        if (cachedLocaleLang == lang && cachedLocaleConfig == baseConfig && cachedLocaleResources != null) {
            return cachedLocaleResources!!
        }
        return try {
            resolvingResources = true
            val effective = resolveEffectiveLanguage(lang)
            val locale = if (effective == "en") Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE
            val newConfig = Configuration(baseConfig).apply { setLocale(locale) }
            val res = createConfigurationContext(newConfig).resources
            cachedLocaleLang = lang
            cachedLocaleConfig = Configuration(baseConfig)
            cachedLocaleResources = res
            res
        } finally {
            resolvingResources = false
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> /* Permission result handled gracefully in HvNotificationManager */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dawnHomeSessionId = savedInstanceState?.getString(DawnHomeSessionKey) ?: UUID.randomUUID().toString()
        parseEquipDeepLink(intent)?.let { pendingEquipDeepLink.value = it }
        consumeEncounterIntent(intent)
        consumeOpenMailIntent(intent)
        consumeNavigateRouteIntent(intent)
        consumeSwitchWorldIntent(intent)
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
            activeAppLanguage = currentPrefs.language
            val deepLink by pendingEquipDeepLink.collectAsStateWithLifecycle()
            val enterEncounter by pendingEnterEncounter.collectAsStateWithLifecycle()
            val openMailToken by pendingOpenMailToken.collectAsStateWithLifecycle()
            val navigateRouteReq by pendingNavigateRoute.collectAsStateWithLifecycle()
            val isInPipMode by isInPipModeFlow.collectAsStateWithLifecycle()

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
                com.hv.pocket.core.data.preferences.LocalIsIsekai provides isIsekai,
                LocalDawnHomeSession provides dawnHomeSessionId,
                LocalEquipAffixDisplayMode provides EquipAffixDisplayMode.fromPref(currentPrefs.equipAffixDisplay),
                LocalUiRotationState provides uiRotationState,
                LocalUiRotationTarget provides uiRotationTarget,
                LocalIsLandscape provides isLandscape,
                LocalDisplayRotation provides displayRotation,
                com.hv.pocket.feature.battle.presentation.LocalIsInPictureInPicture provides isInPipMode,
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
                        pendingOpenMailToken = openMailToken,
                        onConsumeOpenMail = { pendingOpenMailToken.value = 0L },
                        pendingNavigateRoute = navigateRouteReq,
                        onConsumeNavigateRoute = { pendingNavigateRoute.value = null },
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Android 12+ 由 PictureInPictureParams.setAutoEnterEnabled(true) 原生丝滑接管；
        // Android 8~11 在用户回到桌面或切应用时通过 onUserLeaveHint 自动进入小窗。
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !isInPictureInPictureMode) {
            pipAutoEnterCallback?.invoke()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeFlow.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseEquipDeepLink(intent)?.let { pendingEquipDeepLink.value = it }
        consumeEncounterIntent(intent)
        consumeOpenMailIntent(intent)
        consumeNavigateRouteIntent(intent)
        consumeSwitchWorldIntent(intent)
    }

    private fun consumeSwitchWorldIntent(intent: Intent?) {
        val action = intent?.action
        val isPersistentAction = action == HentaiverseApplication.ACTION_SWITCH_PERSISTENT
        val isIsekaiAction = action == HentaiverseApplication.ACTION_SWITCH_ISEKAI
        val isLegacySwitchAction = action == HentaiverseApplication.ACTION_SWITCH_WORLD
        val hasExtra = intent?.hasExtra(HentaiverseApplication.EXTRA_TARGET_ISEKAI) == true
        if (isPersistentAction || isIsekaiAction || isLegacySwitchAction || hasExtra) {
            val toIsekai = when {
                isPersistentAction -> false
                isIsekaiAction -> true
                else -> {
                    val boolVal = intent?.getBooleanExtra(HentaiverseApplication.EXTRA_TARGET_ISEKAI, false) == true
                    val strVal = intent?.getStringExtra(HentaiverseApplication.EXTRA_TARGET_ISEKAI)
                        ?.equals("true", ignoreCase = true) == true
                    boolVal || strVal
                }
            }
            intent?.removeExtra(HentaiverseApplication.EXTRA_TARGET_ISEKAI)
            if (isPersistentAction || isIsekaiAction || isLegacySwitchAction) {
                intent?.action = Intent.ACTION_MAIN
            }
            // 强制清除战斗世界锁（避免卡在异世界战斗会话中切不回主世界）
            battleWorldSession.clear()
            lifecycleScope.launch {
                preferencesRepository.setIsekaiMode(toIsekai)
            }
        }
    }

    private fun consumeEncounterIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(HvNotificationManager.EXTRA_ENTER_ENCOUNTER, false) == true) {
            intent.removeExtra(HvNotificationManager.EXTRA_ENTER_ENCOUNTER)
            pendingEnterEncounter.value = true
        }
    }

    private fun consumeNavigateRouteIntent(intent: Intent?) {
        val route = intent?.getStringExtra(HvNotificationManager.EXTRA_NAVIGATE_ROUTE)?.takeIf { it.isNotBlank() }
        if (route != null) {
            intent.removeExtra(HvNotificationManager.EXTRA_NAVIGATE_ROUTE)
            if (intent.action == HvNotificationManager.ACTION_OPEN_ROUTE) {
                intent.action = Intent.ACTION_MAIN
            }
            pendingNavigateRoute.value = route to System.nanoTime()
        }
    }

    private fun consumeOpenMailIntent(intent: Intent?) {
        val isMailAction = intent?.action == HvNotificationManager.ACTION_OPEN_MAIL
        val hasMailBoolExtra = intent?.getBooleanExtra(HvNotificationManager.EXTRA_OPEN_MAIL, false) == true
        val hasMailStrExtra = intent?.getStringExtra(HvNotificationManager.EXTRA_OPEN_MAIL)
            ?.equals("true", ignoreCase = true) == true
        if (isMailAction || hasMailBoolExtra || hasMailStrExtra) {
            intent?.removeExtra(HvNotificationManager.EXTRA_OPEN_MAIL)
            intent?.removeExtra(HvNotificationManager.EXTRA_OPEN_MAIL_ID)
            if (isMailAction) intent?.action = Intent.ACTION_MAIN
            pendingOpenMailToken.value = System.nanoTime()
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
