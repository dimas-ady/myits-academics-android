package id.its.mia.feature.profile

import android.util.Log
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
            val authRes = async {
                runCatching { apiService.getAuthUser().data }
                    .onFailure { Log.e(TAG, "getAuthUser failed", it) }
            }
            val keaktifanRes = async {
                runCatching { apiService.getKeaktifanMahasiswa().data }
                    .onFailure { Log.e(TAG, "getKeaktifanMahasiswa failed", it) }
            }
            val biodataRes = async {
                runCatching { apiService.getBiodataKementerian().data }
                    .onFailure { Log.e(TAG, "getBiodataKementerian failed", it) }
            }

            val authResult = authRes.await()
            val keaktifanResult = keaktifanRes.await()
            val biodataResult = biodataRes.await()

            val auth = authResult.getOrNull()
            val keaktifan = keaktifanResult.getOrNull()
            val biodata = biodataResult.getOrNull()

            if (authResult.isFailure && keaktifanResult.isFailure && biodataResult.isFailure) {
                throw (keaktifanResult.exceptionOrNull()
                    ?: biodataResult.exceptionOrNull()
                    ?: authResult.exceptionOrNull()
                    ?: IllegalStateException("All profile sync requests failed"))
            }

            if (auth != null || keaktifan != null) {
                val existing = profileDao.getProfileOnce()
                val mhs = keaktifan?.mahasiswa
                profileDao.upsertProfile(
                    StudentProfileEntity(
                        id = "me",
                        nrp = mhs?.nrp ?: auth?.preferredUsername ?: existing?.nrp.orEmpty(),
                        nama = mhs?.nama ?: auth?.name ?: existing?.nama.orEmpty(),
                        activeRole = auth?.activeRole ?: existing?.activeRole ?: "mhs",
                        fotoUrl = auth?.picture ?: existing?.fotoUrl,
                        jurusan = mhs?.jurusanLabel ?: existing?.jurusan,
                        fakultas = mhs?.fakultasLabel ?: existing?.fakultas,
                        dosenWali = mhs?.dosenWaliLabel ?: existing?.dosenWali,
                        statusAktif = keaktifan?.statusAktifLabel ?: existing?.statusAktif,
                        semesterAktif = keaktifan?.semesterLabel ?: existing?.semesterAktif,
                        smtTempuh = keaktifan?.smtTempuh ?: existing?.smtTempuh,
                        sksTempuh = keaktifan?.sksTempuh?.takeIf { it > 0 } ?: existing?.sksTempuh,
                        sksLulus = keaktifan?.sksLulus?.takeIf { it > 0 } ?: existing?.sksLulus,
                        sksTanpaC = keaktifan?.sksTanpaC ?: existing?.sksTanpaC,
                        ipk = keaktifan?.ipk?.takeIf { it > 0.0 } ?: existing?.ipk,
                        sisaMasaStudi = keaktifan?.sisaMasaStudiLabel ?: existing?.sisaMasaStudi,
                        tahapKuliah = keaktifan?.tahapKuliahLabel ?: existing?.tahapKuliah,
                        jalurMasuk = keaktifan?.jalurMasukLabel ?: existing?.jalurMasuk,
                        isBeasiswa = keaktifan?.isBeasiswa ?: existing?.isBeasiswa ?: false,
                        beasiswa = keaktifan?.beasiswaLabel ?: existing?.beasiswa,
                        telepon = mhs?.telepon ?: existing?.telepon,
                        alamatJson = if (mhs != null) MiaJson.encodeToString(mhs.alamat) else (existing?.alamatJson ?: "[]"),
                        riwayatBss = keaktifan?.riwayatBssCount ?: existing?.riwayatBss,
                        mingguKe = existing?.mingguKe,
                    ),
                )
            }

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
    }.onFailure { Log.e(TAG, "syncCutiHistory failed", it) }

    companion object {
        private const val TAG = "MiaProfileRepo"
        const val FEATURE_KEY = "profile"
        const val DEFAULT_CUTI_URL = "https://mia.its.ac.id/api/cuti/riwayat"
    }
}
