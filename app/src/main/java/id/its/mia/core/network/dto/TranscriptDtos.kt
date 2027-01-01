package id.its.mia.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

@Serializable
data class TranscriptResponseDto(
    @SerialName("id_mhs") val idMhs: String? = null,
    val nrp: String? = null,
    val nama: String? = null,
    @SerialName("tahun_masuk") val tahunMasuk: Int? = null,
    val status: String? = null,
    @SerialName("sks_tempuh") val sksTempuh: Int? = null,
    @SerialName("sks_lulus") val sksLulus: Int? = null,
    val ipk: Double? = null,
    @SerialName("judul_ta") val judulTa: String? = null,
    @SerialName("pembimbing_1") val pembimbing1: String? = null,
    val transkrip: List<TranscriptCourseDto> = emptyList(),
    @SerialName("tahap_kuliah") val tahapKuliah: List<TahapKuliahDto> = emptyList(),
)

@Serializable
data class TranscriptCourseDto(
    @SerialName("id_mk") val idMk: String = "",
    @SerialName("kode_mk") val kodeMk: String = "",
    @SerialName("smt_mk") val smtMk: Int? = null,
    val nama: String = "",
    @SerialName("nama_en") val namaEn: String? = null,
    val sks: Int = 0,
    @SerialName("nilai_huruf") val nilaiHuruf: String? = null,
    @SerialName("nilai_angka") val nilaiAngkaRaw: JsonElement? = null,
    @SerialName("sxn") val sxnRaw: JsonElement? = null,
    @SerialName("id_smt") val idSmt: String = "",
    val semester: String? = null,
    @SerialName("id_tahap_kuliah") val idTahapKuliah: Int? = null,
) {
    // Endpoint daftar-nilai mengirim string placeholder seperti "_" untuk MK yang belum dinilai.
    val nilaiAngka: Double? get() = extractOptionalDouble(nilaiAngkaRaw)
    val sxn: Double? get() = extractOptionalDouble(sxnRaw)
}

@Serializable
data class TahapKuliahDto(
    @SerialName("id_tahap_kuliah") val idTahapKuliah: Int = 0,
    val nama: String = "",
    @SerialName("total_sks") val totalSks: Int = 0,
    val ip: Double? = null,
)

private fun extractOptionalDouble(element: JsonElement?): Double? {
    val primitive = element as? JsonPrimitive ?: return null
    primitive.doubleOrNull?.let { return it }
    val text = primitive.contentOrNull?.trim().orEmpty()
    if (text.isEmpty() || text == "-" || text == "_") return null
    return text.toDoubleOrNull()
}
