package id.its.mia.feature.home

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
            val keaktifanDef = async { apiService.getKeaktifanMahasiswa().data }
            val infoDef = async { apiService.getLatestStudyInfo().data }
            val dashboardDef = async { apiService.getPresensiDashboard().data }
            val semestersDef = async { apiService.getSemesters().data.orEmpty() }

            val keaktifan = keaktifanDef.await()
            val info = infoDef.await()
            val dashboard = dashboardDef.await()
            val semesters = semestersDef.await()

            val existing = profileDao.getProfileOnce()
            val mhs = keaktifan?.mahasiswa
            profileDao.upsertProfile(
                StudentProfileEntity(
                    id = "me",
                    nrp = mhs?.nrp ?: existing?.nrp.orEmpty(),
                    nama = mhs?.nama ?: existing?.nama.orEmpty(),
                    activeRole = existing?.activeRole ?: "mhs",
                    fotoUrl = existing?.fotoUrl,
                    jurusan = mhs?.jurusan ?: existing?.jurusan,
                    fakultas = mhs?.fakultas ?: existing?.fakultas,
                    dosenWali = mhs?.dosenWali ?: info?.namaDosenWali ?: existing?.dosenWali,
                    statusAktif = keaktifan?.statusAktif ?: info?.status ?: existing?.statusAktif,
                    semesterAktif = keaktifan?.semester
                        ?: semesters.firstOrNull { it.isAktif == true }?.nama
                        ?: existing?.semesterAktif,
                    smtTempuh = keaktifan?.smtTempuh ?: existing?.smtTempuh,
                    sksTempuh = info?.sksTempuh ?: keaktifan?.sksTempuh ?: existing?.sksTempuh,
                    sksLulus = info?.sksLulus ?: keaktifan?.sksLulus ?: existing?.sksLulus,
                    sksTanpaC = keaktifan?.sksTanpaC ?: existing?.sksTanpaC,
                    ipk = info?.ipk ?: keaktifan?.ipk ?: existing?.ipk,
                    sisaMasaStudi = keaktifan?.sisaMasaStudi ?: existing?.sisaMasaStudi,
                    tahapKuliah = keaktifan?.tahapKuliah ?: existing?.tahapKuliah,
                    jalurMasuk = keaktifan?.jalurMasuk ?: existing?.jalurMasuk,
                    isBeasiswa = keaktifan?.isBeasiswa ?: existing?.isBeasiswa ?: false,
                    beasiswa = keaktifan?.beasiswa ?: existing?.beasiswa,
                    telepon = mhs?.telepon ?: existing?.telepon,
                    alamatJson = if (mhs != null) MiaJson.encodeToString(mhs.alamat) else (existing?.alamatJson ?: "[]"),
                    riwayatBss = keaktifan?.riwayatBss ?: existing?.riwayatBss,
                    mingguKe = dashboard?.mingguKe ?: existing?.mingguKe,
                ),
            )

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
        const val FEATURE_KEY = "home"
    }
}
