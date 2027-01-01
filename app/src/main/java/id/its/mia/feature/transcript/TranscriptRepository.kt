package id.its.mia.feature.transcript

import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SemesterDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.dao.TranscriptDao
import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.database.entity.TahapKuliahEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity
import id.its.mia.core.network.MiaApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class TranscriptCachedData(
    val ipk: Double?,
    val sksLulus: Int?,
    val sksTempuh: Int?,
    val courses: List<TranscriptCourseEntity>,
    val tahapKuliah: List<TahapKuliahEntity>,
    val semesters: List<SemesterRefEntity>,
    val lastSyncedAt: Long?,
)

interface TranscriptSyncer {
    suspend fun syncAndDiff(): Result<List<GradeChange>>
}

@Singleton
class TranscriptRepository @Inject constructor(
    private val apiService: MiaApiService,
    private val transcriptDao: TranscriptDao,
    private val semesterDao: SemesterDao,
    private val profileDao: ProfileDao,
    private val syncMetadataDao: SyncMetadataDao,
) : TranscriptSyncer {

    fun observeTranscript(): Flow<TranscriptCachedData> = combine(
        profileDao.observeProfile(),
        transcriptDao.observeAllCourses(),
        transcriptDao.observeTahapKuliah(),
        semesterDao.observeAll(),
        syncMetadataDao.observe(FEATURE_KEY),
    ) { profile, courses, tahap, semesters, syncMeta ->
        TranscriptCachedData(
            ipk = profile?.ipk,
            sksLulus = profile?.sksLulus,
            sksTempuh = profile?.sksTempuh,
            courses = courses,
            tahapKuliah = tahap,
            semesters = semesters,
            lastSyncedAt = syncMeta?.lastSyncedAt,
        )
    }

    override suspend fun syncAndDiff(): Result<List<GradeChange>> = runCatching {
        val previous = transcriptDao.getAllCoursesOnce()
        // Gunakan daftar-nilai sebagai sumber utama agar nilai semester berjalan yang baru
        // diinput (sebelum masuk transkrip resmi) langsung terlihat dan memicu notifikasi.
        val response = runCatching { apiService.getDaftarNilai().data }
            .getOrNull()
            ?: apiService.getTranscriptMatkul().data
            ?: return@runCatching emptyList()

        val now = System.currentTimeMillis()
        val incomingRaw = response.transkrip.map { dto ->
            TranscriptCourseEntity(
                idMk = dto.idMk,
                idSmt = dto.idSmt,
                kodeMk = dto.kodeMk,
                smtMk = dto.smtMk,
                nama = dto.nama,
                namaEn = dto.namaEn,
                sks = dto.sks,
                nilaiHuruf = dto.nilaiHuruf,
                nilaiAngka = dto.nilaiAngka,
                sxn = dto.sxn,
                semester = dto.semester,
                idTahapKuliah = dto.idTahapKuliah,
                isNew = false,
                lastChangedAt = null,
            )
        }

        val changes = GradeDiffEngine.diff(previous, incomingRaw)
        val changedKeys = changes.map { "${it.idMk}|${it.idSmt}" }.toSet()
        val prevByKey = previous.associateBy { "${it.idMk}|${it.idSmt}|${it.kodeMk}" }

        val merged = incomingRaw.map { item ->
            val prev = prevByKey["${item.idMk}|${item.idSmt}|${item.kodeMk}"]
            val changed = "${item.idMk}|${item.idSmt}" in changedKeys
            if (changed) {
                item.copy(isNew = true, lastChangedAt = now)
            } else {
                item.copy(isNew = prev?.isNew == true, lastChangedAt = prev?.lastChangedAt)
            }
        }

        val tahapEntities = response.tahapKuliah.map { dto ->
            TahapKuliahEntity(
                idTahapKuliah = dto.idTahapKuliah,
                nama = dto.nama,
                totalSks = dto.totalSks,
                ip = dto.ip,
            )
        }

        transcriptDao.replaceTranscript(merged, tahapEntities)

        profileDao.getProfileOnce()?.let { existing ->
            val computedSksTempuh = merged.sumOf { it.sks }.takeIf { it > 0 }
            val computedSksLulus = merged
                .filter { TranscriptCalculator.isGradedForIps(it) && (it.nilaiAngka ?: 0.0) > 0.0 }
                .sumOf { it.sks }
                .takeIf { it > 0 }
            profileDao.upsertProfile(
                existing.copy(
                    ipk = response.ipk?.takeIf { it > 0.0 } ?: existing.ipk,
                    sksLulus = response.sksLulus?.takeIf { it > 0 }
                        ?: existing.sksLulus?.takeIf { it > 0 }
                        ?: computedSksLulus,
                    sksTempuh = response.sksTempuh?.takeIf { it > 0 }
                        ?: existing.sksTempuh?.takeIf { it > 0 }
                        ?: computedSksTempuh,
                ),
            )
        }

        syncMetadataDao.upsert(
            SyncMetadataEntity(
                featureKey = FEATURE_KEY,
                lastSyncedAt = now,
                sessionStatus = "ACTIVE",
            ),
        )

        changes
    }

    suspend fun clearNewBadges() {
        transcriptDao.clearNewBadges()
    }

    companion object {
        const val FEATURE_KEY = "transcript"
    }
}
