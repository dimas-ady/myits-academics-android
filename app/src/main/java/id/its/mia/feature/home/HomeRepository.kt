package id.its.mia.feature.home

import android.util.Log
import id.its.mia.core.database.dao.AttendanceDao
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SemesterDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.StudentProfileEntity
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

data class HomeCachedData(
    val profile: StudentProfileEntity?,
    val semesters: List<SemesterRefEntity>,
    val classes: List<ActiveClassEntity>,
    val lastSyncedAt: Long?,
)

@Singleton
class HomeRepository @Inject constructor(
    private val apiService: MiaApiService,
    private val profileDao: ProfileDao,
    private val semesterDao: SemesterDao,
    private val attendanceDao: AttendanceDao,
    private val syncMetadataDao: SyncMetadataDao,
) {
    fun observeHomeData(): Flow<HomeCachedData> = combine(
        profileDao.observeProfile(),
        semesterDao.observeAll(),
        attendanceDao.observeClasses(),
        syncMetadataDao.observe(FEATURE_KEY),
    ) { profile, semesters, classes, syncMeta ->
        HomeCachedData(
            profile = profile,
            semesters = semesters,
            classes = classes,
            lastSyncedAt = syncMeta?.lastSyncedAt,
        )
    }

    suspend fun syncHome(): Result<Unit> = runCatching {
        coroutineScope {
            val keaktifanDef = async {
                runCatching { apiService.getKeaktifanMahasiswa().data }
                    .onFailure { Log.e(TAG, "getKeaktifanMahasiswa failed", it) }
            }
            val infoDef = async {
                runCatching { apiService.getLatestStudyInfo().data }
                    .onFailure { Log.e(TAG, "getLatestStudyInfo failed", it) }
            }
            val dashboardDef = async {
                runCatching { apiService.getPresensiDashboard().data }
                    .onFailure { Log.e(TAG, "getPresensiDashboard failed", it) }
            }
            val semestersDef = async {
                runCatching { apiService.getSemesters().data.orEmpty() }
                    .onFailure { Log.e(TAG, "getSemesters failed", it) }
            }

            val keaktifanRes = keaktifanDef.await()
            val infoRes = infoDef.await()
            val dashboardRes = dashboardDef.await()
            val semestersRes = semestersDef.await()

            val keaktifan = keaktifanRes.getOrNull()
            val info = infoRes.getOrNull()
            val dashboard = dashboardRes.getOrNull()
            val semesters = semestersRes.getOrDefault(emptyList())

            if (keaktifanRes.isFailure && infoRes.isFailure && dashboardRes.isFailure && semestersRes.isFailure) {
                throw (keaktifanRes.exceptionOrNull()
                    ?: infoRes.exceptionOrNull()
                    ?: dashboardRes.exceptionOrNull()
                    ?: semestersRes.exceptionOrNull()
                    ?: IllegalStateException("All home sync requests failed"))
            }

            if (keaktifan != null || info != null || dashboard != null || semesters.isNotEmpty()) {
                val existing = profileDao.getProfileOnce()
                val mhs = keaktifan?.mahasiswa
                profileDao.upsertProfile(
                    StudentProfileEntity(
                        id = "me",
                        nrp = mhs?.nrp ?: existing?.nrp.orEmpty(),
                        nama = mhs?.nama ?: existing?.nama.orEmpty(),
                        activeRole = existing?.activeRole ?: "mhs",
                        fotoUrl = existing?.fotoUrl,
                        jurusan = mhs?.jurusanLabel ?: existing?.jurusan,
                        fakultas = mhs?.fakultasLabel ?: existing?.fakultas,
                        dosenWali = mhs?.dosenWaliLabel ?: info?.namaDosenWali ?: existing?.dosenWali,
                        statusAktif = keaktifan?.statusAktifLabel ?: info?.status ?: existing?.statusAktif,
                        semesterAktif = keaktifan?.semesterLabel
                            ?: semesters.firstOrNull { it.isAktif == true }?.nama
                            ?: existing?.semesterAktif,
                        smtTempuh = keaktifan?.smtTempuh ?: existing?.smtTempuh,
                        sksTempuh = info?.sksTempuh?.takeIf { it > 0 }
                            ?: keaktifan?.sksTempuh?.takeIf { it > 0 }
                            ?: existing?.sksTempuh,
                        sksLulus = info?.sksLulus?.takeIf { it > 0 }
                            ?: keaktifan?.sksLulus?.takeIf { it > 0 }
                            ?: existing?.sksLulus,
                        sksTanpaC = keaktifan?.sksTanpaC ?: existing?.sksTanpaC,
                        ipk = info?.ipk?.takeIf { it > 0.0 }
                            ?: keaktifan?.ipk?.takeIf { it > 0.0 }
                            ?: existing?.ipk,
                        sisaMasaStudi = keaktifan?.sisaMasaStudiLabel ?: existing?.sisaMasaStudi,
                        tahapKuliah = keaktifan?.tahapKuliahLabel ?: existing?.tahapKuliah,
                        jalurMasuk = keaktifan?.jalurMasukLabel ?: existing?.jalurMasuk,
                        isBeasiswa = keaktifan?.isBeasiswa ?: existing?.isBeasiswa ?: false,
                        beasiswa = keaktifan?.beasiswaLabel ?: existing?.beasiswa,
                        telepon = mhs?.telepon ?: existing?.telepon,
                        alamatJson = if (mhs != null) MiaJson.encodeToString(mhs.alamat) else (existing?.alamatJson ?: "[]"),
                        riwayatBss = keaktifan?.riwayatBssCount ?: existing?.riwayatBss,
                        mingguKe = dashboard?.mingguKe ?: existing?.mingguKe,
                    ),
                )
            }

            if (semesters.isNotEmpty()) {
                semesterDao.upsertAll(
                    semesters.map {
                        SemesterRefEntity(
                            id = it.id,
                            nama = it.nama,
                            namaEn = it.namaEn,
                            isAktif = it.isAktif == true,
                            tanggalMulai = it.tanggalMulai,
                            tanggalSelesai = it.tanggalSelesai,
                        )
                    },
                )
            }

            dashboard?.kuliah?.let { list ->
                val entities = list.map { dto ->
                    val existingClass = attendanceDao.getClassOnce(dto.idKelas)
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
                        dosenPengajarJson = existingClass?.dosenPengajarJson ?: "[]",
                    )
                }
                attendanceDao.upsertClasses(entities)
            }

            syncMetadataDao.upsert(
                SyncMetadataEntity(
                    featureKey = FEATURE_KEY,
                    lastSyncedAt = System.currentTimeMillis(),
                    sessionStatus = "ACTIVE",
                ),
            )
        }
    }

    companion object {
        private const val TAG = "MiaHomeRepo"
        const val FEATURE_KEY = "home"
    }
}
