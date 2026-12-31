package id.its.mia.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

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
data class KeaktifanSemesterDto(
    @SerialName("id_smt") val idSmt: String? = null,
    val smt: Int? = null,
    val nama: String? = null,
    @SerialName("nama_en") val namaEn: String? = null,
)

@Serializable
data class KeaktifanDto(
    val semester: KeaktifanSemesterDto? = null,
    val mahasiswa: KeaktifanMahasiswaDto? = null,
    @SerialName("smt_tempuh") val smtTempuh: Int? = null,
    @SerialName("sks_tempuh") val sksTempuh: Int? = null,
    @SerialName("sks_lulus") val sksLulus: Int? = null,
    @SerialName("sks_tanpa_c") val sksTanpaC: Int? = null,
    val ipk: Double? = null,
    @SerialName("sisa_masa_studi") val sisaMasaStudi: JsonElement? = null,
    @SerialName("tahap_kuliah") val tahapKuliah: JsonElement? = null,
    @SerialName("is_beasiswa") val isBeasiswa: Boolean? = null,
    val beasiswa: JsonElement? = null,
    @SerialName("jalur_masuk") val jalurMasuk: JsonElement? = null,
    @SerialName("status_aktif") val statusAktif: JsonElement? = null,
    @SerialName("riwayat_bss") val riwayatBss: JsonElement? = null,
) {
    val semesterLabel: String?
        get() = semester?.nama?.takeIf(String::isNotBlank)
            ?: semester?.idSmt?.takeIf(String::isNotBlank)
    val sisaMasaStudiLabel: String? get() = extractDisplayString(sisaMasaStudi)
    val tahapKuliahLabel: String? get() = extractDisplayString(tahapKuliah)
    val beasiswaLabel: String? get() = extractDisplayString(beasiswa)
    val jalurMasukLabel: String? get() = extractDisplayString(jalurMasuk)
    val statusAktifLabel: String? get() = extractDisplayString(statusAktif)
    val riwayatBssCount: Int?
        get() = (riwayatBss as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
}

@Serializable
data class KeaktifanMahasiswaDto(
    val id: String? = null,
    val nrp: String? = null,
    val nama: String? = null,
    val telepon: String? = null,
    val alamat: List<JsonElement> = emptyList(),
    val jurusan: JsonElement? = null,
    val fakultas: JsonElement? = null,
    @SerialName("dosen_wali") val dosenWali: JsonElement? = null,
    @SerialName("id_user_sso") val idUserSso: String? = null,
) {
    val jurusanLabel: String? get() = extractDisplayString(jurusan)
    val fakultasLabel: String? get() = extractDisplayString(fakultas)
    val dosenWaliLabel: String? get() = extractDisplayString(dosenWali)
}

internal fun extractDisplayString(element: JsonElement?): String? = when (element) {
    is JsonPrimitive -> element.contentOrNull?.takeIf(String::isNotBlank)
    is JsonObject -> listOf(
        "nama",
        "nama_unit",
        "nama_ind",
        "nama_lengkap",
        "singkatan",
        "label",
        "deskripsi",
        "status",
        "keterangan",
        "id_unit_org",
        "id",
    ).firstNotNullOfOrNull { key ->
        (element[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
    }
    else -> null
}
