package id.its.mia.feature.auth

import id.its.mia.core.database.LocalDataCleaner
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.network.ApiEnvelope
import id.its.mia.core.network.CookieStorage
import id.its.mia.core.network.EncryptedCookieStore
import id.its.mia.core.network.MiaApiService
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.SessionState
import id.its.mia.core.network.StoredCookie
import id.its.mia.core.network.dto.AuthUserDto
import id.its.mia.core.network.dto.BiodataDto
import id.its.mia.core.network.dto.ClassDetailDto
import id.its.mia.core.network.dto.ClassMeetingDto
import id.its.mia.core.network.dto.CutiHistoryItemDto
import id.its.mia.core.network.dto.KeaktifanDto
import id.its.mia.core.network.dto.PresensiDashboardDto
import id.its.mia.core.network.dto.SemesterDto
import id.its.mia.core.network.dto.StudyInfoDto
import id.its.mia.core.network.dto.TranscriptResponseDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeCookieStorage : CookieStorage {
    private val map = linkedMapOf<String, MutableList<StoredCookie>>()
    override fun save(host: String, cookies: List<StoredCookie>) {
        val list = map.getOrPut(host) { mutableListOf() }
        cookies.forEach { c ->
            list.removeAll { it.name == c.name && it.domain == c.domain }
            list.add(c)
        }
    }
    override fun loadForHost(host: String): List<StoredCookie> =
        map.entries.filter { host == it.key || host.endsWith(".${it.key}") }.flatMap { it.value }
    override fun getCookieValue(name: String): String? =
        map.values.flatten().firstOrNull { it.name == name }?.value
    override fun getAllCookies(): List<StoredCookie> = map.values.flatten()
    override fun clearAll() { map.clear() }
}

private class FakeWebViewCookieCleaner : WebViewCookieBridge {
    var cleared = false
    override fun extractCookiesForDomain(url: String): String? = null
    override fun injectCookies(cookies: List<StoredCookie>) = Unit
    override fun clearAllCookies() { cleared = true }
}

private class FakeWorkCanceller : WorkCanceller {
    var cancelled = false
    override fun cancelAllBackgroundSync() { cancelled = true }
}

private class FakeDatabaseWiper : DatabaseWiper {
    var wiped = false
    override suspend fun clearAll() { wiped = true }
}

private class FakeProfileDao : ProfileDao {
    private val profileFlow = MutableStateFlow<StudentProfileEntity?>(null)
    private val biodataFlow = MutableStateFlow<BiodataEntity?>(null)
    override fun observeProfile(): Flow<StudentProfileEntity?> = profileFlow
    override suspend fun getProfileOnce(): StudentProfileEntity? = profileFlow.value
    override suspend fun upsertProfile(profile: StudentProfileEntity) { profileFlow.value = profile }
    override fun observeBiodata(): Flow<BiodataEntity?> = biodataFlow
    override suspend fun upsertBiodata(biodata: BiodataEntity) { biodataFlow.value = biodata }
}

private class FakeAuthApiService(
    private val role: String,
) : MiaApiService {
    override suspend fun getAuthUser(): ApiEnvelope<AuthUserDto> = ApiEnvelope(
        code = 200,
        message = "OK",
        data = AuthUserDto(
            activeRole = role,
            name = "Budi Santoso",
            preferredUsername = "5025211001",
            picture = "https://example.com/pic.png",
        ),
    )
    override suspend fun getSemesters(): ApiEnvelope<List<SemesterDto>> = error("unused")
    override suspend fun getLatestStudyInfo(): ApiEnvelope<StudyInfoDto> = error("unused")
    override suspend fun getBiodataKementerian(): ApiEnvelope<BiodataDto> = error("unused")
    override suspend fun getDaftarNilai(): ApiEnvelope<TranscriptResponseDto> = error("unused")
    override suspend fun getTranscriptMatkul(): ApiEnvelope<TranscriptResponseDto> = error("unused")
    override suspend fun getPresensiDashboard(): ApiEnvelope<PresensiDashboardDto> = error("unused")
    override suspend fun getClassDetail(idKelas: String): ApiEnvelope<ClassDetailDto> = error("unused")
    override suspend fun getClassMeetings(idKelas: String): ApiEnvelope<List<ClassMeetingDto>> = error("unused")
    override suspend fun getKeaktifanMahasiswa(): ApiEnvelope<KeaktifanDto> = error("unused")
    override suspend fun getCutiHistory(url: String): ApiEnvelope<List<CutiHistoryItemDto>> = error("unused")
}

class AuthRepositoryTest {

