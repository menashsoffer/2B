package com.menash.myself.feature.learning.data

import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import kotlinx.coroutines.flow.Flow

data class LearningData(
    val signedIn: Boolean = true,
    /** False until the signed-in person's videos were read. */
    val ready: Boolean = false,
    val lessons: List<Lesson> = emptyList(),
    val settings: LearningSettings = LearningSettings(),
)

/** The learning videos of one person. Private: the household never sees them. */
interface LearningRepository {
    fun observe(): Flow<LearningData>

    suspend fun save(lesson: Lesson)

    suspend fun delete(id: String)

    suspend fun saveSettings(settings: LearningSettings)
}

/** The title of a video from its address, or null when it cannot be read (offline, private video). */
fun interface VideoTitles {
    suspend fun title(url: String): String?
}
