package id.its.mia.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.StudentProfileEntity
import id.its.mia.core.database.entity.SyncMetadataEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MiaDatabaseTest {

    private lateinit var database: MiaDatabase
    private lateinit var cleaner: LocalDataCleaner

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MiaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cleaner = LocalDataCleaner(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun transcriptDao_keepsRetakenCourseInDifferentSemestersDistinct() = runTest {
        val oldAttempt = TranscriptCourseEntity(
            idMk = "MK1",
            idSmt = "20241",
            kodeMk = "EF234101",
            smtMk = 1,
            nama = "Algoritma",
            namaEn = "Algorithms",
            sks = 3,
            nilaiHuruf = "C",
            nilaiAngka = 2.0,
            sxn = 6.0,
            semester = "Gasal 2024/2025",
            idTahapKuliah = 1,
            isNew = false,
            lastChangedAt = null,
        )
        val retakeAttempt = oldAttempt.copy(
            idSmt = "20251",
            nilaiHuruf = "A",
            nilaiAngka = 4.0,
            sxn = 12.0,
            semester = "Gasal 2025/2026",
            isNew = true,
            lastChangedAt = 123456L,
        )

        database.transcriptDao().upsertCourses(listOf(oldAttempt, retakeAttempt))
        val rows = database.transcriptDao().observeAllCourses().first()

        assertEquals(2, rows.size)
        assertTrue(rows.any { it.idSmt == "20241" && it.nilaiHuruf == "C" })
        assertTrue(rows.any { it.idSmt == "20251" && it.nilaiHuruf == "A" && it.isNew })
    }

    @Test
    fun localDataCleaner_wipesAllTables() = runTest {
        database.profileDao().upsertProfile(
            StudentProfileEntity(
                id = "me",
                nrp = "5025211001",
                nama = "Budi Santoso",
                activeRole = "mhs",
                fotoUrl = null,
                jurusan = "Teknik Informatika",
                fakultas = "FTEIC",
                dosenWali = "Dr. Andi",
                statusAktif = "Aktif",
                semesterAktif = "Gasal 2026/2027",
                smtTempuh = 7,
                sksTempuh = 120,
                sksLulus = 120,
                sksTanpaC = 120,
                ipk = 3.8,
                sisaMasaStudi = "3 Semester",
                tahapKuliah = "Sarjana",
                jalurMasuk = "SNBT",
                isBeasiswa = false,
                beasiswa = null,
                telepon = null,
                alamatJson = "[]",
                riwayatBss = 0,
                mingguKe = 5,
            ),
        )
        database.attendanceDao().upsertClasses(
            listOf(
                ActiveClassEntity(
                    idKelas = "k-1",
                    kodeMk = "EF234101",
                    namaMk = "Algoritma",
                    namaMkEn = null,
                    namaKelas = "A",
                    jmlTerisi = 5,
                    bidangStudi = null,
                    isPermanen = true,
                    isWajibPresensi = true,
                    isPjj = false,
                    bentukKelas = "Tatap Muka",
                    jadwalKuliahJson = "[]",
                    dosenPengajarJson = "[]",
                ),
            ),
        )
        database.syncMetadataDao().upsert(
            SyncMetadataEntity(featureKey = "home", lastSyncedAt = 1000L, sessionStatus = "ACTIVE"),
        )

        cleaner.clearAll()

        assertNull(database.profileDao().observeProfile().first())
        assertTrue(database.attendanceDao().observeClasses().first().isEmpty())
        assertNull(database.syncMetadataDao().get("home"))
    }
}
