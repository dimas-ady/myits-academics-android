package id.its.mia.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "student_profile")
data class StudentProfileEntity(
    @PrimaryKey val id: String = "me",
    val nrp: String,
    val nama: String,
    val activeRole: String,
    val fotoUrl: String?,
    val jurusan: String?,
    val fakultas: String?,
    val dosenWali: String?,
    val statusAktif: String?,
    val semesterAktif: String?,
    val smtTempuh: Int?,
    val sksTempuh: Int?,
    val sksLulus: Int?,
    val sksTanpaC: Int?,
    val ipk: Double?,
    val sisaMasaStudi: String?,
    val tahapKuliah: String?,
    val jalurMasuk: String?,
    val isBeasiswa: Boolean,
    val beasiswa: String?,
    val telepon: String?,
    val alamatJson: String,
    val riwayatBss: Int?,
    val mingguKe: Int?,
)

@Entity(tableName = "semester_ref")
data class SemesterRefEntity(
    @PrimaryKey val id: String,
    val nama: String,
    val namaEn: String?,
    val isAktif: Boolean,
    val tanggalMulai: String?,
    val tanggalSelesai: String?,
)

@Entity(
    tableName = "transcript_courses",
    primaryKeys = ["idMk", "idSmt", "kodeMk"],
)
data class TranscriptCourseEntity(
    val idMk: String,
    val idSmt: String,
    val kodeMk: String,
    val smtMk: Int?,
    val nama: String,
    val namaEn: String?,
    val sks: Int,
    val nilaiHuruf: String?,
    val nilaiAngka: Double?,
    val sxn: Double?,
    val semester: String?,
    val idTahapKuliah: Int?,
    val isNew: Boolean = false,
    val lastChangedAt: Long? = null,
)

@Entity(tableName = "tahap_kuliah")
data class TahapKuliahEntity(
    @PrimaryKey val idTahapKuliah: Int,
    val nama: String,
    val totalSks: Int,
    val ip: Double?,
)

@Entity(tableName = "active_classes")
data class ActiveClassEntity(
    @PrimaryKey val idKelas: String,
    val kodeMk: String,
    val namaMk: String,
    val namaMkEn: String?,
    val namaKelas: String,
    val jmlTerisi: Int?,
    val bidangStudi: String?,
    val isPermanen: Boolean,
    val isWajibPresensi: Boolean,
    val isPjj: Boolean,
    val bentukKelas: String?,
    val jadwalKuliahJson: String,
    val dosenPengajarJson: String,
)

@Entity(
    tableName = "class_meetings",
    indices = [Index(value = ["idKelas"])],
)
data class ClassMeetingEntity(
    @PrimaryKey val idTatapMuka: String,
    val idKelas: String,
    val pertemuanKe: Int,
    val tanggal: String?,
    val hari: String?,
    val jamMulai: String?,
    val jamSelesai: String?,
    val tmMulai: String?,
    val tmSelesai: String?,
    val dosen: String?,
    val ruangan: String?,
    val topikKuliah: String?,
    val jenisHadir: String?,
    val jenisHadirTm: String?,
    val status: String?,
    val via: String?,
    val jamCatat: String?,
    val latitude: Double?,
    val longitude: Double?,
    val jenisIzin: String?,
    val alasan: String?,
    val buktiDokumen: String?,
    val isIzinDisetujui: Boolean?,
    val pencatat: String? = null,
    val ipAddress: String? = null,
    val userAgent: String? = null,
    val disetujuiOleh: String? = null,
)

@Entity(tableName = "biodata")
data class BiodataEntity(
    @PrimaryKey val id: String = "me",
    val namaSmt: String?,
    val namaLengkap: String?,
    val tempatLahir: String?,
    val tanggalLahir: String?,
    val namaIbu: String?,
    val jenisKelamin: String?,
    val nikPaspor: String?,
    val nim: String?,
    val diktiSksSmtTerakhir: Int?,
    val idStatusPersetujuan: Int?,
    val catatanBiodata: String?,
    val updatedAt: String?,
)

@Entity(tableName = "cuti_history")
data class CutiHistoryEntity(
    @PrimaryKey val id: String,
    val semester: String?,
    val namaSmt: String?,
    val alasan: String?,
    val status: String?,
    val tanggalPengajuan: String?,
    val keterangan: String?,
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val featureKey: String,
    val lastSyncedAt: Long,
    val sessionStatus: String,
)
