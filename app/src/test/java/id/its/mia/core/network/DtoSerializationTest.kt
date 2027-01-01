package id.its.mia.core.network

import id.its.mia.core.network.dto.ClassMeetingDto
import id.its.mia.core.network.dto.CutiHistoryItemDto
import id.its.mia.core.network.dto.TranscriptResponseDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DtoSerializationTest {

    private val json: Json = MiaJson

    @Test
    fun transcriptMatkul_parsesMixedIntAndFloatNilaiAngkaAndSxn_withNullOptionalFields() {
        val raw = """
            {
              "code": 200,
              "message": "OK",
              "data": {
                "id_mhs": "1001",
                "nrp": "5025211001",
                "nama": "Budi Santoso",
                "tahun_masuk": 2021,
                "status": "Aktif",
                "sks_tempuh": 110,
                "sks_lulus": 110,
                "ipk": 3.8,
                "judul_ta": null,
                "pembimbing_1": null,
                "transkrip": [
                  {
                    "id_mk": "MK1",
                    "kode_mk": "EF234101",
                    "smt_mk": 1,
                    "nama": "Dasar Pemrograman",
                    "nama_en": "Programming Fundamentals",
                    "sks": 3,
                    "nilai_huruf": "A",
                    "nilai_angka": 4,
                    "sxn": 12,
                    "id_smt": "20211",
                    "semester": "Gasal 2021/2022",
                    "id_tahap_kuliah": 1
                  },
                  {
                    "id_mk": "MK2",
                    "kode_mk": "EF234102",
                    "smt_mk": 1,
                    "nama": "Struktur Data",
                    "nama_en": "Data Structures",
                    "sks": 3,
                    "nilai_huruf": "AB",
                    "nilai_angka": 3.5,
                    "sxn": 10.5,
                    "id_smt": "20211",
                    "semester": "Gasal 2021/2022",
                    "id_tahap_kuliah": 1
                  }
                ],
                "tahap_kuliah": [
                  {
                    "id_tahap_kuliah": 1,
                    "nama": "Persiapan",
                    "total_sks": 36,
                    "ip": 3.85
                  }
                ]
              }
            }
        """.trimIndent()

        val envelope = json.decodeFromString<ApiEnvelope<TranscriptResponseDto>>(raw)
        val data = envelope.data!!
        assertEquals(200, envelope.code)
        assertEquals("5025211001", data.nrp)
        assertEquals(3.8, data.ipk!!, 0.0001)
        assertNull(data.judulTa)
        assertEquals(4.0, data.transkrip[0].nilaiAngka!!, 0.0001)
        assertEquals(12.0, data.transkrip[0].sxn!!, 0.0001)
        assertEquals(3.5, data.transkrip[1].nilaiAngka!!, 0.0001)
        assertEquals(10.5, data.transkrip[1].sxn!!, 0.0001)
        assertEquals(1, data.tahapKuliah.size)
        assertEquals(3.85, data.tahapKuliah[0].ip!!, 0.0001)
    }

    @Test
    fun classMeeting_parsesNullCoordinatesAndIzinFields() {
        val raw = """
            {
              "code": 200,
              "message": "OK",
              "data": [
                {
                  "id_tatap_muka": "tm-1",
                  "id_kelas": "k-1",
                  "pertemuan_ke": 1,
                  "tanggal": "2026-09-01",
                  "hari": "Selasa",
                  "jam_mulai": "08:00",
                  "jam_selesai": "09:50",
                  "tm_mulai": "08:05",
                  "tm_selesai": "09:45",
                  "dosen": "Dr. Andi",
                  "ruangan": "IF-101",
                  "topik_kuliah": "Pengantar",
                  "jenis_hadir": "Hadir",
                  "jenis_hadir_tm": null,
                  "status": "Hadir",
                  "via": "QR",
                  "jam_catat": "08:10:00",
                  "latitude": null,
                  "longitude": null,
                  "jenis_izin": null,
                  "alasan": null,
                  "bukti_dokumen": null,
                  "is_izin_disetujui": null
                }
              ]
            }
        """.trimIndent()

        val envelope = json.decodeFromString<ApiEnvelope<List<ClassMeetingDto>>>(raw)
        val meeting = envelope.data!!.single()
        assertEquals("tm-1", meeting.idTatapMuka)
        assertEquals(1, meeting.pertemuanKe)
        assertNull(meeting.latitude)
        assertNull(meeting.longitude)
        assertNull(meeting.jenisIzin)
        assertNull(meeting.buktiDokumen)
    }

    @Test
    fun classMeeting_parsesRecorderDeviceIpAndApproverFields() {
        val raw = """
            {
              "code": 200,
              "data": [
                {
                  "id_tatap_muka": "tm-2",
                  "id_kelas": "k-1",
                  "pertemuan_ke": 2,
                  "pencatat": "Dimas Adiyaksa",
                  "ip_address": "10.125.147.140",
                  "user_agent": "Firefox v155.0 on Linux x86_64",
                  "disetujui_oleh": "Dr. Dosen"
                }
              ]
            }
        """.trimIndent()

        val meeting = json.decodeFromString<ApiEnvelope<List<ClassMeetingDto>>>(raw).data!!.single()
        assertEquals("Dimas Adiyaksa", meeting.pencatat)
        assertEquals("10.125.147.140", meeting.ipAddress)
        assertEquals("Firefox v155.0 on Linux x86_64", meeting.userAgent)
        assertEquals("Dr. Dosen", meeting.disetujuiOleh)
    }

    @Test
    fun cutiHistory_parsesEmptyArrayWithLinksAndMeta() {
        val raw = """
            {
              "code": 200,
              "message": "OK",
              "data": [],
              "links": { "next": "" },
              "meta": { "total": 0 }
            }
        """.trimIndent()

        val envelope = json.decodeFromString<ApiEnvelope<List<CutiHistoryItemDto>>>(raw)
        assertTrue(envelope.data!!.isEmpty())
        assertEquals("", envelope.links?.next)
        assertEquals(0, envelope.meta?.total)
    }

    @Test
    fun daftarNilai_parsesUnderscoreSxnPlaceholderSafely() {
        val raw = """
            {
              "code": 200,
              "data": {
                "transkrip": [
                  {
                    "id_mk": "mk-1",
                    "kode_mk": "EF234301",
                    "nama": "Struktur Data",
                    "sks": 3,
                    "nilai_huruf": "-",
                    "nilai_angka": 0,
                    "sxn": "_",
                    "id_smt": "20261",
                    "semester": "Gasal 2026/2027"
                  },
                  {
                    "id_mk": "mk-2",
                    "kode_mk": "EF234302",
                    "nama": "Basis Data",
                    "sks": 4,
                    "nilai_huruf": "A",
                    "nilai_angka": 4,
                    "sxn": 16,
                    "id_smt": "20261",
                    "semester": "Gasal 2026/2027"
                  }
                ]
              }
            }
        """.trimIndent()

        val courses = json.decodeFromString<ApiEnvelope<id.its.mia.core.network.dto.TranscriptResponseDto>>(raw).data!!.transkrip
        assertEquals(2, courses.size)
        assertEquals(null, courses[0].sxn)
        assertEquals(0.0, courses[0].nilaiAngka)
        assertEquals(16.0, courses[1].sxn)
        assertEquals(4.0, courses[1].nilaiAngka)
    }
}
