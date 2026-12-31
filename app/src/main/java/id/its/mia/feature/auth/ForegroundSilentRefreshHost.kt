package id.its.mia.feature.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import id.its.mia.core.network.EncryptedCookieStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ForegroundSilentRefreshHost(
    triggerRefresh: Boolean,
    authRepository: AuthRepository,
    onRefreshFinished: (Boolean) -> Unit,
) {
    if (!triggerRefresh) return

    var completed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(triggerRefresh) {
        delay(10_000L)
        if (!completed) {
            completed = true
            authRepository.clearWebViewCookies()
            onRefreshFinished(false)
        }
    }

    AndroidView(
        modifier = Modifier.size(0.dp),
        factory = { context ->
            val stored = authRepository.getStoredCookiesForRefresh()
            authRepository.injectCookiesForRefresh(stored)
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?,
                    ): Boolean = !WebViewSecurity.isTrustedUrl(request?.url?.toString())

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (completed || url == null) return
                        if (WebViewSecurity.isMiaUrl(url)) {
                            val miaCookies = CookieManager.getInstance()
                                .getCookie(AuthRepository.MIA_ORIGIN)
                                .orEmpty()
                            if (miaCookies.contains("${EncryptedCookieStore.SESSION_COOKIE_NAME}=")) {
                                completed = true
                                val ssoCookies = CookieManager.getInstance()
                                    .getCookie(AuthRepository.SSO_ORIGIN)
                                    .orEmpty()
                                scope.launch {
                                    val result = authRepository.completeWebViewLogin(
                                        mapOf(
                                            "mia.its.ac.id" to miaCookies,
                                            "my.its.ac.id" to ssoCookies,
                                        ),
                                    )
                                    onRefreshFinished(result is AuthResult.Success)
                                }
                            }
                        } else if (WebViewSecurity.isSsoUrl(url) && url.contains("signin")) {
                            completed = true
                            authRepository.clearWebViewCookies()
                            onRefreshFinished(false)
                        }
                    }
                }
                loadUrl(AuthRepository.MIA_ORIGIN)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        },
    )
}
