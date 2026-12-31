package id.its.mia.core.network

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InMemoryCookieStorage : CookieStorage {
    private val map = linkedMapOf<String, MutableList<StoredCookie>>()

    override fun save(host: String, cookies: List<StoredCookie>) {
        val list = map.getOrPut(host) { mutableListOf() }
        cookies.forEach { incoming ->
            list.removeAll { it.name == incoming.name && it.path == incoming.path && it.domain == incoming.domain }
            list.add(incoming)
        }
    }

    override fun loadForHost(host: String): List<StoredCookie> =
        map.entries
            .filter { (key, _) -> host == key || host.endsWith(".$key") }
            .flatMap { it.value }

    override fun getCookieValue(name: String): String? =
        map.values.flatten().firstOrNull { it.name == name }?.value

    override fun getAllCookies(): List<StoredCookie> = map.values.flatten()

    override fun clearAll() {
        map.clear()
    }
}

class MiaCookieJarTest {

    @Test
    fun savesSessionAndPassiveCsrfToken_andClearAllWipesBoth() {
        val storage = InMemoryCookieStorage()
        val cookieJar = MiaCookieJar(storage)
        val url = "https://mia.its.ac.id/api/auth/user".toHttpUrl()

        val sessionCookie = Cookie.Builder()
            .name("myits_academics_session")
            .value("sess-123")
            .domain("mia.its.ac.id")
            .path("/")
            .httpOnly()
            .secure()
            .build()
        val csrfCookie = Cookie.Builder()
            .name("CSRF-TOKEN")
            .value("csrf-xyz")
            .domain("mia.its.ac.id")
            .path("/")
            .secure()
            .build()

        cookieJar.saveFromResponse(url, listOf(sessionCookie, csrfCookie))

        assertEquals("sess-123", storage.getCookieValue("myits_academics_session"))
        assertEquals("csrf-xyz", storage.getCookieValue("CSRF-TOKEN"))
        assertEquals(2, cookieJar.loadForRequest(url).size)

        storage.clearAll()

        assertNull(storage.getCookieValue("myits_academics_session"))
        assertNull(storage.getCookieValue("CSRF-TOKEN"))
        assertEquals(0, cookieJar.loadForRequest(url).size)
    }

    @Test
    fun subdomainCookie_isReturnedForMatchingItsHost() {
        val storage = InMemoryCookieStorage()
        val cookieJar = MiaCookieJar(storage)
        val ssoUrl = "https://my.its.ac.id/signin".toHttpUrl()
        val miaUrl = "https://mia.its.ac.id/api/auth/user".toHttpUrl()

        val sharedCookie = Cookie.Builder()
            .name("sso_shared")
            .value("abc")
            .domain("its.ac.id")
            .path("/")
            .secure()
            .build()

        cookieJar.saveFromResponse(ssoUrl, listOf(sharedCookie))

        assertEquals(1, cookieJar.loadForRequest(miaUrl).size)
        assertEquals("abc", cookieJar.loadForRequest(miaUrl).first().value)
    }
}
