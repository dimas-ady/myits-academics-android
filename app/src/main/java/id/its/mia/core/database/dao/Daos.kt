package id.its.mia.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.ClassMeetingEntity
import id.its.mia.core.database.entity.CutiHistoryEntity
import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.database.entity.TahapKuliahEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM student_profile WHERE id = 'me' LIMIT 1")
    fun observeProfile(): Flow<StudentProfileEntity?>

    @Query("SELECT * FROM student_profile WHERE id = 'me' LIMIT 1")
    suspend fun getProfileOnce(): StudentProfileEntity?

    @Upsert
    suspend fun upsertProfile(profile: StudentProfileEntity)

    @Query("SELECT * FROM biodata WHERE id = 'me' LIMIT 1")
    fun observeBiodata(): Flow<BiodataEntity?>

    @Upsert
    suspend fun upsertBiodata(biodata: BiodataEntity)
}

@Dao
interface SemesterDao {
    @Query("SELECT * FROM semester_ref ORDER BY id DESC")
    fun observeAll(): Flow<List<SemesterRefEntity>>

    @Query("SELECT * FROM semester_ref ORDER BY id DESC")
    suspend fun getAllOnce(): List<SemesterRefEntity>

    @Upsert
    suspend fun upsertAll(semesters: List<SemesterRefEntity>)
}

@Dao
interface TranscriptDao {
    @Query("SELECT * FROM transcript_courses ORDER BY idSmt DESC, kodeMk ASC")
    fun observeAllCourses(): Flow<List<TranscriptCourseEntity>>

    @Query("SELECT * FROM transcript_courses")
    suspend fun getAllCoursesOnce(): List<TranscriptCourseEntity>

    @Upsert
    suspend fun upsertCourses(courses: List<TranscriptCourseEntity>)

    @Query("DELETE FROM transcript_courses")
    suspend fun deleteAllCourses()

    @Query("UPDATE transcript_courses SET isNew = 0")
    suspend fun clearNewBadges()

    @Query("SELECT * FROM tahap_kuliah ORDER BY idTahapKuliah ASC")
    fun observeTahapKuliah(): Flow<List<TahapKuliahEntity>>

    @Upsert
    suspend fun upsertTahapKuliah(items: List<TahapKuliahEntity>)

    @Query("DELETE FROM tahap_kuliah")
    suspend fun deleteAllTahapKuliah()

    @Transaction
    suspend fun replaceTranscript(
        courses: List<TranscriptCourseEntity>,
        tahap: List<TahapKuliahEntity>,
    ) {
        deleteAllCourses()
        upsertCourses(courses)
        deleteAllTahapKuliah()
        upsertTahapKuliah(tahap)
    }
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM active_classes ORDER BY kodeMk ASC")
    fun observeClasses(): Flow<List<ActiveClassEntity>>

    @Query("SELECT * FROM active_classes WHERE idKelas = :idKelas LIMIT 1")
    fun observeClass(idKelas: String): Flow<ActiveClassEntity?>

    @Query("SELECT * FROM active_classes WHERE idKelas = :idKelas LIMIT 1")
    suspend fun getClassOnce(idKelas: String): ActiveClassEntity?

    @Upsert
    suspend fun upsertClasses(classes: List<ActiveClassEntity>)

    @Upsert
    suspend fun upsertClass(activeClass: ActiveClassEntity)

    @Query("DELETE FROM active_classes")
    suspend fun deleteAllClasses()

    @Query("SELECT * FROM class_meetings WHERE idKelas = :idKelas ORDER BY pertemuanKe ASC")
    fun observeMeetings(idKelas: String): Flow<List<ClassMeetingEntity>>

    @Upsert
    suspend fun upsertMeetings(meetings: List<ClassMeetingEntity>)

    @Query("DELETE FROM class_meetings WHERE idKelas = :idKelas")
    suspend fun deleteMeetingsForClass(idKelas: String)

    @Transaction
    suspend fun replaceMeetings(idKelas: String, meetings: List<ClassMeetingEntity>) {
        deleteMeetingsForClass(idKelas)
        upsertMeetings(meetings)
    }
}

@Dao
interface CutiDao {
    @Query("SELECT * FROM cuti_history ORDER BY id DESC")
    fun observeAll(): Flow<List<CutiHistoryEntity>>

    @Upsert
    suspend fun upsertAll(items: List<CutiHistoryEntity>)

    @Query("DELETE FROM cuti_history")
    suspend fun deleteAll()
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata WHERE featureKey = :featureKey LIMIT 1")
    fun observe(featureKey: String): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM sync_metadata WHERE featureKey = :featureKey LIMIT 1")
    suspend fun get(featureKey: String): SyncMetadataEntity?

    @Upsert
    suspend fun upsert(metadata: SyncMetadataEntity)
}
