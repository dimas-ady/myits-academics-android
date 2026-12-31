package id.its.mia.feature.profile

import id.its.mia.core.database.dao.CutiDao
import id.its.mia.core.database.dao.ProfileDao
import id.its.mia.core.database.dao.SyncMetadataDao
import id.its.mia.core.database.entity.BiodataEntity
import id.its.mia.core.database.entity.CutiHistoryEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.network.MiaApiService
import id.its.mia.core.network.MiaJson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import javax.inject.Inject
import javax.inject.Singleton

fun maskNik(nik: String?): String {
    val clean = nik?.trim().orEmpty()
    if (clean.isEmpty()) return "—"
    if (clean.length <= 8) return "•".repeat(clean.length)
    val prefix = clean.take(4)
    val suffix = clean.takeLast(4)
    val maskedMiddle = "•".repeat((clean.length - 8).coerceAtLeast(4))
    return "$prefix$maskedMiddle$suffix"
}

@Singleton
class ProfileRepository @Inject constructor(
    private val apiService: MiaApiService,
    private val profileDao: ProfileDao,
    private val cutiDao: CutiDao,
    private val syncMetadataDao: SyncMetadataDao,
) {
    fun observeProfile(): Flow<StudentProfileEntity?> = profileDao.observeProfile()

    fun observeBiodata(): Flow<BiodataEntity?> = profileDao.observeBiodata()

    fun observeCutiHistory(): Flow<List<CutiHistoryEntity>> = cutiDao.observeAll()

    suspend fun syncProfileAndBiodata(): Result<Unit> = runCatching {
        coroutineScope {
            val authDef = async { apiService.getAuthUser().data }
            val keaktifanDef = async { apiService.getKeaktifanMahasiswa().data }
            val biodataDef = async { apiService.getBiodataKementerian().data }

            val auth = authDef.await()
            val keaktifan = keaktifanDef.await()
            val biodata = biodataDef.await()

            val existing = profileDao.getProfileOnce()
            val mhs = keaktifan?.mahasiswa
            profileDao.upsertProfile(
                StudentProfileEntity(
                    id = "me",
                    nrp = mhs?.nrp ?: auth?.preferredUsername ?: existing?.nrp.orEmpty(),
                    nama = mhs?.nama ?: auth?.name ?: existing?.nama.orEmpty(),
                    activeRole = auth?.activeRole ?: existing?.activeRole ?: "mhs",
                    fotoUrl = auth?.picture ?: existing?.fotoUrl,
                    jurusan = mhs?.jurusan ?: existing?.jurusan,
                    fakultas = mhs?.fakultas ?: existing?.fakultas,
                    dosenWali = mhs?.dosenWali ?: existing?.dosenWali,
                    statusAktif = keaktifan?.statusAktif ?: existing?.statusAktif,
                    semesterAktif = keaktifan?.semester ?: existing?.semesterAktif,
                    smtTempuh = keaktifan?.smtTempuh ?: existing?.smtTempuh,
                    sksTempuh = keaktifan?.sksTempuh ?: existing?.sksTempuh,
                    sksLulus = keaktifan?.sksLulus ?: existing?.sksLulus,
                    sksTanpaC = keaktifan?.sksTanpaC ?: existing?.sksTanpaC,
                    ipk = keaktifan?.ipk ?: existing?.ipk,
                    sisaMasaStudi = keaktifan?.sisaMasaStudi ?: existing?.sisaMasaStudi,
                    tahapKuliah = keaktifan?.tahapKuliah ?: existing?.tahapKuliah,
                    jalurMasuk = keaktifan?.jalurMasuk ?: existing?.jalurMasuk,
                    isBeasiswa = keaktifan?.isBeasiswa ?: existing?.isBeasiswa ?: false,
                    beasiswa = keaktifan?.beasiswa ?: existing?.beasiswa,
                    telepon = mhs?.telepon ?: existing?.telepon,
                    alamatJson = if (mhs != null) MiaJson.encodeToString(mhs.alamat) else (existing?.alamatJson ?: "[]"),
                    riwayatBss = keaktifan?.riwayatBss ?: existing?.riwayatBss,
                    mingguKe = existing?.mingguKe,
                ),
            )

            if (biodata != null) {
                profileDao.upsertBiodata(
                    BiodataEntity(
                        id = "me",
                        namaSmt = biodata.namaSmt,
                        namaLengkap = biodata.namaLengkap,
                        tempatLahir = biodata.tempatLahir,
                        tanggalLahir = biodata.tanggalLahir,
                        namaIbu = biodata.namaIbu,
                        jenisKelamin = biodata.jenisKelamin,
                        nikPaspor = biodata.nikPaspor,
                        nim = biodata.nim,
                        diktiSksSmtTerakhir = biodata.diktiSksSmtTerakhir,
                        idStatusPersetujuan = biodata.idStatusPersetujuan,
                        catatanBiodata = biodata.catatanBiodata,
                        updatedAt = biodata.updatedAt,
                    ),
                )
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

    suspend fun syncCutiHistory(nextUrl: String? = null): Result<String?> = runCatching {
        val targetUrl = nextUrl?.takeIf { it.isNotBlank() } ?: DEFAULT_CUTI_URL
        val response = apiService.getCutiHistory(targetUrl)
        val items = response.data.orEmpty().mapIndexed { index, dto ->
            CutiHistoryEntity(
                id = dto.id.ifBlank { "${dto.semester.orEmpty()}_$index" },
                semester = dto.semester,
                namaSmt = dto.namaSmt,
                alasan = dto.alasan,
                status = dto.status,
                tanggalPengajuan = dto.tanggalPengajuan,
                keterangan = dto.keterangan,
            )
        }
        if (nextUrl == null) {
            cutiDao.deleteAll()
        }
        if (items.isNotEmpty()) {
            cutiDao.upsertAll(items)
        }
        response.links?.next?.takeIf { it.isNotBlank() }
    }

    companion object {
        const val FEATURE_KEY = "profile"
        const val DEFAULT_CUTI_URL = "https://mia.its.ac.id/api/cuti/riwayat"
    }
}
