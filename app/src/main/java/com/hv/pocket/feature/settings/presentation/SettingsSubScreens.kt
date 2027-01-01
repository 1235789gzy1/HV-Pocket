package com.hv.pocket.feature.settings.presentation

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.hv.pocket.BuildConfig
import com.hv.pocket.R
import com.hv.pocket.core.data.preferences.AppPreferences
import com.hv.pocket.core.data.preferences.AppPreferencesRepository
import com.hv.pocket.core.network.HvHttpClient
import com.hv.pocket.core.network.SessionCookieJar
import com.hv.pocket.feature.bazaar.data.BazaarSubPagesParser
import com.hv.pocket.feature.bazaar.data.MoogleMailDao
import com.hv.pocket.feature.character.data.EquipStatEntry
import com.hv.pocket.feature.character.data.EquipStatGroup
import com.hv.pocket.feature.character.data.EquipmentDetail
import com.hv.pocket.feature.character.data.EquipmentDetailCache
import com.hv.pocket.feature.character.data.EquipmentQuality
import com.hv.pocket.feature.settings.data.AppUpdateChecker
import com.hv.pocket.feature.settings.data.UpdateCheckResult
import com.hv.pocket.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.File
import javax.inject.Inject

data class AccountProfileUiState(
    val isInferringFromMail: Boolean = false,
    val avatarVersion: Long = 0L,
)

