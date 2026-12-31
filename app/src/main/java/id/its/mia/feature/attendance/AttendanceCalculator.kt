package id.its.mia.feature.attendance

import id.its.mia.core.database.entity.ClassMeetingEntity

data class AttendanceSummary(
    val hadirCount: Int,
    val izinSakitCount: Int,
    val alpaOtherCount: Int,
    val recordedTotal: Int,
    val hadirPercentage: Float?,
)

object AttendanceCalculator {
    fun summarize(meetings: List<ClassMeetingEntity>): AttendanceSummary {
        var hadir = 0
        var izinSakit = 0
        var alpaOther = 0

        meetings.forEach { meeting ->
            val raw = meeting.jenisHadir?.takeIf { it.isNotBlank() }
                ?: meeting.status?.takeIf {
                    it.isNotBlank() && it.trim().lowercase() !in SESSION_LIFECYCLE_STATUSES
                }
                ?: return@forEach
            val normalized = raw.trim().lowercase()
            when {
                normalized in setOf("h", "hadir", "present") -> hadir++
                normalized in setOf("i", "s", "izin", "sakit", "excused", "sick") -> izinSakit++
                else -> alpaOther++
            }
        }

        val total = hadir + izinSakit + alpaOther
        val percentage = if (total > 0) (hadir.toFloat() / total.toFloat()) * 100f else null
        return AttendanceSummary(
            hadirCount = hadir,
            izinSakitCount = izinSakit,
            alpaOtherCount = alpaOther,
            recordedTotal = total,
            hadirPercentage = percentage,
        )
    }

    private val SESSION_LIFECYCLE_STATUSES = setOf(
        "selesai",
        "berlangsung",
        "belum dimulai",
        "belum mulai",
        "terjadwal",
    )
}
