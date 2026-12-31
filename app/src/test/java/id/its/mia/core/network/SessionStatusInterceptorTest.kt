package id.its.mia.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SessionStatusInterceptorTest {

    private lateinit var server: MockWebServer
    private lateinit var coordinator: SessionCoordinator
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        coordinator = SessionCoordinator()
        client = OkHttpClient.Builder()
            .followRedirects(false)
            .addInterceptor(MiaHeaderInterceptor())
            .addInterceptor(SessionStatusInterceptor(coordinator))
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun http401_marksSessionExpired() {
        coordinator.markActive()
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"code":401,"message":"Unauthenticated"}"""))

        val request = Request.Builder().url(server.url("/api/auth/user")).build()
        client.newCall(request).execute().close()

        assertEquals(SessionState.EXPIRED, coordinator.sessionState.value)
    }

    @Test
    fun http302RedirectToSso_marksSessionExpired() {
        coordinator.markActive()
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "https://my.its.ac.id/signin"),
        )

        val request = Request.Builder().url(server.url("/api/penilaian/transkrip/transkrip-matkul")).build()
        client.newCall(request).execute().close()

        assertEquals(SessionState.EXPIRED, coordinator.sessionState.value)
    }

    @Test
    fun http403PermissionErrorJson_doesNotMarkSessionExpired() {
        coordinator.markActive()
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("""{"code":403,"message":"Forbidden","data":{"error":"forbidden","request_id":"abc"}}"""),
        )

        val request = Request.Builder().url(server.url("/api/jadwal-perkuliahan/mahasiswa")).build()
        client.newCall(request).execute().close()

        assertEquals(SessionState.ACTIVE, coordinator.sessionState.value)
    }

    @Test
    fun headerInterceptor_setsAcceptAndRefererHeaders() {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        val request = Request.Builder().url(server.url("/api/auth/user")).build()
        client.newCall(request).execute().close()

        val recorded = server.takeRequest()
        assertEquals("application/json", recorded.getHeader("Accept"))
        assertEquals("https://mia.its.ac.id/", recorded.getHeader("Referer"))
    }
}
