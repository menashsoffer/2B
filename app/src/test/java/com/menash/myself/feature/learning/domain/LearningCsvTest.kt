package com.menash.myself.feature.learning.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LearningCsvTest {
    @Test
    fun oldestFirst_quotedWhenNeeded_formulasDefused() {
        val day = LocalDate.of(2026, 12, 25)
        val csv = LearningCsv.export(
            listOf(
                lesson("b", day, topic = "AI", note = "=SUM(1)", title = "Agents, part \"2\"", at = 2),
                lesson("a", day.minusDays(1), note = "שורה\nשנייה", title = "ראשון", at = 1),
            ),
        )
        assertTrue(csv.startsWith("\uFEFFdate,title,topic,learned,source,url\n"))
        val lines = csv.removePrefix("\uFEFF").lines()
        assertTrue(lines[1].startsWith("2026-12-24,ראשון,,\"שורה"))
        assertTrue(csv.contains("2026-12-25,\"Agents, part \"\"2\"\"\",AI,'=SUM(1),self,https://www.youtube.com/watch?v=vidb"))
        assertEquals(1, csv.split("\n2026-12-25").size - 1)
    }
}
