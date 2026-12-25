package com.menash.myself.feature.learning.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.menash.myself.R
import com.menash.myself.core.time.TodayProvider
import com.menash.myself.feature.learning.WidgetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LearningWidgetTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val today: LocalDate = TodayProvider.today()

    @Test
    fun encode_decode_roundTrip_andSkipsBrokenParts() {
        val counts = mapOf(LocalDate.of(2026, 12, 25) to 2, LocalDate.of(2026, 12, 24) to 1)
        val text = LearningWidgetStore.encode(counts)
        assertEquals("2026-12-24=1;2026-12-25=2", text)
        assertEquals(counts, LearningWidgetStore.decode(text))
        assertEquals(mapOf(LocalDate.of(2026, 12, 25) to 2), LearningWidgetStore.decode("x;2026-13-01=1;2026-12-25=2;=;a=b"))
        assertEquals(emptyMap<LocalDate, Int>(), LearningWidgetStore.decode(""))
    }

    @Test
    fun store_isEmptyFirst_thenKeepsWhatWasPublished() {
        val store = LearningWidgetStore(context)
        assertNull(store.read())
        val snapshot = WidgetSnapshot(3, 1, "אחרי הקפה", mapOf(today to 2))
        store.publish(snapshot)
        assertEquals(snapshot, store.read())
        store.publish(snapshot)
        assertEquals(snapshot, store.read())
    }

    @Test
    fun publish_withPlacedWidget_sendsAnUpdate() {
        val manager = AppWidgetManager.getInstance(context)
        val id = shadowOf(manager).createWidget(LearningWidgetProvider::class.java, R.layout.widget_learning)
        val ids = manager.getAppWidgetIds(ComponentName(context, LearningWidgetProvider::class.java))
        assertTrue(id in ids)
        LearningWidgetStore(context).publish(WidgetSnapshot(2, 1, "", mapOf(today to 1)))
        val sent = shadowOf(context as android.app.Application).broadcastIntents
        assertTrue(sent.any { it.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE })
    }

    @Test
    fun widget_drawsTodayAgainstGoal_andHidesEmptyPlan() {
        val manager = AppWidgetManager.getInstance(context)
        val shadow = shadowOf(manager)
        val id = shadow.createWidget(LearningWidgetProvider::class.java, R.layout.widget_learning)
        LearningWidgetProvider().onUpdate(context, manager, intArrayOf(id))
        val empty = shadow.getViewFor(id)
        assertEquals(context.getString(R.string.learning_widget_today, 0, 2),
            empty.findViewById<TextView>(R.id.widget_learning_today).text.toString())
        assertEquals(android.view.View.GONE, empty.findViewById<TextView>(R.id.widget_learning_if_then).visibility)

        LearningWidgetStore(context).publish(
            WidgetSnapshot(2, 1, "אחרי הקפה", mapOf(today to 1, today.minusDays(1) to 2)),
        )
        LearningWidgetProvider().onUpdate(context, manager, intArrayOf(id))
        val view = shadow.getViewFor(id)
        assertEquals(context.getString(R.string.learning_widget_today, 1, 2),
            view.findViewById<TextView>(R.id.widget_learning_today).text.toString())
        assertEquals(context.getString(R.string.learning_widget_days, 2),
            view.findViewById<TextView>(R.id.widget_learning_days).text.toString())
        assertEquals("אחרי הקפה", view.findViewById<TextView>(R.id.widget_learning_if_then).text.toString())
        assertEquals(android.view.View.VISIBLE, view.findViewById<TextView>(R.id.widget_learning_if_then).visibility)
    }
}
