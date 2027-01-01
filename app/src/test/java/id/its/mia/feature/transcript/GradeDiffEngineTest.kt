package id.its.mia.feature.transcript

import id.its.mia.core.database.entity.TranscriptCourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeDiffEngineTest {

    @Test
    fun diff_ignoresInitialSyncWhenPreviousIsEmpty() {
        val incoming = listOf(
            course(idMk = "MK1", idSmt = "20251", kodeMk = "EF1", huruf = "A", angka = 4.0),
        )
        assertTrue(GradeDiffEngine.diff(emptyList(), incoming).isEmpty())
    }

    @Test
    fun diff_detectsNewCourseAndChangedGrade_ignoresUnchanged() {
        val previous = listOf(
            course(idMk = "MK1", idSmt = "20251", kodeMk = "EF1", huruf = "B", angka = 3.0),
            course(idMk = "MK3", idSmt = "20251", kodeMk = "EF3", huruf = "A", angka = 4.0),
        )
        val incoming = listOf(
            course(idMk = "MK1", idSmt = "20251", kodeMk = "EF1", huruf = "A", angka = 4.0),
            course(idMk = "MK2", idSmt = "20251", kodeMk = "EF2", huruf = "AB", angka = 3.5),
            course(idMk = "MK3", idSmt = "20251", kodeMk = "EF3", huruf = "A", angka = 4.0),
        )

        val changes = GradeDiffEngine.diff(previous, incoming)

        assertEquals(2, changes.size)
        val updated = changes.first { it.idMk == "MK1" }
        assertEquals("B", updated.oldGrade)
        assertEquals("A", updated.newGrade)
        val added = changes.first { it.idMk == "MK2" }
        assertEquals(null, added.oldGrade)
        assertEquals("AB", added.newGrade)
    }

    @Test
    fun diff_ignoresPlaceholderDashAndAlertsWhenRealGradeArrives() {
        val previous = listOf(
            course(idMk = "MK1", idSmt = "20261", kodeMk = "EF1", huruf = "-", angka = 0.0),
        )
        val stillUngraded = listOf(
            course(idMk = "MK1", idSmt = "20261", kodeMk = "EF1", huruf = "-", angka = 0.0),
            course(idMk = "MK2", idSmt = "20261", kodeMk = "EF2", huruf = "-", angka = 0.0),
        )
        assertTrue(GradeDiffEngine.diff(previous, stillUngraded).isEmpty())

        val graded = listOf(
            course(idMk = "MK1", idSmt = "20261", kodeMk = "EF1", huruf = "AB", angka = 3.5),
            course(idMk = "MK2", idSmt = "20261", kodeMk = "EF2", huruf = "-", angka = 0.0),
        )
        val changes = GradeDiffEngine.diff(previous, graded)
        assertEquals(1, changes.size)
        assertEquals("MK1", changes[0].idMk)
        assertEquals(null, changes[0].oldGrade)
        assertEquals("AB", changes[0].newGrade)
    }

    private fun course(
        idMk: String,
        idSmt: String,
        kodeMk: String,
        huruf: String?,
        angka: Double?,
    ) = TranscriptCourseEntity(
        idMk = idMk,
        idSmt = idSmt,
        kodeMk = kodeMk,
        smtMk = 1,
        nama = "MK $idMk",
        namaEn = null,
        sks = 3,
        nilaiHuruf = huruf,
        nilaiAngka = angka,
        sxn = angka?.times(3),
        semester = null,
        idTahapKuliah = 1,
    )
}
