package id.its.mia.core.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MiaCookieJar @Inject constructor(
    private val storage: CookieStorage,
) : CookieJar {

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val groupedByDomain = cookies.groupBy { it.domain.lowercase() }
        groupedByDomain.forEach { (domain, domainCookies) ->
            storage.save(domain, domainCookies.map(StoredCookie::fromOkHttpCookie))
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        return storage.loadForHost(url.host)
            .mapNotNull(StoredCookie::toOkHttpCookie)
            .filter { it.matches(url) }
    }
}
