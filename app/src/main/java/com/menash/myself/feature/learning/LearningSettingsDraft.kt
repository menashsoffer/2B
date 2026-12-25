package com.menash.myself.feature.learning

import com.menash.myself.feature.learning.data.LearningDocuments
import com.menash.myself.feature.learning.domain.LearningSettings

data class LearningSettingsDraft(val goal: String, val minimum: String, val ifThen: String)

data class LearningSettingsEditor(
    val draft: LearningSettingsDraft,
    val invalid: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
)

fun settingsDraftOf(settings: LearningSettings) =
    LearningSettingsDraft(settings.dailyGoal.toString(), settings.dailyMinimum.toString(), settings.ifThen)

/** Null when the numbers are not whole, not in 1..20, or the minimum is above the goal. */
fun buildSettings(draft: LearningSettingsDraft): LearningSettings? {
    val range = 1..LearningSettings.MAX_PER_DAY
    val goal = draft.goal.trim().toIntOrNull()?.takeIf { it in range } ?: return null
    val minimum = draft.minimum.trim().toIntOrNull()?.takeIf { it in range && it <= goal } ?: return null
    val ifThen = draft.ifThen.trim().takeIf { it.length <= LearningDocuments.MAX_TEXT } ?: return null
    return LearningSettings(goal, minimum, ifThen)
}
