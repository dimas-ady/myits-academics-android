package id.its.mia.feature.transcript

import id.its.mia.core.database.entity.TranscriptCourseEntity

data class GradeChange(
    val idMk: String,
    val idSmt: String,
    val namaMk: String,
    val oldGrade: String?,
    val newGrade: String,
)

object GradeDiffEngine {

    private val PLACEHOLDER_GRADES = setOf("-", "_")

    private fun key(course: TranscriptCourseEntity): String =
        "${course.idMk}|${course.idSmt}|${course.kodeMk}"

    fun diff(
        previous: List<TranscriptCourseEntity>,
        incoming: List<TranscriptCourseEntity>,
    ): List<GradeChange> {
        // Never emit a notification storm on initial sync.
        if (previous.isEmpty()) return emptyList()

        val previousByKey = previous.associateBy(::key)
        return incoming.mapNotNull { next ->
            val nextGrade = next.nilaiHuruf?.trim().orEmpty()
            if (nextGrade.isEmpty() || nextGrade in PLACEHOLDER_GRADES) return@mapNotNull null

            val prev = previousByKey[key(next)]
            val prevGrade = prev?.nilaiHuruf?.trim()?.takeIf { it.isNotEmpty() && it !in PLACEHOLDER_GRADES }
            val gradeChanged = prev == null || prevGrade != nextGrade || prev.nilaiAngka != next.nilaiAngka
            if (gradeChanged) {
                GradeChange(
                    idMk = next.idMk,
                    idSmt = next.idSmt,
                    namaMk = next.nama,
                    oldGrade = prevGrade,
                    newGrade = nextGrade,
                )
            } else {
                null
            }
        }
    }
}