@HiltViewModel
class AccountViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val cookieJar: SessionCookieJar,
    private val prefsRepo: AppPreferencesRepository,
    private val moogleMailDao: MoogleMailDao,
    private val httpClient: HvHttpClient,
    private val mailParser: BazaarSubPagesParser,
) : ViewModel() {

    val prefs: StateFlow<AppPreferences> = prefsRepo.prefs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppPreferences(),
    )

    private val _uiState = MutableStateFlow(AccountProfileUiState())
    val uiState: StateFlow<AccountProfileUiState> = _uiState.asStateFlow()

    fun getMemberId(): String? = cookieJar.getMemberId()
    fun getAccountSummary(): String? = cookieJar.getAccountSummary()
    fun hasSession(): Boolean = cookieJar.hasValidSession()

    fun syncCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookieJar.exportPersistedCookies().forEach { c ->
                val cookieStr = "${c.name}=${c.value}; domain=${c.domain}; path=${c.path}"
                cm.setCookie("https://forums.e-hentai.org/", cookieStr)
                cm.setCookie("https://e-hentai.org/", cookieStr)
            }
            cm.flush()
        }
    }

    /**
     * 免 CF 自动推测用户名：
     * 1) 优先读取本地已缓存的莫古力邮件（已发邮件的 From / 已读邮件的 To）；
     * 2) 若本地尚无详情，则静默读取 1 封已读或已发邮件（绝不触碰未读收件箱）。
     */
    fun resolveInferredUsernameIfNeeded() {
        val uid = cookieJar.getMemberId() ?: return
        if (!cookieJar.hasValidSession()) return
        if (_uiState.value.isInferringFromMail) return
        viewModelScope.launch {
            val curPrefs = prefsRepo.prefs.first()
            if (curPrefs.accountProfileUid == uid && curPrefs.accountInferredUsername.isNotBlank()) {
                return@launch
            }
            _uiState.value = _uiState.value.copy(isInferringFromMail = true)
            try {
                // 1) 本地莫古力邮件数据库（0 网络请求）
                val cached = withContext(Dispatchers.IO) { moogleMailDao.getAll() }
                val fromDb = cached.firstOrNull { it.hasDetail && it.folder == "sent" && it.detailFrom.isNotBlank() }
                    ?.detailFrom?.trim()
                    ?: cached.firstOrNull { it.hasDetail && (it.folder == "read" || it.folder == "inbox") && it.detailTo.isNotBlank() }
                        ?.detailTo?.trim()
                if (!fromDb.isNullOrBlank()) {
                    prefsRepo.saveInferredUsername(uid, fromDb)
                    return@launch
                }

                // 2) 静默查询 1 封已读或已发邮件（不碰未读邮件）
                val fetched = withContext(Dispatchers.IO) {
                    fetchUsernameFromSafeMailFolder("read")
                        ?: fetchUsernameFromSafeMailFolder("sent")
                }
                if (!fetched.isNullOrBlank()) {
                    prefsRepo.saveInferredUsername(uid, fetched)
                }
            } finally {
                _uiState.value = _uiState.value.copy(isInferringFromMail = false)
            }
        }
    }

    private suspend fun fetchUsernameFromSafeMailFolder(folder: String): String? {
        val listUrl = "https://hentaiverse.org/?s=Bazaar&ss=mm&filter=$folder"
        val listRes = httpClient.getPersistent(listUrl)
        if (!listRes.isSuccess) return null
        val listPage = mailParser.parseMoogleMailList(listRes.body, fallbackFilter = folder)
        val firstMail = listPage.messages.firstOrNull { it.detailUrl.isNotBlank() } ?: return null
        val detailRes = httpClient.getPersistent(firstMail.detailUrl)
        if (!detailRes.isSuccess) return null
        val doc = Jsoup.parse(detailRes.body)
        val targetLabel = if (folder == "sent") "From:" else "To:"
        doc.select("#mmail_left tr").forEach { tr ->
            val label = tr.selectFirst("td")?.text()?.trim().orEmpty()
            if (label.equals(targetLabel, ignoreCase = true)) {
                val value = tr.selectFirst("input[value]")?.attr("value")?.trim()
                if (!value.isNullOrBlank()) return value
            }
        }
        return null
    }

    fun saveForumProfileFromWebView(
        username: String,
        avatarDataUri: String?,
        avatarUrl: String?,
        onSaved: (String) -> Unit,
    ) {
        val uid = cookieJar.getMemberId() ?: return
        val cleanName = username.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val savedAvatarPath = withContext(Dispatchers.IO) {
                saveAvatarLocally(uid, avatarDataUri, avatarUrl)
            }
            prefsRepo.saveForumProfile(uid = uid, username = cleanName, avatarPath = savedAvatarPath)
            _uiState.value = _uiState.value.copy(avatarVersion = System.currentTimeMillis())
            onSaved(cleanName)
        }
    }

    private suspend fun saveAvatarLocally(uid: String, dataUri: String?, fallbackUrl: String?): String? {
        val outFile = File(appContext.filesDir, "forum_avatar_$uid.img")
        if (!dataUri.isNullOrBlank() && dataUri.startsWith("data:image", ignoreCase = true)) {
            val commaIdx = dataUri.indexOf(',')
            if (commaIdx > 0) {
                val bytes = runCatching {
                    Base64.decode(dataUri.substring(commaIdx + 1), Base64.DEFAULT)
                }.getOrNull()
                if (bytes != null && bytes.size > 64) {
                    runCatching { outFile.writeBytes(bytes) }.onSuccess { return outFile.absolutePath }
                }
            }
        }
        if (!fallbackUrl.isNullOrBlank() && fallbackUrl.startsWith("http", ignoreCase = true)) {
            val bytes = runCatching { httpClient.getBytes(fallbackUrl) }.getOrNull()
            if (bytes != null && bytes.size > 64) {
                runCatching { outFile.writeBytes(bytes) }.onSuccess { return outFile.absolutePath }
            }
        }
        return null
    }

    fun logout() {
        val uid = cookieJar.getMemberId()
        cookieJar.clearAll()
        viewModelScope.launch {
            prefsRepo.clearAccountProfile()
            if (!uid.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    runCatching { File(appContext.filesDir, "forum_avatar_$uid.img").delete() }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsScreen(
    navController: NavController,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val memberId = viewModel.getMemberId()
    val hasSession = viewModel.hasSession()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedToast = stringResource(R.string.account_copied)

    val uidMatches = !memberId.isNullOrBlank() && prefs.accountProfileUid == memberId
    val inferredUsername = if (uidMatches) prefs.accountInferredUsername.takeIf { it.isNotBlank() } else null
    val forumUsername = if (uidMatches) prefs.accountForumUsername.takeIf { it.isNotBlank() } else null
    val avatarFile = remember(uidMatches, prefs.accountForumAvatarPath, uiState.avatarVersion) {
        if (uidMatches && prefs.accountForumAvatarPath.isNotBlank()) {
            File(prefs.accountForumAvatarPath).takeIf { it.exists() && it.length() > 0L }
        } else null
    }

    var showForumFetchDialog by remember { mutableStateOf(false) }

    LaunchedEffect(memberId, hasSession) {
        if (hasSession && !memberId.isNullOrBlank()) {
            viewModel.resolveInferredUsernameIfNeeded()
        }
    }

    fun copyValue(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.settings_account)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
            )
        }
    ) { ip ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (avatarFile != null) {
                            AsyncImage(
                                model = "${avatarFile.absolutePath}?v=${uiState.avatarVersion}",
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(54.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (hasSession) stringResource(R.string.account_logged_in)
                                else stringResource(R.string.account_not_logged_in),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (!memberId.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "UID: $memberId",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    IconButton(
                                        onClick = { copyValue(memberId) },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasSession && !memberId.isNullOrBlank()) {
                        HorizontalDivider()

                        AccountCopyableFieldRow(
                            label = stringResource(R.string.account_inferred_username),
                            subtitle = stringResource(R.string.account_inferred_username_hint),
                            value = inferredUsername,
                            isLoading = uiState.isInferringFromMail && inferredUsername == null,
                            onCopy = { copyValue(it) },
                        )

                        AccountCopyableFieldRow(
                            label = stringResource(R.string.account_forum_username),
                            subtitle = null,
                            value = forumUsername,
                            isLoading = false,
                            onCopy = { copyValue(it) },
                        )

                        FilledTonalButton(
                            onClick = {
                                viewModel.syncCookiesToWebView()
                                showForumFetchDialog = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.account_forum_fetch_btn))
                        }
                    }

                    Text(
                        stringResource(R.string.account_cookie_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.logout()
                    navController.navigate(Screen.AuthGraph.route) {
                        popUpTo(Screen.MainGraph.route) { inclusive = true }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(R.string.account_logout_relogin))
            }
        }
    }

    if (showForumFetchDialog && !memberId.isNullOrBlank()) {
        ForumProfileFetchDialog(
            memberId = memberId,
            onExtracted = { username, avatarDataUri, avatarUrl ->
                showForumFetchDialog = false
                viewModel.saveForumProfileFromWebView(
                    username = username,
                    avatarDataUri = avatarDataUri,
                    avatarUrl = avatarUrl,
                ) { savedName ->
                    Toast.makeText(
                        context,
                        context.getString(R.string.account_forum_fetch_success, savedName),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = { showForumFetchDialog = false },
        )
    }
}

@Composable
private fun AccountCopyableFieldRow(
    label: String,
    subtitle: String?,
    value: String?,
    isLoading: Boolean,
    onCopy: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!value.isNullOrBlank()) Modifier.clickable { onCopy(value) } else Modifier,
            )
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.8.dp)
            } else {
                Text(
                    text = value ?: "-",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (!value.isNullOrBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (!value.isNullOrBlank()) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!value.isNullOrBlank()) {
                    IconButton(
                        onClick = { onCopy(value) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ForumProfileFetchDialog(
    memberId: String,
    onExtracted: (username: String, avatarDataUri: String?, avatarUrl: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val profileUrl = "https://forums.e-hentai.org/index.php?showuser=$memberId"
    var isPageLoading by remember { mutableStateOf(true) }
    val extractedOnce = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.82f),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.account_forum_fetch_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
                Text(
                    text = stringResource(R.string.account_forum_fetch_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
                if (isPageLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                }
                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            val bridge = object {
                                @JavascriptInterface
                                fun onProfileResult(username: String, avatarDataUri: String, avatarUrl: String) {
                                    val clean = username.trim()
                                    if (clean.isNotEmpty() && extractedOnce.compareAndSet(false, true)) {
                                        post {
                                            onExtracted(
                                                clean,
                                                avatarDataUri.takeIf { it.isNotBlank() },
                                                avatarUrl.takeIf { it.isNotBlank() },
                                            )
                                        }
                                    }
                                }
                            }
                            addJavascriptInterface(bridge, "HvForumBridge")
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String?) {
                                    isPageLoading = false
                                    if (url.orEmpty().contains("forums.e-hentai.org", ignoreCase = true)) {
                                        val js = """
                                            (function() {
                                              var title = document.title || '';
                                              if (/just a moment|attention required|cloudflare/i.test(title)) return;
                                              if (document.getElementById('challenge-form') || document.getElementById('turnstile-wrapper')) return;
                                              var name = '';
                                              var pn = document.getElementById('profilename');
                                              if (pn && pn.innerText) name = pn.innerText.trim();
                                              if (!name) {
                                                var ul = document.querySelector('#userlinks a[href*="showuser=$memberId"]');
                                                if (ul && ul.innerText) name = ul.innerText.trim();
                                              }
                                              if (!name) {
                                                var m = title.match(/Viewing Profile:\s*(.+?)(?:\s*[-–|]|$)/i);
                                                if (m && m[1]) name = m[1].trim();
                                              }
                                              if (!name) {
                                                var ulAny = document.querySelector('#userlinks b a');
                                                if (ulAny && ulAny.innerText) name = ulAny.innerText.trim();
                                              }
                                              if (!name) return;
                                              var avEl = document.querySelector('img[src*="/uploads/av-"]')
                                                || document.querySelector('img[alt*="Avatar" i]')
                                                || document.querySelector('.avatar img')
                                                || document.querySelector('td.row2 img[src*="uploads/"]');
                                              var avUrl = avEl ? (avEl.src || '') : '';
                                              if (avUrl) {
                                                fetch(avUrl, { credentials: 'include' })
                                                  .then(function(r) { return r.blob(); })
                                                  .then(function(b) {
                                                    var fr = new FileReader();
                                                    fr.onloadend = function() {
                                                      HvForumBridge.onProfileResult(name, fr.result || '', avUrl);
                                                    };
                                                    fr.onerror = function() {
                                                      HvForumBridge.onProfileResult(name, '', avUrl);
                                                    };
                                                    fr.readAsDataURL(b);
                                                  })
                                                  .catch(function() {
                                                    HvForumBridge.onProfileResult(name, '', avUrl);
                                                  });
                                              } else {
                                                HvForumBridge.onProfileResult(name, '', '');
                                              }
                                            })();
                                        """.trimIndent()
                                        view.evaluateJavascript(js, null)
                                    }
                                }
                            }
                            loadUrl(profileUrl)
                        }
                    },
                )
            }
        }
    }
}

data class AboutUiState(
    val isCheckingUpdate: Boolean = false,
    val updateResult: UpdateCheckResult? = null,
)

@HiltViewModel
class AboutViewModel @Inject constructor(
    private val updateChecker: AppUpdateChecker,
    private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AboutUiState())
    val uiState: StateFlow<AboutUiState> = _uiState.asStateFlow()

    val autoCheckUpdateEnabled: StateFlow<Boolean> = preferencesRepository.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())
        .let { prefsFlow ->
            MutableStateFlow(true).also { out ->
                viewModelScope.launch {
                    prefsFlow.collect { out.value = it.autoCheckUpdateEnabled }
                }
            }.asStateFlow()
        }

    val updateChannel: StateFlow<String> = preferencesRepository.prefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())
        .let { prefsFlow ->
            MutableStateFlow("stable").also { out ->
                viewModelScope.launch {
                    prefsFlow.collect { out.value = it.updateChannel }
                }
            }.asStateFlow()
        }

    fun setAutoCheckUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoCheckUpdateEnabled(enabled)
        }
    }

    fun setUpdateChannel(channel: String) {
        viewModelScope.launch {
            preferencesRepository.setUpdateChannel(channel)
            _uiState.value = AboutUiState()
        }
    }

    fun checkForUpdates() {
        if (_uiState.value.isCheckingUpdate) return
        viewModelScope.launch {
            _uiState.value = AboutUiState(isCheckingUpdate = true)
            val includeBeta = updateChannel.value.equals("beta", ignoreCase = true)
            val result = updateChecker.checkLatestRelease(
                currentVersion = BuildConfig.VERSION_NAME,
                includePrerelease = includeBeta,
            )
            _uiState.value = AboutUiState(isCheckingUpdate = false, updateResult = result)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSettingsScreen(
    navController: NavController,
    viewModel: AboutViewModel = hiltViewModel(),
) {
    var versionTapCount by remember { mutableIntStateOf(0) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val autoCheckUpdateEnabled by viewModel.autoCheckUpdateEnabled.collectAsStateWithLifecycle()
    val updateChannel by viewModel.updateChannel.collectAsStateWithLifecycle()
    val isZh = com.hv.pocket.core.hv.HvDictionary.isZh(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language ?: "zh")
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.about_link_copied)
    val officialWebsiteUrl = "https://1235789gzy1.github.io/HV-Pocket/"
    val tiebaUrl = "https://tieba.baidu.com/f?kw=hv%E7%BD%91%E9%A1%B5%E6%B8%B8%E6%88%8F"
    val telegramChannelUrl = "https://t.me/HV_Pocket"

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.settings_about)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
            )
        }
    ) { ip ->
        val cardColors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip),
        ) {
            Image(
                painter = painterResource(R.drawable.bg_about_easter_egg),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = 0.24f,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.82f)
                    .padding(bottom = 8.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 应用信息卡片
                Card(Modifier.fillMaxWidth(), colors = cardColors) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("HV Pocket", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (arm64-v8a / Android 8.0+)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = versionTapCount + 1
                                    if (next >= 5) {
                                        versionTapCount = 0
                                        navController.navigate(Screen.SettingsDebugMenu.route)
                                    } else {
                                        versionTapCount = next
                                    }
                                }
                                .padding(vertical = 4.dp),
                        )
                        if (versionTapCount in 2..4) {
                            Text(
                                text = stringResource(R.string.debug_tap_remaining, 5 - versionTapCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = stringResource(R.string.about_co_built),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(R.string.about_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (isZh) "开源协议：GNU GPL-3.0（点击查看源码与许可）▸" else "License: GNU GPL-3.0 (View License) ▸",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { openUrl("https://github.com/1235789gzy1/HV-Pocket/blob/main/LICENSE") }
                                .padding(top = 4.dp),
                        )
                    }
                }

                // HV 新手帮助页卡片
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navController.navigate(Screen.SettingsHelp.route) },
                    colors = cardColors,
                ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.about_help_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.about_help_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { navController.navigate(Screen.SettingsHelp.route) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.about_help_open))
                    }
                }
            }

            // 百度贴吧卡片
            Card(Modifier.fillMaxWidth(), colors = cardColors) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.about_tieba_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = tiebaUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { openUrl(tiebaUrl) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(tiebaUrl))
                                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_github_copy))
                        }
                        Button(
                            onClick = { openUrl(tiebaUrl) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_tieba_open))
                        }
                    }
                }
            }

            // 官方网站卡片
            Card(Modifier.fillMaxWidth(), colors = cardColors) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.about_website_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = officialWebsiteUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { openUrl(officialWebsiteUrl) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(officialWebsiteUrl))
                                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_github_copy))
                        }
                        Button(
                            onClick = { openUrl(officialWebsiteUrl) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_website_open))
                        }
                    }
                }
            }

            // Telegram 频道卡片
            Card(Modifier.fillMaxWidth(), colors = cardColors) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.about_telegram_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = telegramChannelUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { openUrl(telegramChannelUrl) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(telegramChannelUrl))
                                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_github_copy))
                        }
                        Button(
                            onClick = { openUrl(telegramChannelUrl) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_telegram_open))
                        }
                    }
                }
            }

            // GitHub 项目地址卡片
            Card(Modifier.fillMaxWidth(), colors = cardColors) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.about_github_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = AppUpdateChecker.GITHUB_REPO_URL,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { openUrl(AppUpdateChecker.GITHUB_REPO_URL) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(AppUpdateChecker.GITHUB_REPO_URL))
                                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_github_copy))
                        }
                        Button(
                            onClick = { openUrl(AppUpdateChecker.GITHUB_REPO_URL) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.about_github_open))
                        }
                    }
                }
            }

            // 检查更新卡片
            Card(Modifier.fillMaxWidth(), colors = cardColors) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.about_check_update_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.about_auto_check_update_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(R.string.about_auto_check_update_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoCheckUpdateEnabled,
                            onCheckedChange = viewModel::setAutoCheckUpdateEnabled,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = if (isZh) "更新通道" else "Update Channel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (updateChannel.equals("beta", ignoreCase = true)) {
                                    if (isZh) "接收 Beta 测试版与正式版更新" else "Receive Beta pre-releases & Stable"
                                } else {
                                    if (isZh) "仅接收稳定正式版更新" else "Receive Stable releases only"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !updateChannel.equals("beta", ignoreCase = true),
                                onClick = { viewModel.setUpdateChannel("stable") },
                                label = { Text(if (isZh) "稳定版" else "Stable") },
                            )
                            FilterChip(
                                selected = updateChannel.equals("beta", ignoreCase = true),
                                onClick = { viewModel.setUpdateChannel("beta") },
                                label = { Text("Beta") },
                            )
                        }
                    }

                    when (val result = uiState.updateResult) {
                        null -> {
                            Text(
                                text = stringResource(R.string.about_check_update_hint, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        is UpdateCheckResult.UpToDate -> {
                            Text(
                                text = stringResource(
                                    R.string.about_update_up_to_date,
                                    result.latestTag ?: "v${result.currentVersion}",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        is UpdateCheckResult.Error -> {
                            Text(
                                text = stringResource(R.string.about_update_error, result.message),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        is UpdateCheckResult.UpdateAvailable -> {
                            val rel = result.release
                            Text(
                                text = stringResource(
                                    R.string.about_update_available,
                                    rel.tagName,
                                    if (rel.isPrerelease) " (Beta)" else "",
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (rel.notes.isNotBlank()) {
                                Text(
                                    text = rel.notes.take(400),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { openUrl(rel.htmlUrl) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.about_update_view_release))
                                }
                                if (!rel.apkDownloadUrl.isNullOrBlank()) {
                                    Button(
                                        onClick = { openUrl(rel.apkDownloadUrl) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.about_update_download_apk))
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = viewModel::checkForUpdates,
                        enabled = !uiState.isCheckingUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (uiState.isCheckingUpdate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.about_checking_update))
                        } else {
                            Text(stringResource(R.string.about_check_update_button))
                        }
                    }
                }
            }

            // 免责声明卡片
            Card(Modifier.fillMaxWidth(), colors = cardColors) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.about_disclaimer_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.about_disclaimer_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(180.dp))
        }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpGuideSettingsScreen(navController: NavController) {
    val context = LocalContext.current
    val bgColor = MaterialTheme.colorScheme.background
    val isDark = bgColor.luminance() < 0.5f
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val langParam = if (language.startsWith("zh", ignoreCase = true)) "zh" else "en"
    val themeParam = if (isDark) "dark" else "light"
    val localGuideUrl = "file:///android_asset/hv_guide/index.html?theme=$themeParam&lang=$langParam"
    val onlineGuideUrl = if (langParam == "en") {
        "https://ehwiki.org/wiki/HentaiVerse"
    } else {
        "https://1235789gzy1.github.io/HV-Pocket/guide/"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.about_help_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(onlineGuideUrl)))
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    }
                },
            )
        },
    ) { ip ->
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    setBackgroundColor(bgColor.toArgb())
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase().orEmpty()
                            if (scheme == "http" || scheme == "https") {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                }
                                return true
                            }
                            return false
                        }
                    }
                    loadUrl(localGuideUrl)
                }
            },
            update = { webView ->
                if (webView.url != localGuideUrl) {
                    webView.loadUrl(localGuideUrl)
                }
            },
        )
    }
}

