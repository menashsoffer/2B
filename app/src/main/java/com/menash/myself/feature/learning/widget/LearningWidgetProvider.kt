package com.menash.myself.feature.learning.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.menash.myself.MainActivity
import com.menash.myself.R
import com.menash.myself.core.time.TodayProvider
import com.menash.myself.feature.learning.ShareLessonActivity
import com.menash.myself.feature.learning.WidgetSnapshot
import com.menash.myself.feature.learning.domain.LearningSettings

/**
 * "למידה היום" on the home screen: videos today against the goal, learning days in the last 30, and the
 * "if, then" plan. Tapping it opens the app on the learning tab; the plus opens the add sheet straight away.
 * It redraws when the app saves a video and every half hour, so it moves on to a new day by itself.
 */
class LearningWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val snapshot = LearningWidgetStore(context).read() ?: WidgetSnapshot(
            LearningSettings.DEFAULT_GOAL, LearningSettings.DEFAULT_MINIMUM, "", emptyMap(),
        )
        val views = render(context, snapshot)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    private fun render(context: Context, snapshot: WidgetSnapshot): RemoteViews {
        val today = TodayProvider.today()
        val count = snapshot.today(today)
        return RemoteViews(context.packageName, R.layout.widget_learning).apply {
            setTextViewText(R.id.widget_learning_today, context.getString(R.string.learning_widget_today, count, snapshot.goal))
            setProgressBar(R.id.widget_learning_bar, snapshot.goal.coerceAtLeast(1), count.coerceAtMost(snapshot.goal), false)
            setTextViewText(R.id.widget_learning_days, context.getString(R.string.learning_widget_days, snapshot.learningDays(today)))
            setTextViewText(R.id.widget_learning_if_then, snapshot.ifThen)
            setViewVisibility(R.id.widget_learning_if_then, if (snapshot.ifThen.isBlank()) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(R.id.widget_learning_root, pending(context, REQUEST_OPEN, openApp(context)))
            setOnClickPendingIntent(R.id.widget_learning_add, pending(context, REQUEST_ADD, Intent(context, ShareLessonActivity::class.java)))
        }
    }

    private fun openApp(context: Context) = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_ROUTE, ROUTE_LEARNING)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    private fun pending(context: Context, request: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(context, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        const val ROUTE_LEARNING = "learning"
        private const val REQUEST_OPEN = 41
        private const val REQUEST_ADD = 42
    }
}
