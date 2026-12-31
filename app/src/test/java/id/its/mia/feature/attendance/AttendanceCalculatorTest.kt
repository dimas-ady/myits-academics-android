package id.its.mia.feature.attendance

import id.its.mia.core.database.entity.ClassMeetingEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AttendanceCalculatorTest {

    @Test
    fun summarize_countsExplicitStatusesAndComputesPercentageOverRecordedMeetings() {
        val meetings = listOf(
            meeting("1", status = "Hadir"),
            meeting("2", status = "Hadir"),
            meeting("3", jenisHadir = "H", status = null),
            meeting("4", status = "Izin"),
            meeting("5", status = "Alpa"),
            meeting("6", status = ""),
        )

        val summary = AttendanceCalculator.summarize(meetings)

        assertEquals(3, summary.hadirCount)
        assertEquals(1, summary.izinSakitCount)
        assertEquals(1, summary.alpaOtherCount)
        assertEquals(5, summary.recordedTotal)
        assertEquals(60f, summary.hadirPercentage!!, 0.01f)
    }

    @Test
    fun summarize_withZeroRecordedMeetings_returnsNullPercentage() {
        val summary = AttendanceCalculator.summarize(emptyList())
        assertEquals(0, summary.recordedTotal)
        assertNull(summary.hadirPercentage)
    }

    @Test
    fun summarize_prioritizesJenisHadirOverSessionLifecycleStatus() {
        val meetings = listOf(
            meeting("1", jenisHadir = "H", status = "selesai"),
            meeting("2", jenisHadir = "I", status = "selesai"),
            meeting("3", jenisHadir = "A", status = "selesai"),
            meeting("4", jenisHadir = null, status = "selesai"),
        )

        val summary = AttendanceCalculator.summarize(meetings)

        assertEquals(1, summary.hadirCount)
        assertEquals(1, summary.izinSakitCount)
        assertEquals(1, summary.alpaOtherCount)
        assertEquals(3, summary.recordedTotal)
        assertEquals(33.33f, summary.hadirPercentage!!, 0.05f)
    }

    @Test
    fun splitLecturerNames_separatesMultiLecturerStringsAndPreservesTitleCommas() {
        val raw = listOf(
            "Dr. Andi Pratama, S.Kom., M.Sc.; Ir. Budi Santoso, M.T.",
            "Dr. Citra Dewi\nDr. Andi Pratama, S.Kom., M.Sc.",
            "Prof. Eko Wijaya | Dr. Fajar Nugroho<br>  ",
            "",
        )

        val result = splitLecturerNames(raw)

        assertEquals(
            listOf(
                "Dr. Andi Pratama, S.Kom., M.Sc.",
                "Ir. Budi Santoso, M.T.",
                "Dr. Citra Dewi",
                "Prof. Eko Wijaya",
                "Dr. Fajar Nugroho",
            ),
            result,
        )
    }

    private fun meeting(id: String, jenisHadir: String? = null, status: String?) = ClassMeetingEntity(
        idTatapMuka = id,
        idKelas = "k-1",
        pertemuanKe = id.toInt(),
        tanggal = "2026-09-0$id",
        hari = "Senin",
        jamMulai = "08:00",
        jamSelesai = "09:50",
        tmMulai = null,
        tmSelesai = null,
        dosen = "Dr. Andi",
        ruangan = "IF-101",
        topikKuliah = "Topik $id",
        jenisHadir = jenisHadir,
        jenisHadirTm = null,
        status = status,
        via = null,
        jamCatat = null,
        latitude = null,
        longitude = null,
        jenisIzin = null,
        alasan = null,
        buktiDokumen = null,
        isIzinDisetujui = null,
    )
}
