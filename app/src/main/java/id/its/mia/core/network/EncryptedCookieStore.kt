package id.its.mia.core.network

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AesGcmKeyManager
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class StoredCookie(
    val name: String,
    val value: String,
    val domain: String,
    val path: String = "/",
    val expiresAt: Long = Long.MAX_VALUE,
    val secure: Boolean = true,
    val httpOnly: Boolean = false,
    val hostOnly: Boolean = false,
) {
    fun toOkHttpCookie(): Cookie? = runCatching {
        Cookie.Builder()
            .name(name)
            .value(value)
            .apply {
                if (hostOnly) hostOnlyDomain(domain) else domain(domain)
                path(path)
                expiresAt(expiresAt)
                if (secure) secure()
                if (httpOnly) httpOnly()
            }
            .build()
    }.getOrNull()

    companion object {
        fun fromOkHttpCookie(cookie: Cookie): StoredCookie = StoredCookie(
            name = cookie.name,
            value = cookie.value,
            domain = cookie.domain,
            path = cookie.path,
            expiresAt = minOf(cookie.expiresAt, System.currentTimeMillis() + EncryptedCookieStore.MAX_LOCAL_COOKIE_TTL_MS),
            secure = cookie.secure,
            httpOnly = cookie.httpOnly,
            hostOnly = cookie.hostOnly,
        )
    }
}

interface CookieStorage {
    fun save(host: String, cookies: List<StoredCookie>)
    fun loadForHost(host: String): List<StoredCookie>
    fun getCookieValue(name: String): String?
    fun getAllCookies(): List<StoredCookie>
    fun clearAll()
}

@Singleton
class EncryptedCookieStore @Inject constructor(
    context: Context,
) : CookieStorage {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val storeFile = File(context.noBackupFilesDir, "mia_cookies.bin")
    private val associatedData = "id.its.mia.cookies.v1".toByteArray(Charsets.UTF_8)
    private val lock = Any()

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, PREF_FILE_NAME)
            .withKeyTemplate(AesGcmKeyManager.aes256GcmTemplate())
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun save(host: String, cookies: List<StoredCookie>) {
        synchronized(lock) {
            val current = readMapLocked().toMutableMap()
            val normalizedHost = host.lowercase()
            val targetList = current.getOrPut(normalizedHost) { mutableListOf() }.toMutableList()
            cookies.forEach { incoming ->
                targetList.removeAll {
                    it.name == incoming.name && it.path == incoming.path && it.domain == incoming.domain
                }
                if (incoming.expiresAt > System.currentTimeMillis() && incoming.value.isNotEmpty()) {
                    targetList.add(incoming)
                }
            }
            current[normalizedHost] = targetList
            writeMapLocked(current)
        }
    }

    override fun loadForHost(host: String): List<StoredCookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val normalizedHost = host.lowercase()
            return readMapLocked()
                .values
                .flatten()
                .filter { cookie ->
                    cookie.expiresAt > now && hostMatches(normalizedHost, cookie.domain.lowercase())
                }
        }
    }

    override fun getCookieValue(name: String): String? {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            return readMapLocked()
                .values
                .flatten()
                .firstOrNull { it.name == name && it.expiresAt > now }
                ?.value
        }
    }

    override fun getAllCookies(): List<StoredCookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            return readMapLocked()
                .values
                .flatten()
                .filter { it.expiresAt > now }
        }
    }

    override fun clearAll() {
        synchronized(lock) {
            if (storeFile.exists()) {
                storeFile.delete()
            }
        }
    }

    private fun readMapLocked(): Map<String, List<StoredCookie>> {
        if (!storeFile.exists()) return emptyMap()
        return runCatching {
            val ciphertext = storeFile.readBytes()
            val plaintext = aead.decrypt(ciphertext, associatedData)
            json.decodeFromString<Map<String, List<StoredCookie>>>(plaintext.toString(Charsets.UTF_8))
        }.getOrDefault(emptyMap())
    }

    private fun writeMapLocked(map: Map<String, List<StoredCookie>>) {
        val plaintext = json.encodeToString(map).toByteArray(Charsets.UTF_8)
        val ciphertext = aead.encrypt(plaintext, associatedData)
        storeFile.parentFile?.mkdirs()
        storeFile.writeBytes(ciphertext)
    }

    private fun hostMatches(host: String, domain: String): Boolean =
        host == domain || host.endsWith(".$domain")

    companion object {
        /** Batas masa hidup cookie di sisi klien (30 hari), terlepas dari atribut server. */
        const val MAX_LOCAL_COOKIE_TTL_MS = 30L * 24 * 60 * 60 * 1000
        const val SESSION_COOKIE_NAME = "myits_academics_session"
        const val CSRF_COOKIE_NAME = "CSRF-TOKEN"
        private const val KEYSET_NAME = "mia_cookie_keyset"
        private const val PREF_FILE_NAME = "mia_cookie_keyset_prefs"
        private const val MASTER_KEY_URI = "android-keystore://mia_cookie_master_key"
    }
}
