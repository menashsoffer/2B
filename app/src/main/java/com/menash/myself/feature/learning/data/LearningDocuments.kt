package com.menash.myself.feature.learning.data

import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import java.time.LocalDate

/**
 * users/{uid}/private/learning/items/{id} and users/{uid}/private/learningSettings/items/current.
 * Reading is strict: a broken document throws [IllegalArgumentException] and is reported, never filled in.
 */
object LearningDocuments {
    const val LESSONS = "learning"
    const val SETTINGS = "learningSettings"
    const val SETTINGS_ID = "current"
    const val VERSION = 1L
    const val MAX_TEXT = 2_000
    const val MAX_URL = 2_048

    fun encode(lesson: Lesson): Map<String, Any> = buildMap {
        put("url", lesson.url)
        lesson.videoId?.let { put("videoId", it) }
        put("title", lesson.title)
        put("watchedOn", lesson.watchedOn.toString())
        put("topic", lesson.topic)
        put("note", lesson.note)
        put("source", lesson.source.name)
        put("createdAt", lesson.createdAt)
        put("v", VERSION)
    }

    fun lesson(id: String, data: Map<String, Any?>): Lesson = strict("lesson $id") {
        checkVersion(data)
        Lesson(
            id = id,
            url = text(data["url"], MAX_URL).also { require(it.isNotBlank()) { "Empty url" } },
            videoId = data["videoId"] as String?,
            title = text(data["title"] ?: "", MAX_TEXT),
            watchedOn = LocalDate.parse(data["watchedOn"] as String),
            topic = text(data["topic"] ?: "", MAX_TEXT),
            note = text(data["note"] ?: "", MAX_TEXT),
            source = LessonSource.valueOf(data["source"] as String),
            createdAt = (data["createdAt"] as Number).toLong(),
        )
    }

    fun encode(settings: LearningSettings): Map<String, Any> = mapOf(
        "dailyGoal" to settings.dailyGoal.toLong(),
        "dailyMinimum" to settings.dailyMinimum.toLong(),
        "ifThen" to settings.ifThen,
        "v" to VERSION,
    )

    fun settings(data: Map<String, Any?>): LearningSettings = strict("settings") {
        checkVersion(data)
        val goal = count(data["dailyGoal"])
        val minimum = count(data["dailyMinimum"])
        require(minimum <= goal) { "Minimum above goal" }
        LearningSettings(dailyGoal = goal, dailyMinimum = minimum, ifThen = text(data["ifThen"] ?: "", MAX_TEXT))
    }

    private fun count(value: Any?): Int {
        val number = (value as Number).toLong()
        require(number in 1..LearningSettings.MAX_PER_DAY) { "Count out of range: $number" }
        return number.toInt()
    }

    private fun text(value: Any?, max: Int): String {
        val text = value as String
        require(text.length <= max) { "Text too long" }
        return text
    }

    private fun checkVersion(data: Map<String, Any?>) {
        val version = (data["v"] as Number?)?.toLong() ?: VERSION
        require(version <= VERSION) { "Written by a newer app (v$version)" }
    }

    private fun <T> strict(what: String, read: () -> T): T = try {
        read()
    } catch (e: RuntimeException) {
        throw IllegalArgumentException("Unreadable $what", e)
    }
}
