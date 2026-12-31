package id.its.mia.feature.transcript

import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TranscriptCalculatorTest {

    @Test
    fun calculateSemesterIps_excludesPendingNullAndZeroSksRows_andNeverProducesNaN() {
        val courses = listOf(
            course(idMk = "MK1", idSmt = "20251", sks = 3, huruf = "A", angka = 4.0, sxn = 12.0),
            course(idMk = "MK2", idSmt = "20251", sks = 3, huruf = "AB", angka = 3.5, sxn = 10.5),
            course(idMk = "MK3", idSmt = "20251", sks = 3, huruf = "T", angka = 0.0, sxn = 0.0),
            course(idMk = "MK4", idSmt = "20251", sks = 2, huruf = null, angka = null, sxn = null),
            course(idMk = "MK5", idSmt = "20251", sks = 0, huruf = "A", angka = 4.0, sxn = 0.0),
            course(idMk = "MK6", idSmt = "20252", sks = 3, huruf = "BL", angka = 0.0, sxn = 0.0),
        )
        val semesters = listOf(
            SemesterRefEntity(id = "20251", nama = "Gasal 2025/2026", namaEn = null, isAktif = false, tanggalMulai = null, tanggalSelesai = null),
            SemesterRefEntity(id = "20252", nama = "Genap 2025/2026", namaEn = null, isAktif = true, tanggalMulai = null, tanggalSelesai = null),
        )

        val result = TranscriptCalculator.calculateSemesterIps(courses, semesters)

        assertEquals(1, result.size)
        val first = result.single()
        assertEquals("20251", first.idSmt)
        assertEquals("Gasal 2025/2026", first.semesterName)
        assertEquals(6, first.totalSks)
        assertEquals(3.75, first.ips, 0.0001)
        assertFalse(first.ips.isNaN())
    }

    private fun course(
        idMk: String,
        idSmt: String,
        sks: Int,
        huruf: String?,
        angka: Double?,
        sxn: Double?,
    ) = TranscriptCourseEntity(
        idMk = idMk,
        idSmt = idSmt,
        kodeMk = "EF$idMk",
        smtMk = 1,
        nama = "MK $idMk",
        namaEn = null,
        sks = sks,
        nilaiHuruf = huruf,
        nilaiAngka = angka,
        sxn = sxn,
        semester = null,
        idTahapKuliah = 1,
    )
}
