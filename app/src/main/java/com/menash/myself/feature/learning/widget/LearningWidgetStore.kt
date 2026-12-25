package com.menash.myself.feature.learning.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.menash.myself.feature.learning.LearningWidgetSink
import com.menash.myself.feature.learning.WidgetSnapshot
import java.time.LocalDate

/**
 * Keeps the widget's numbers on the phone (no network, no sign-in needed to draw it) and redraws the widget
 * whenever they change. Only counts per day and the plan are kept: no titles, links or notes.
 */
class LearningWidgetStore(private val context: Context) : LearningWidgetSink {
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun publish(snapshot: WidgetSnapshot) {
        if (read() == snapshot) return
        prefs.edit()
            .putInt(KEY_GOAL, snapshot.goal)
            .putInt(KEY_MINIMUM, snapshot.minimum)
            .putString(KEY_IF_THEN, snapshot.ifThen)
            .putString(KEY_COUNTS, encode(snapshot.counts))
            .apply()
        refresh(context)
    }

    fun read(): WidgetSnapshot? {
        val prefs = prefs
        if (!prefs.contains(KEY_GOAL)) return null
        return WidgetSnapshot(
            goal = prefs.getInt(KEY_GOAL, 2),
            minimum = prefs.getInt(KEY_MINIMUM, 1),
            ifThen = prefs.getString(KEY_IF_THEN, "").orEmpty(),
            counts = decode(prefs.getString(KEY_COUNTS, "").orEmpty()),
        )
    }

    companion object {
        private const val PREFS = "learning_widget"
        private const val KEY_GOAL = "goal"
        private const val KEY_MINIMUM = "minimum"
        private const val KEY_IF_THEN = "ifThen"
        private const val KEY_COUNTS = "counts"

        /** "2026-12-25=2;2026-12-24=1" */
        fun encode(counts: Map<LocalDate, Int>): String =
            counts.entries.sortedBy { it.key }.joinToString(";") { (day, count) -> "$day=$count" }

        fun decode(text: String): Map<LocalDate, Int> = text.split(';').mapNotNull { part ->
            val (day, count) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            runCatching { LocalDate.parse(day) to count.toInt() }.getOrNull()
        }.toMap()

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, LearningWidgetProvider::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, LearningWidgetProvider::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
