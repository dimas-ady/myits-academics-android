package id.its.mia.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import id.its.mia.core.database.dao.AttendanceDao
import id.its.mia.core.database.dao.CutiDao
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SemesterDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.dao.TranscriptDao
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.ClassMeetingEntity
import id.its.mia.core.database.entity.CutiHistoryEntity
import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.database.entity.TahapKuliahEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity

@Database(
    entities = [
        StudentProfileEntity::class,
        SemesterRefEntity::class,
        TranscriptCourseEntity::class,
        TahapKuliahEntity::class,
        ActiveClassEntity::class,
        ClassMeetingEntity::class,
        BiodataEntity::class,
        CutiHistoryEntity::class,
        SyncMetadataEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class MiaDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun semesterDao(): SemesterDao
    abstract fun transcriptDao(): TranscriptDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun cutiDao(): CutiDao
    abstract fun syncMetadataDao(): SyncMetadataDao
}
