package com.menash.myself.feature.learning.domain

/** Every video as CSV, for analysis outside the app. UTF-8 with a BOM so Excel shows Hebrew correctly. */
object LearningCsv {
    private const val BOM = "\uFEFF"
    private val header = listOf("date", "title", "topic", "learned", "source", "url")

    fun export(lessons: List<Lesson>): String = buildString {
        append(BOM)
        appendLine(header.joinToString(","))
        lessons.sortedWith(compareBy<Lesson> { it.watchedOn }.thenBy { it.createdAt }).forEach { lesson ->
            appendLine(
                listOf(lesson.watchedOn.toString(), lesson.title, lesson.topic, lesson.note, lesson.source.name.lowercase(), lesson.url)
                    .joinToString(",") { cell(it) },
            )
        }
    }

    /** Quotes a cell when it must be, and stops a cell from starting a spreadsheet formula. */
    private fun cell(value: String): String {
        val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
}
