package id.its.mia.feature.auth

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import id.its.mia.core.database.LocalDataCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.network.CookieStorage
import id.its.mia.core.network.EncryptedCookieStore
import id.its.mia.core.network.MiaApiService
import id.its.mia.core.network.SessionCoordinator
import id.its.mia.core.network.StoredCookie
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AuthResult {
    data object Success : AuthResult
    data object NotAuthenticated : AuthResult
    data class NonStudentRole(val role: String) : AuthResult
    data class Failed(val reason: String) : AuthResult
}

interface WorkCanceller {
    fun cancelAllBackgroundSync()
}

interface DatabaseWiper {
    suspend fun clearAll()
}

@Singleton
class RoomDatabaseWiper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localDataCleaner: LocalDataCleaner,
) : DatabaseWiper {
    override suspend fun clearAll() {
        localDataCleaner.clearAll()
        // Hapus jejak lokal lain: notifikasi tampil, cache gambar (tile peta presensi), cache HTTP.
        runCatching { NotificationManagerCompat.from(context).cancelAll() }
        withContext(Dispatchers.IO) {
            runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
        }
    }
}

@Singleton
class NoOpWorkCanceller @Inject constructor() : WorkCanceller {
    override fun cancelAllBackgroundSync() = Unit
}

@Singleton
class AuthRepository @Inject constructor(
    private val apiService: MiaApiService,
    private val cookieStorage: CookieStorage,
    private val webViewBridge: WebViewCookieBridge,
    private val sessionCoordinator: SessionCoordinator,
    private val profileDao: ProfileDao,
    private val databaseWiper: DatabaseWiper,
    private val workCanceller: WorkCanceller,
) {
    suspend fun completeWebViewLogin(rawCookiesByDomain: Map<String, String>): AuthResult {
        val parsed = rawCookiesByDomain
            .filterKeys { it.lowercase() in TRUSTED_COOKIE_DOMAINS }
            .flatMap { (domain, header) -> parseCookieHeader(domain, header) }
        val hasSession = parsed.any { it.name == EncryptedCookieStore.SESSION_COOKIE_NAME && it.value.isNotBlank() }
        if (!hasSession) {
            webViewBridge.clearAllCookies()
            return AuthResult.Failed("Cookie sesi myITS Academics tidak ditemukan.")
        }

        // Persist temporarily to verify /api/auth/user via OkHttp.
        parsed.groupBy { it.domain }.forEach { (domain, cookies) ->
            cookieStorage.save(domain, cookies)
        }

        val user = runCatching { apiService.getAuthUser().data }.getOrElse { err ->
            cookieStorage.clearAll()
            if (err is HttpException && err.code() == 401) {
                // mia.its.ac.id sets an unauthenticated myits_academics_session cookie on 401;
                // keep WebView cookies intact so the in-progress myITS SSO flow is not disrupted.
                return AuthResult.NotAuthenticated
            }
            webViewBridge.clearAllCookies()
            return AuthResult.Failed(err.message ?: "Gagal memverifikasi akun myITS.")
        }

        val activeRole = user?.activeRole.orEmpty()
        if (activeRole != STUDENT_ROLE) {
            cookieStorage.clearAll()
            webViewBridge.clearAllCookies()
            sessionCoordinator.reset()
            return AuthResult.NonStudentRole(activeRole.ifBlank { "unknown" })
        }

        val existing = profileDao.getProfileOnce()
        profileDao.upsertProfile(
            (existing ?: StudentProfileEntity(
                id = "me",
                nrp = user?.preferredUsername.orEmpty(),
                nama = user?.name.orEmpty(),
                activeRole = activeRole,
                fotoUrl = user?.picture,
                jurusan = null,
                fakultas = null,
                dosenWali = null,
                statusAktif = null,
                semesterAktif = null,
                smtTempuh = null,
                sksTempuh = null,
                sksLulus = null,
                sksTanpaC = null,
                ipk = null,
                sisaMasaStudi = null,
                tahapKuliah = null,
                jalurMasuk = null,
                isBeasiswa = false,
                beasiswa = null,
                telepon = null,
                alamatJson = "[]",
                riwayatBss = null,
                mingguKe = null,
            )).copy(
                nrp = user?.preferredUsername ?: existing?.nrp.orEmpty(),
                nama = user?.name ?: existing?.nama.orEmpty(),
                activeRole = activeRole,
                fotoUrl = user?.picture ?: existing?.fotoUrl,
            ),
        )

        // Immediately clear unencrypted WebView CookieManager after extraction.
        webViewBridge.clearAllCookies()
        sessionCoordinator.markActive()
        return AuthResult.Success
    }

    suspend fun hasSessionCookie(): Boolean =
        !cookieStorage.getCookieValue(EncryptedCookieStore.SESSION_COOKIE_NAME).isNullOrBlank()

    suspend fun hasCachedProfile(): Boolean =
        profileDao.getProfileOnce() != null

    fun getStoredCookiesForRefresh(): List<StoredCookie> =
        cookieStorage.getAllCookies()

    fun clearWebViewCookies() {
        webViewBridge.clearAllCookies()
    }

    fun injectCookiesForRefresh(cookies: List<StoredCookie>) {
        webViewBridge.injectCookies(cookies)
    }

    fun extractCookiesForDomain(url: String): String? =
        webViewBridge.extractCookiesForDomain(url)

    suspend fun logout() {
        cookieStorage.clearAll()
        webViewBridge.clearAllCookies()
        databaseWiper.clearAll()
        workCanceller.cancelAllBackgroundSync()
        sessionCoordinator.reset()
    }

    private fun parseCookieHeader(domain: String, header: String): List<StoredCookie> {
        if (header.isBlank()) return emptyList()
        return header.split(";")
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val name = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (name.isEmpty() || value.isEmpty()) return@mapNotNull null
                StoredCookie(
                    name = name,
                    value = value,
                    domain = domain.lowercase(),
                    path = "/",
                    expiresAt = System.currentTimeMillis() + EncryptedCookieStore.MAX_LOCAL_COOKIE_TTL_MS,
                    secure = true,
                    httpOnly = name == EncryptedCookieStore.SESSION_COOKIE_NAME,
                    hostOnly = true,
                )
            }
    }

    companion object {
        const val STUDENT_ROLE = "mhs"
        const val MIA_ORIGIN = "https://mia.its.ac.id"
        const val SSO_ORIGIN = "https://my.its.ac.id"
        private val TRUSTED_COOKIE_DOMAINS = setOf("mia.its.ac.id", "my.its.ac.id")
    }
}
