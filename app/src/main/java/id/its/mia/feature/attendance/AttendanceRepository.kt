package id.its.mia.feature.attendance

import id.its.mia.core.database.dao.AttendanceDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.ClassMeetingEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.network.MiaApiService
import id.its.mia.core.network.MiaJson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.encodeToString
import javax.inject.Inject
import javax.inject.Singleton

data class ClassWithMeetings(
    val activeClass: ActiveClassEntity,
    val meetings: List<ClassMeetingEntity>,
)

@Singleton
class AttendanceRepository @Inject constructor(
    private val apiService: MiaApiService,
    private val attendanceDao: AttendanceDao,
    private val syncMetadataDao: SyncMetadataDao,
) {
    fun observeClasses(): Flow<List<ActiveClassEntity>> =
        attendanceDao.observeClasses()

    fun observeLastSynced(): Flow<Long?> =
        combine(syncMetadataDao.observe(FEATURE_KEY)) { it.firstOrNull()?.lastSyncedAt }

    fun observeClassDetail(idKelas: String): Flow<ClassWithMeetings?> = combine(
        attendanceDao.observeClass(idKelas),
        attendanceDao.observeMeetings(idKelas),
    ) { activeClass, meetings ->
        activeClass?.let { ClassWithMeetings(it, meetings) }
    }

    suspend fun syncClasses(): Result<Unit> = runCatching {
        val dashboard = apiService.getPresensiDashboard().data ?: return@runCatching
        val entities = dashboard.kuliah.map { dto ->
            val existing = attendanceDao.getClassOnce(dto.idKelas)
            ActiveClassEntity(
                idKelas = dto.idKelas,
                kodeMk = dto.kodeMk,
                namaMk = dto.namaMk,
                namaMkEn = dto.namaMkEn,
                namaKelas = dto.namaKelas,
                jmlTerisi = dto.jmlTerisi,
                bidangStudi = dto.bidangStudi,
                isPermanen = dto.isPermanen == true,
                isWajibPresensi = dto.isWajibPresensi == true,
                isPjj = dto.isPjj == true,
                bentukKelas = dto.bentukKelas,
                jadwalKuliahJson = MiaJson.encodeToString(dto.jadwalKuliah),
                dosenPengajarJson = existing?.dosenPengajarJson ?: "[]",
            )
        }
        attendanceDao.upsertClasses(entities)
        syncMetadataDao.upsert(
            SyncMetadataEntity(
                featureKey = FEATURE_KEY,
                lastSyncedAt = System.currentTimeMillis(),
                sessionStatus = "ACTIVE",
            ),
        )
    }

    suspend fun syncClassDetail(idKelas: String): Result<Unit> = runCatching {
        coroutineScope {
            val detailDef = async { apiService.getClassDetail(idKelas).data }
            val meetingsDef = async { apiService.getClassMeetings(idKelas).data.orEmpty() }

            val detail = detailDef.await()
            val meetings = meetingsDef.await()

            if (detail != null) {
                attendanceDao.upsertClass(
                    ActiveClassEntity(
                        idKelas = detail.idKelas,
                        kodeMk = detail.kodeMk,
                        namaMk = detail.namaMk,
                        namaMkEn = detail.namaMkEn,
                        namaKelas = detail.namaKelas,
                        jmlTerisi = detail.jmlTerisi,
                        bidangStudi = detail.bidangStudi,
                        isPermanen = detail.isPermanen == true,
                        isWajibPresensi = detail.isWajibPresensi == true,
                        isPjj = detail.isPjj == true,
                        bentukKelas = detail.bentukKelas,
                        jadwalKuliahJson = MiaJson.encodeToString(detail.jadwalKuliah),
                        dosenPengajarJson = MiaJson.encodeToString(detail.dosenPengajar),
                    ),
                )
            }

            attendanceDao.replaceMeetings(
                idKelas = idKelas,
                meetings = meetings.map { dto ->
                    ClassMeetingEntity(
                        idTatapMuka = dto.idTatapMuka,
                        idKelas = dto.idKelas.ifBlank { idKelas },
                        pertemuanKe = dto.pertemuanKe,
                        tanggal = dto.tanggal,
                        hari = dto.hari,
                        jamMulai = dto.jamMulai,
                        jamSelesai = dto.jamSelesai,
                        tmMulai = dto.tmMulai,
                        tmSelesai = dto.tmSelesai,
                        dosen = dto.dosen,
                        ruangan = dto.ruangan,
                        topikKuliah = dto.topikKuliah,
                        jenisHadir = dto.jenisHadir,
                        jenisHadirTm = dto.jenisHadirTm,
                        status = dto.status,
                        via = dto.via,
                        jamCatat = dto.jamCatat,
                        latitude = dto.latitude,
                        longitude = dto.longitude,
                        jenisIzin = dto.jenisIzin,
                        alasan = dto.alasan,
                        buktiDokumen = dto.buktiDokumen,
                        isIzinDisetujui = dto.isIzinDisetujui,
                    )
                },
            )
        }
    }

    companion object {
        const val FEATURE_KEY = "attendance"
    }
}
