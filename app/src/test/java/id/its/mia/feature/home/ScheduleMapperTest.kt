package id.its.mia.feature.home

import id.its.mia.core.database.entity.ActiveClassEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class ScheduleMapperTest {

    @Test
    fun forDay_mapsIndonesianAndEnglishDayNames_andSortsByJamMulai() {
        val classes = listOf(
            ActiveClassEntity(
                idKelas = "k-1",
                kodeMk = "EF234101",
                namaMk = "Matkul Pagi",
                namaMkEn = null,
                namaKelas = "A",
                jmlTerisi = 3,
                bidangStudi = null,
                isPermanen = true,
                isWajibPresensi = true,
                isPjj = false,
                bentukKelas = "Tatap Muka",
                jadwalKuliahJson = """[{"hari":"Senin","hari_en":"Monday","jam_mulai":"10:00","jam_selesai":"11:50","ruangan":"IF-101"}]""",
                dosenPengajarJson = "[]",
            ),
            ActiveClassEntity(
                idKelas = "k-2",
                kodeMk = "EF234102",
                namaMk = "Matkul Lebih Pagi",
                namaMkEn = null,
                namaKelas = "B",
                jmlTerisi = 4,
                bidangStudi = null,
                isPermanen = true,
                isWajibPresensi = true,
                isPjj = false,
                bentukKelas = "Tatap Muka",
                jadwalKuliahJson = """[{"hari":"Monday","hari_en":"Monday","jam_mulai":"07:30","jam_selesai":"09:20","ruangan":"IF-102"}]""",
                dosenPengajarJson = "[]",
            ),
            ActiveClassEntity(
                idKelas = "k-3",
                kodeMk = "EF234103",
                namaMk = "Matkul Selasa",
                namaMkEn = null,
                namaKelas = "C",
                jmlTerisi = 2,
                bidangStudi = null,
                isPermanen = true,
                isWajibPresensi = true,
                isPjj = true,
                bentukKelas = "Daring",
                jadwalKuliahJson = """[{"hari":"Selasa","hari_en":"Tuesday","jam_mulai":"08:00","jam_selesai":"09:50","ruangan":"Zoom"}]""",
                dosenPengajarJson = "[]",
            ),
        )

        val mondaySlots = ScheduleMapper.forDay(classes, DayOfWeek.MONDAY)
        assertEquals(2, mondaySlots.size)
        assertEquals("07:30", mondaySlots[0].jamMulai)
        assertEquals("10:00", mondaySlots[1].jamMulai)
        assertEquals("k-2", mondaySlots[0].idKelas)

        val tuesdaySlots = ScheduleMapper.forDay(classes, DayOfWeek.TUESDAY)
        assertEquals(1, tuesdaySlots.size)
        assertEquals(true, tuesdaySlots[0].isPjj)
    }
}
