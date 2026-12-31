package id.its.mia.feature.auth

import java.net.URI

/**
 * Allowlist host untuk WebView SSO. Hanya HTTPS ke host ITS yang diizinkan;
 * perbandingan dilakukan pada host hasil parsing (bukan prefix string).
 */
object WebViewSecurity {
    private val trustedHosts = setOf("mia.its.ac.id", "my.its.ac.id")

    private fun parse(url: String?): URI? =
        url?.let { runCatching { URI(it) }.getOrNull() }

    fun isTrustedUrl(url: String?): Boolean {
        val uri = parse(url) ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.userInfo == null &&
            uri.host?.lowercase() in trustedHosts
    }

    fun isMiaUrl(url: String?): Boolean =
        isTrustedUrl(url) && parse(url)?.host.equals("mia.its.ac.id", ignoreCase = true)

    fun isSsoUrl(url: String?): Boolean =
        isTrustedUrl(url) && parse(url)?.host.equals("my.its.ac.id", ignoreCase = true)
}