@HiltViewModel
class DebugMenuViewModel @Inject constructor(
    private val detailCache: EquipmentDetailCache,
) : ViewModel() {

    fun seedSampleEquipmentDetail(): Long {
        val sampleId = 999999999L
        detailCache.put(
            EquipmentDetail(
                equipId = sampleId,
                equipKey = "8d02cd0d67",
                name = "Peerless Crimson Wakizashi of Slaughter",
                quality = EquipmentQuality.PEERLESS,
                category = "One-handed Weapon",
                levelOrTier = "Level 385 · Potency Tier: 10 (1000 / 1000)",
                tradeStatus = "Soulbound",
                condition = "380 / 380 (100%)",
                highlights = listOf(
                    "Slashing Damage · Fire Strike",
                    "Counter-Attack: +14.5%",
                    "Stun Chance: +8.2%",
                ),
                combatStats = listOf(
                    EquipStatEntry("Attack Damage", "412", "49.12"),
                    EquipStatEntry("Attack Accuracy", "+18.4%", "24.60"),
                    EquipStatEntry("Attack Crit Chance", "+12.8%", "15.20"),
                    EquipStatEntry("Attack Crit Damage", "+24.5%", "22.10"),
                ),
                statGroups = listOf(
                    EquipStatGroup(
                        title = "Primary Attributes",
                        entries = listOf(
                            EquipStatEntry("Strength", "+38", "18.40"),
                            EquipStatEntry("Dexterity", "+42", "20.15"),
                            EquipStatEntry("Agility", "+31", "15.80"),
                        ),
                    ),
                    EquipStatGroup(
                        title = "Proficiency",
                        entries = listOf(
                            EquipStatEntry("One-handed", "+26.5", "19.20"),
                            EquipStatEntry("Elemental", "+14.2", "11.50"),
                        ),
                    ),
                    EquipStatGroup(
                        title = "Spell Damage",
                        entries = listOf(
                            EquipStatEntry("Fire", "+34.6%", "28.90"),
                        ),
                    ),
                ),
                ownerOrDropInfo = "Rewarded as a Clear Bonus to TestPlayer on 2026-07-07\nCurrent Owner: TestPlayer",
            ),
        )
        return sampleId
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugMenuScreen(
    navController: NavController,
    viewModel: DebugMenuViewModel = hiltViewModel(),
) {
    Scaffold(
        topBar = {
            TopAppBar(
                expandedHeight = 44.dp,
                title = { Text(stringResource(R.string.debug_menu_title)) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
            )
        }
    ) { ip ->
        val cardColors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(ip),
        ) {
            Image(
                painter = painterResource(R.drawable.bg_debug_easter_egg),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alpha = 0.26f,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.82f)
                    .padding(bottom = 8.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.debug_menu_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Card(Modifier.fillMaxWidth(), colors = cardColors) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.debug_enter_test_battle),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = stringResource(R.string.debug_enter_test_battle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { navController.navigate(Screen.DebugBattleTest.route) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.debug_enter_test_battle))
                        }
                    }
                }
                Card(Modifier.fillMaxWidth(), colors = cardColors) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.debug_enter_test_equip_detail),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = stringResource(R.string.debug_enter_test_equip_detail_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                val sampleId = viewModel.seedSampleEquipmentDetail()
                                navController.navigate(Screen.EquipmentDetail.createRoute(sampleId, "_"))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.debug_enter_test_equip_detail))
                        }
                    }
                }
                Card(Modifier.fillMaxWidth(), colors = cardColors) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.debug_enter_test_riddle),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = stringResource(R.string.debug_enter_test_riddle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { navController.navigate(Screen.DebugRiddleTest.route) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.debug_enter_test_riddle))
                        }
                    }
                }
                Card(Modifier.fillMaxWidth(), colors = cardColors) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.debug_enter_onboarding),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = stringResource(R.string.debug_enter_onboarding_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = { navController.navigate(Screen.Onboarding.route) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.debug_enter_onboarding))
                        }
                    }
                }
                Spacer(Modifier.height(200.dp))
            }
        }
    }
}
