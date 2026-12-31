package id.its.mia.feature.auth

import java.net.URI

/**
 * Allowlist host untuk WebView SSO. Hanya HTTPS ke host ITS (dan Microsoft Entra ID
 * saat login interaktif myITS SSO) yang diizinkan; perbandingan dilakukan pada host
 * hasil parsing (bukan prefix string).
 */
object WebViewSecurity {
    private val itsHosts = setOf("mia.its.ac.id", "my.its.ac.id")
    private val interactiveLoginHosts = itsHosts + setOf(
        "login.microsoftonline.com",
        "login.microsoft.com",
        "login.live.com",
    )

    private fun parse(url: String?): URI? =
        url?.let { runCatching { URI(it) }.getOrNull() }

    private fun matchesHosts(url: String?, allowed: Set<String>): Boolean {
        val uri = parse(url) ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.userInfo == null &&
            uri.host?.lowercase() in allowed
    }

    fun isTrustedUrl(url: String?): Boolean = matchesHosts(url, itsHosts)

    fun isInteractiveLoginUrl(url: String?): Boolean = matchesHosts(url, interactiveLoginHosts)

    fun isMiaUrl(url: String?): Boolean =
        isTrustedUrl(url) && parse(url)?.host.equals("mia.its.ac.id", ignoreCase = true)

    fun isSsoUrl(url: String?): Boolean =
        isInteractiveLoginUrl(url) && !isMiaUrl(url)
}
