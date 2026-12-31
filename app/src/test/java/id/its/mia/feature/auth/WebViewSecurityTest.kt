package id.its.mia.feature.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewSecurityTest {
    @Test
    fun trustsOnlyExactHttpsItsHosts() {
        assertTrue(WebViewSecurity.isTrustedUrl("https://mia.its.ac.id/dashboard"))
        assertTrue(WebViewSecurity.isTrustedUrl("https://my.its.ac.id/signin?x=1"))
        assertTrue(WebViewSecurity.isMiaUrl("https://mia.its.ac.id/"))
        assertTrue(WebViewSecurity.isSsoUrl("https://my.its.ac.id/signin"))
    }

    @Test
    fun rejectsLookalikeAndInsecureUrls() {
        assertFalse(WebViewSecurity.isTrustedUrl("https://mia.its.ac.id.evil.com/"))
        assertFalse(WebViewSecurity.isTrustedUrl("https://evil.com/?u=https://mia.its.ac.id"))
        assertFalse(WebViewSecurity.isTrustedUrl("https://mia.its.ac.id@evil.com/"))
        assertFalse(WebViewSecurity.isTrustedUrl("http://mia.its.ac.id/"))
        assertFalse(WebViewSecurity.isTrustedUrl("javascript:alert(1)"))
        assertFalse(WebViewSecurity.isTrustedUrl(null))
        assertFalse(WebViewSecurity.isMiaUrl("https://my.its.ac.id/"))
    }
}
