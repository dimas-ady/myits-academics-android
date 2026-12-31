package id.its.mia.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SemesterDto(
    val id: String = "",
    val nama: String = "",
    @SerialName("nama_en") val namaEn: String? = null,
    @SerialName("is_aktif") val isAktif: Boolean? = null,
    @SerialName("tanggal_mulai") val tanggalMulai: String? = null,
    @SerialName("tanggal_selesai") val tanggalSelesai: String? = null,
)

@Serializable
data class StudyInfoDto(
    @SerialName("mahasiswa_id") val mahasiswaId: String? = null,
    val status: String? = null,
    @SerialName("sks_tempuh") val sksTempuh: Int? = null,
    @SerialName("sks_lulus") val sksLulus: Int? = null,
    val ipk: Double? = null,
    @SerialName("nama_dosen_wali") val namaDosenWali: String? = null,
)

@Serializable
data class KeaktifanDto(
    val semester: String? = null,
    val mahasiswa: KeaktifanMahasiswaDto? = null,
    @SerialName("smt_tempuh") val smtTempuh: Int? = null,
    @SerialName("sks_tempuh") val sksTempuh: Int? = null,
    @SerialName("sks_lulus") val sksLulus: Int? = null,
    @SerialName("sks_tanpa_c") val sksTanpaC: Int? = null,
    val ipk: Double? = null,
    @SerialName("sisa_masa_studi") val sisaMasaStudi: String? = null,
    @SerialName("tahap_kuliah") val tahapKuliah: String? = null,
    @SerialName("is_beasiswa") val isBeasiswa: Boolean? = null,
    val beasiswa: String? = null,
    @SerialName("jalur_masuk") val jalurMasuk: String? = null,
    @SerialName("status_aktif") val statusAktif: String? = null,
    @SerialName("riwayat_bss") val riwayatBss: Int? = null,
)

@Serializable
data class KeaktifanMahasiswaDto(
    val id: String? = null,
    val nrp: String? = null,
    val nama: String? = null,
    val telepon: String? = null,
    val alamat: List<String> = emptyList(),
    val jurusan: String? = null,
    val fakultas: String? = null,
    @SerialName("dosen_wali") val dosenWali: String? = null,
    @SerialName("id_user_sso") val idUserSso: String? = null,
)