    @Test
    fun completeWebViewLogin_withMhsRole_savesCookiesClearsWebViewAndMarksActive() = runTest {
        val cookieStorage = FakeCookieStorage()
        val bridge = FakeWebViewCookieCleaner()
        val coordinator = SessionCoordinator()
        val repo = AuthRepository(
            apiService = FakeAuthApiService(role = "mhs"),
            cookieStorage = cookieStorage,
            webViewBridge = bridge,
            sessionCoordinator = coordinator,
            profileDao = FakeProfileDao(),
            databaseWiper = FakeDatabaseWiper(),
            workCanceller = FakeWorkCanceller(),
        )

        val result = repo.completeWebViewLogin(
            mapOf(
                "mia.its.ac.id" to "myits_academics_session=sess-abc; CSRF-TOKEN=csrf-123",
                "my.its.ac.id" to "sso_token=xyz",
            ),
        )

        assertEquals(AuthResult.Success, result)
        assertEquals("sess-abc", cookieStorage.getCookieValue(EncryptedCookieStore.SESSION_COOKIE_NAME))
        assertEquals("csrf-123", cookieStorage.getCookieValue(EncryptedCookieStore.CSRF_COOKIE_NAME))
        assertTrue(bridge.cleared)
        assertEquals(SessionState.ACTIVE, coordinator.sessionState.value)
    }

    @Test
    fun completeWebViewLogin_withNonMhsRole_rejectsAndClearsCookies() = runTest {
        val cookieStorage = FakeCookieStorage()
        val bridge = FakeWebViewCookieCleaner()
        val coordinator = SessionCoordinator()
        val repo = AuthRepository(
            apiService = FakeAuthApiService(role = "dosen"),
            cookieStorage = cookieStorage,
            webViewBridge = bridge,
            sessionCoordinator = coordinator,
            profileDao = FakeProfileDao(),
            databaseWiper = FakeDatabaseWiper(),
            workCanceller = FakeWorkCanceller(),
        )

        val result = repo.completeWebViewLogin(
            mapOf("mia.its.ac.id" to "myits_academics_session=sess-dosen"),
        )

        assertEquals(AuthResult.NonStudentRole("dosen"), result)
        assertNull(cookieStorage.getCookieValue(EncryptedCookieStore.SESSION_COOKIE_NAME))
        assertTrue(bridge.cleared)
    }

    @Test
    fun logout_wipesCookiesWebViewRoomAndCancelsWorkManager() = runTest {
        val cookieStorage = FakeCookieStorage()
        cookieStorage.save(
            "mia.its.ac.id",
            listOf(StoredCookie(name = EncryptedCookieStore.SESSION_COOKIE_NAME, value = "sess", domain = "mia.its.ac.id")),
        )
        val bridge = FakeWebViewCookieCleaner()
        val coordinator = SessionCoordinator().apply { markActive() }
        val wiper = FakeDatabaseWiper()
        val workCanceller = FakeWorkCanceller()
        val repo = AuthRepository(
            apiService = FakeAuthApiService(role = "mhs"),
            cookieStorage = cookieStorage,
            webViewBridge = bridge,
            sessionCoordinator = coordinator,
            profileDao = FakeProfileDao(),
            databaseWiper = wiper,
            workCanceller = workCanceller,
        )

        repo.logout()

        assertNull(cookieStorage.getCookieValue(EncryptedCookieStore.SESSION_COOKIE_NAME))
        assertTrue(bridge.cleared)
        assertTrue(wiper.wiped)
        assertTrue(workCanceller.cancelled)
        assertEquals(SessionState.UNKNOWN, coordinator.sessionState.value)
    }

    @Test
    fun completeWebViewLogin_on401GuestCookie_returnsNotAuthenticatedWithoutClearingWebView() = runTest {
        val cookieStorage = FakeCookieStorage()
        val bridge = FakeWebViewCookieCleaner()
        val coordinator = SessionCoordinator()
        val api401 = object : MiaApiService by FakeAuthApiService(role = "mhs") {
            override suspend fun getAuthUser(): ApiEnvelope<AuthUserDto> {
                val response = retrofit2.Response.error<ApiEnvelope<AuthUserDto>>(
                    401,
                    """{"code":401,"message":"Unauthorized"}""".toResponseBody(null),
                )
                throw retrofit2.HttpException(response)
            }
        }
        val repo = AuthRepository(
            apiService = api401,
            cookieStorage = cookieStorage,
            webViewBridge = bridge,
            sessionCoordinator = coordinator,
            profileDao = FakeProfileDao(),
            databaseWiper = FakeDatabaseWiper(),
            workCanceller = FakeWorkCanceller(),
        )

        val result = repo.completeWebViewLogin(
            mapOf("mia.its.ac.id" to "myits_academics_session=guest-uuid"),
        )

        assertEquals(AuthResult.NotAuthenticated, result)
        assertNull(cookieStorage.getCookieValue(EncryptedCookieStore.SESSION_COOKIE_NAME))
        assertEquals(false, bridge.cleared)
    }
}
