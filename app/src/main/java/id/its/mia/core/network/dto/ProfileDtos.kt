package id.its.mia.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BiodataDto(
    @SerialName("nama_smt") val namaSmt: String? = null,
    @SerialName("nama_lengkap") val namaLengkap: String? = null,
    @SerialName("tempat_lahir") val tempatLahir: String? = null,
    @SerialName("tanggal_lahir") val tanggalLahir: String? = null,
    @SerialName("nama_ibu") val namaIbu: String? = null,
    @SerialName("jenis_kelamin") val jenisKelamin: String? = null,
    @SerialName("nik_paspor") val nikPaspor: String? = null,
    val nim: String? = null,
    @SerialName("dikti_sks_smt_terakhir") val diktiSksSmtTerakhir: Int? = null,
    @SerialName("id_status_persetujuan") val idStatusPersetujuan: Int? = null,
    @SerialName("catatan_biodata") val catatanBiodata: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class CutiHistoryItemDto(
    val id: String = "",
    val semester: String? = null,
    @SerialName("nama_smt") val namaSmt: String? = null,
    val alasan: String? = null,
    val status: String? = null,
    @SerialName("tanggal_pengajuan") val tanggalPengajuan: String? = null,
    val keterangan: String? = null,
)
