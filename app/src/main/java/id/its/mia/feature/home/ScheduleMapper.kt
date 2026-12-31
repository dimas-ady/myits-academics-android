package id.its.mia.feature.home

import id.its.mia.core.database.entity.ActiveClassEntity
import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.network.MiaJson
import id.its.mia.core.network.dto.JadwalKuliahDto
import java.time.DayOfWeek
import java.time.LocalDate

data class LecturePeriodStatus(
    val isInSession: Boolean,
    val reason: String? = null,
)

data class ScheduleSlot(
    val idKelas: String,
    val kodeMk: String,
    val namaMk: String,
    val namaKelas: String,
    val dayOfWeek: DayOfWeek,
    val jamMulai: String,
    val jamSelesai: String,
    val ruangan: String,
    val isPjj: Boolean,
)

object ScheduleMapper {

    fun evaluateLecturePeriod(
        semesters: List<SemesterRefEntity>,
        mingguKe: Int?,
        today: LocalDate = LocalDate.now(),
    ): LecturePeriodStatus {
        if (mingguKe != null && mingguKe <= 0) {
            return LecturePeriodStatus(
                isInSession = false,
                reason = "Sedang di luar masa perkuliahan / libur semester.",
            )
        }
        val activeSemester = semesters.firstOrNull { it.isAktif }
        if (activeSemester != null) {
            val start = parseIsoDate(activeSemester.tanggalMulai)
            val end = parseIsoDate(activeSemester.tanggalSelesai)
            if (start != null && today.isBefore(start)) {
                return LecturePeriodStatus(
                    isInSession = false,
                    reason = "Masa perkuliahan ${activeSemester.nama} belum dimulai.",
                )
            }
            if (end != null && today.isAfter(end)) {
                return LecturePeriodStatus(
                    isInSession = false,
                    reason = "Masa perkuliahan ${activeSemester.nama} telah berakhir.",
                )
            }
        }
        return LecturePeriodStatus(isInSession = true)
    }

    private fun parseIsoDate(raw: String?): LocalDate? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.length < 10) return null
        return runCatching { LocalDate.parse(trimmed.take(10)) }.getOrNull()
    }

    fun mapAndSortByDay(classes: List<ActiveClassEntity>): Map<DayOfWeek, List<ScheduleSlot>> {
        val slots = classes.flatMap { activeClass ->
            val jadwalList = runCatching {
                MiaJson.decodeFromString<List<JadwalKuliahDto>>(activeClass.jadwalKuliahJson)
            }.getOrDefault(emptyList())

            jadwalList.mapNotNull { slot ->
                val day = parseDayOfWeek(slot.hari) ?: parseDayOfWeek(slot.hariEn) ?: return@mapNotNull null
                ScheduleSlot(
                    idKelas = activeClass.idKelas,
                    kodeMk = activeClass.kodeMk,
                    namaMk = activeClass.namaMk,
                    namaKelas = activeClass.namaKelas,
                    dayOfWeek = day,
                    jamMulai = slot.jamMulai.orEmpty(),
                    jamSelesai = slot.jamSelesai.orEmpty(),
                    ruangan = slot.ruangan.orEmpty().ifBlank { if (activeClass.isPjj) "Daring / PJJ" else "-" },
                    isPjj = activeClass.isPjj,
                )
            }
        }
        return slots
            .groupBy { it.dayOfWeek }
            .mapValues { (_, daySlots) -> daySlots.sortedBy { it.jamMulai } }
            .toSortedMap()
    }

    fun forDay(classes: List<ActiveClassEntity>, day: DayOfWeek): List<ScheduleSlot> =
        mapAndSortByDay(classes)[day].orEmpty()

    fun dayLabel(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Senin"
        DayOfWeek.TUESDAY -> "Selasa"
        DayOfWeek.WEDNESDAY -> "Rabu"
        DayOfWeek.THURSDAY -> "Kamis"
        DayOfWeek.FRIDAY -> "Jumat"
        DayOfWeek.SATURDAY -> "Sabtu"
        DayOfWeek.SUNDAY -> "Minggu"
    }

    private fun parseDayOfWeek(raw: String?): DayOfWeek? = when (raw?.trim()?.lowercase()) {
        "senin", "monday", "mon" -> DayOfWeek.MONDAY
        "selasa", "tuesday", "tue" -> DayOfWeek.TUESDAY
        "rabu", "wednesday", "wed" -> DayOfWeek.WEDNESDAY
        "kamis", "thursday", "thu" -> DayOfWeek.THURSDAY
        "jumat", "jum'at", "friday", "fri" -> DayOfWeek.FRIDAY
        "sabtu", "saturday", "sat" -> DayOfWeek.SATURDAY
        "minggu", "ahad", "sunday", "sun" -> DayOfWeek.SUNDAY
        else -> null
    }
}
