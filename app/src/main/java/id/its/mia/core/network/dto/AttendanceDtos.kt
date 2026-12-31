package id.its.mia.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PresensiDashboardDto(
    @SerialName("minggu_ke") val mingguKe: Int? = null,
    val kuliah: List<ActiveClassDto> = emptyList(),
)

@Serializable
data class JadwalKuliahDto(
    val hari: String? = null,
    @SerialName("hari_en") val hariEn: String? = null,
    @SerialName("jam_mulai") val jamMulai: String? = null,
    @SerialName("jam_selesai") val jamSelesai: String? = null,
    val ruangan: String? = null,
)

@Serializable
data class ActiveClassDto(
    @SerialName("id_kelas") val idKelas: String = "",
    @SerialName("kode_mk") val kodeMk: String = "",
    @SerialName("nama_mk") val namaMk: String = "",
    @SerialName("nama_mk_en") val namaMkEn: String? = null,
    @SerialName("nama_kelas") val namaKelas: String = "",
    @SerialName("jml_terisi") val jmlTerisi: Int? = null,
    @SerialName("bidang_studi") val bidangStudi: String? = null,
    @SerialName("is_permanen") val isPermanen: Boolean? = null,
    @SerialName("is_wajib_presensi") val isWajibPresensi: Boolean? = null,
    @SerialName("is_pjj") val isPjj: Boolean? = null,
    @SerialName("bentuk_kelas") val bentukKelas: String? = null,
    @SerialName("jadwal_kuliah") val jadwalKuliah: List<JadwalKuliahDto> = emptyList(),
)

@Serializable
data class ClassDetailDto(
    @SerialName("id_kelas") val idKelas: String = "",
    @SerialName("kode_mk") val kodeMk: String = "",
    @SerialName("nama_mk") val namaMk: String = "",
    @SerialName("nama_mk_en") val namaMkEn: String? = null,
    @SerialName("nama_kelas") val namaKelas: String = "",
    @SerialName("jml_terisi") val jmlTerisi: Int? = null,
    @SerialName("bidang_studi") val bidangStudi: String? = null,
    @SerialName("is_permanen") val isPermanen: Boolean? = null,
    @SerialName("is_wajib_presensi") val isWajibPresensi: Boolean? = null,
    @SerialName("is_pjj") val isPjj: Boolean? = null,
    @SerialName("bentuk_kelas") val bentukKelas: String? = null,
    @SerialName("jadwal_kuliah") val jadwalKuliah: List<JadwalKuliahDto> = emptyList(),
    @SerialName("dosen_pengajar") val dosenPengajar: List<String> = emptyList(),
    @SerialName("dosen_pengajar_rencana") val dosenPengajarRencana: List<LecturerDto> = emptyList(),
)

@Serializable
data class LecturerDto(
    @SerialName("id_pegawai") val idPegawai: String? = null,
    val nama: String? = null,
    @SerialName("rencana_tm") val rencanaTm: Int? = null,
)

@Serializable
data class ClassMeetingDto(
    @SerialName("id_tatap_muka") val idTatapMuka: String = "",
    @SerialName("id_kelas") val idKelas: String = "",
    @SerialName("pertemuan_ke") val pertemuanKe: Int = 0,
    val tanggal: String? = null,
    val hari: String? = null,
    @SerialName("jam_mulai") val jamMulai: String? = null,
    @SerialName("jam_selesai") val jamSelesai: String? = null,
    @SerialName("tm_mulai") val tmMulai: String? = null,
    @SerialName("tm_selesai") val tmSelesai: String? = null,
    val dosen: String? = null,
    val ruangan: String? = null,
    @SerialName("topik_kuliah") val topikKuliah: String? = null,
    @SerialName("jenis_hadir") val jenisHadir: String? = null,
    @SerialName("jenis_hadir_tm") val jenisHadirTm: String? = null,
    val status: String? = null,
    val via: String? = null,
    val pencatat: String? = null,
    @SerialName("ip_address") val ipAddress: String? = null,
    @SerialName("user_agent") val userAgent: String? = null,
    @SerialName("jam_catat") val jamCatat: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("jenis_izin") val jenisIzin: String? = null,
    val alasan: String? = null,
    @SerialName("bukti_dokumen") val buktiDokumen: String? = null,
    @SerialName("is_izin_disetujui") val isIzinDisetujui: Boolean? = null,
    @SerialName("disetujui_oleh") val disetujuiOleh: String? = null,
)
