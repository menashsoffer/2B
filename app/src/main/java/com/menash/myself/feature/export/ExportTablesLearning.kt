package com.menash.myself.feature.export

import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.learning.domain.LearningProgress

private val learningHeader = listOf("תאריך", "כותרת", "נושא", "מה למדתי", "מקור", "קישור")

internal fun learningSheet(input: ExportInput): ExportSheet? = sheet(
    "למידה",
    learningHeader,
    LearningProgress.search(input.lessons, "").map { lesson ->
        listOf(
            date(lesson.watchedOn),
            text(lesson.title),
            text(lesson.topic),
            textOrNull(lesson.note),
            text(lessonSourceWord(lesson.source)),
            text(lesson.url),
        )
    },
)
