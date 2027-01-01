package id.its.mia.core.network

import id.its.mia.core.network.dto.AuthUserDto
import id.its.mia.core.network.dto.BiodataDto
import id.its.mia.core.network.dto.ClassDetailDto
import id.its.mia.core.network.dto.ClassMeetingDto
import id.its.mia.core.network.dto.CutiHistoryItemDto
import id.its.mia.core.network.dto.KeaktifanDto
import id.its.mia.core.network.dto.PresensiDashboardDto
import id.its.mia.core.network.dto.SemesterDto
import id.its.mia.core.network.dto.StudyInfoDto
import id.its.mia.core.network.dto.TranscriptResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Url

interface MiaApiService {

    @GET("api/auth/user")
    suspend fun getAuthUser(): ApiEnvelope<AuthUserDto>

    @GET("api/periode-akademik/semester")
    suspend fun getSemesters(): ApiEnvelope<List<SemesterDto>>

    @GET("api/frs/mahasiswa/me/informasi-terbaru")
    suspend fun getLatestStudyInfo(): ApiEnvelope<StudyInfoDto>

    @GET("api/frs/mahasiswa/me/biodata-kementerian")
    suspend fun getBiodataKementerian(): ApiEnvelope<BiodataDto>

    @GET("api/penilaian/transkrip/daftar-nilai")
    suspend fun getDaftarNilai(): ApiEnvelope<TranscriptResponseDto>

    @GET("api/penilaian/transkrip/transkrip-matkul")
    suspend fun getTranscriptMatkul(): ApiEnvelope<TranscriptResponseDto>

    @GET("api/presensi/dashboard")
    suspend fun getPresensiDashboard(): ApiEnvelope<PresensiDashboardDto>

    @GET("api/presensi/{idKelas}")
    suspend fun getClassDetail(@Path("idKelas") idKelas: String): ApiEnvelope<ClassDetailDto>

    @GET("api/presensi/{idKelas}/tm")
    suspend fun getClassMeetings(@Path("idKelas") idKelas: String): ApiEnvelope<List<ClassMeetingDto>>

    @GET("api/cuti/keaktifan-mhs")
    suspend fun getKeaktifanMahasiswa(): ApiEnvelope<KeaktifanDto>

    @GET
    suspend fun getCutiHistory(
        @Url url: String = "https://mia.its.ac.id/api/cuti/riwayat",
    ): ApiEnvelope<List<CutiHistoryItemDto>>
}
