package id.its.mia.feature.transcript

import id.its.mia.core.database.entity.SemesterRefEntity
import id.its.mia.core.database.entity.TranscriptCourseEntity

data class SemesterIpsEstimate(
    val idSmt: String,
    val semesterName: String,
    val totalSks: Int,
    val ips: Double,
)

object TranscriptCalculator {

    private val EXCLUDED_GRADES = setOf("T", "BL", "K", "-")

    fun isGradedForIps(course: TranscriptCourseEntity): Boolean {
        val grade = course.nilaiHuruf?.trim()?.uppercase().orEmpty()
        return course.sks > 0 &&
            grade.isNotEmpty() &&
            grade !in EXCLUDED_GRADES &&
            course.sxn != null
    }

    fun calculateSemesterIps(
        courses: List<TranscriptCourseEntity>,
        semesters: List<SemesterRefEntity>,
    ): List<SemesterIpsEstimate> {
        val semesterNameById = semesters.associateBy({ it.id }, { it.nama })

        return courses
            .filter(::isGradedForIps)
            .groupBy { it.idSmt }
            .toSortedMap()
            .mapNotNull { (idSmt, semesterCourses) ->
                val totalSks = semesterCourses.sumOf { it.sks }
                if (totalSks <= 0) return@mapNotNull null
                val totalSxn = semesterCourses.sumOf { it.sxn ?: 0.0 }
                val ips = totalSxn / totalSks.toDouble()
                if (ips.isNaN() || ips.isInfinite()) return@mapNotNull null
                val label = semesterNameById[idSmt]
                    ?: semesterCourses.firstNotNullOfOrNull { it.semester }
                    ?: idSmt
                SemesterIpsEstimate(
                    idSmt = idSmt,
                    semesterName = label,
                    totalSks = totalSks,
                    ips = ips,
                )
            }
    }
}
