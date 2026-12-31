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
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MiaDatabase =
        Room.databaseBuilder(context, MiaDatabase::class.java, "mia.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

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
