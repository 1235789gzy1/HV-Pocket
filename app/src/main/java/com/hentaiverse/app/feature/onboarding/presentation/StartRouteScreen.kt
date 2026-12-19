package com.hentaiverse.app.feature.onboarding.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.hentaiverse.app.core.data.preferences.AppPreferencesRepository
import com.hentaiverse.app.core.network.SessionCookieJar
import com.hentaiverse.app.core.network.WebViewProxyManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import javax.inject.Inject

sealed interface StartTarget {
    data object Onboarding : StartTarget
    data object Login : StartTarget
    data object Main : StartTarget
}

@HiltViewModel
class StartRouteViewModel @Inject constructor(
    private val prefsRepo: AppPreferencesRepository,
    private val cookieJar: SessionCookieJar,
    private val webViewProxyManager: WebViewProxyManager,
) : ViewModel() {

    suspend fun resolveStartTarget(): StartTarget {
        val prefs = prefsRepo.prefs.first()
        webViewProxyManager.applyProxy(prefs)
        return when {
            !prefs.onboardingCompleted -> StartTarget.Onboarding
            !cookieJar.hasValidSession() -> StartTarget.Login
            else -> StartTarget.Main
        }
    }
}

@Composable
fun StartRouteScreen(
    onNavigate: (StartTarget) -> Unit,
    viewModel: StartRouteViewModel = hiltViewModel(),
) {
    val navigated = androidx.compose.runtime.remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    LaunchedEffect(Unit) {
        val target = viewModel.resolveStartTarget()
        if (navigated.compareAndSet(false, true)) {
            onNavigate(target)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
