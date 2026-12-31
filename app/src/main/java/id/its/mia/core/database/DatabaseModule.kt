package id.its.mia.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.its.mia.core.database.dao.AttendanceDao
import id.its.mia.core.database.dao.CutiDao
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SemesterDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.dao.TranscriptDao
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: DatabaseKeyProvider,
    ): MiaDatabase {
        System.loadLibrary("sqlcipher")
        discardLegacyPlaintextDatabase(context)
        return Room.databaseBuilder(context, MiaDatabase::class.java, DB_NAME)
            .openHelperFactory(SupportOpenHelperFactory(keyProvider.getOrCreatePassphrase()))
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    private const val DB_NAME = "mia.db"

    /**
     * Versi sebelumnya menyimpan DB tanpa enkripsi. Semua data bisa disinkronkan ulang dari API,
     * jadi berkas plaintext lama cukup dihapus sebelum membuka DB terenkripsi.
     */
    private fun discardLegacyPlaintextDatabase(context: Context) {
        val file = context.getDatabasePath(DB_NAME)
        if (!file.exists()) return
        val header = runCatching {
            file.inputStream().use { input -> ByteArray(15).also { input.read(it) } }
        }.getOrNull() ?: return
        if (String(header, Charsets.US_ASCII) == "SQLite format 3") {
            context.deleteDatabase(DB_NAME)
        }
    }

    @Provides
    fun provideProfileDao(db: MiaDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideSemesterDao(db: MiaDatabase): SemesterDao = db.semesterDao()

    @Provides
    fun provideTranscriptDao(db: MiaDatabase): TranscriptDao = db.transcriptDao()

    @Provides
    fun provideAttendanceDao(db: MiaDatabase): AttendanceDao = db.attendanceDao()

    @Provides
    fun provideCutiDao(db: MiaDatabase): CutiDao = db.cutiDao()

    @Provides
    fun provideSyncMetadataDao(db: MiaDatabase): SyncMetadataDao = db.syncMetadataDao()
}
