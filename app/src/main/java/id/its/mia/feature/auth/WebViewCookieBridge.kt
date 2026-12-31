package id.its.mia.feature.auth

import android.webkit.CookieManager
import id.its.mia.core.network.StoredCookie
import javax.inject.Inject
import javax.inject.Singleton

interface WebViewCookieBridge {
    fun extractCookiesForDomain(url: String): String?
    fun injectCookies(cookies: List<StoredCookie>)
    fun clearAllCookies()
}

@Singleton
class AndroidWebViewCookieBridge @Inject constructor() : WebViewCookieBridge {

    override fun extractCookiesForDomain(url: String): String? =
        CookieManager.getInstance().getCookie(url)

    override fun injectCookies(cookies: List<StoredCookie>) {
        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        cookies.forEach { cookie ->
            val domain = cookie.domain.trimStart('.')
            val url = "https://$domain"
            val header = buildString {
                append("${cookie.name}=${cookie.value}")
                append("; Path=${cookie.path}")
                append("; Domain=$domain")
                if (cookie.secure) append("; Secure")
                if (cookie.httpOnly) append("; HttpOnly")
            }
            manager.setCookie(url, header)
        }
        manager.flush()
    }

    override fun clearAllCookies() {
        val manager = CookieManager.getInstance()
        manager.removeAllCookies(null)
        manager.flush()
    }
}
