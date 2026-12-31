package id.its.mia.core.database

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.AesGcmKeyManager
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menyediakan passphrase SQLCipher acak 256-bit. Passphrase disimpan terenkripsi (AES-256-GCM,
 * kunci dibungkus Android Keystore) di `noBackupFilesDir`, sehingga tidak ikut backup/transfer.
 */
@Singleton
class DatabaseKeyProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyFile = File(context.noBackupFilesDir, "mia_db.key")
    private val associatedData = "id.its.mia.db.passphrase.v1".toByteArray(Charsets.UTF_8)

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

    @Synchronized
    fun getOrCreatePassphrase(): ByteArray {
        if (keyFile.exists()) {
            runCatching { return aead.decrypt(keyFile.readBytes(), associatedData) }
            // Kunci rusak/tidak bisa didekripsi (mis. Keystore di-reset): DB lama tidak bisa dibuka.
            keyFile.delete()
            context.deleteDatabase("mia.db")
        }
        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        keyFile.parentFile?.mkdirs()
        keyFile.writeBytes(aead.encrypt(passphrase, associatedData))
        return passphrase
    }

    private companion object {
        const val KEYSET_NAME = "mia_db_keyset"
        const val PREF_FILE_NAME = "mia_db_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://mia_db_master_key"
    }
}
