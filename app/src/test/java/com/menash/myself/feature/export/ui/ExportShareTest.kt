package com.menash.myself.feature.export.ui

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.menash.myself.MyselfApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = MyselfApp::class)
class ExportShareTest {

    private val context = ApplicationProvider.getApplicationContext<MyselfApp>()
    private val bytes = byteArrayOf(1, 2, 3, 4)

    @Test
    fun write_keepsOnlyTheNewWorkbookNamedForToday() = runBlocking {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        File(dir, "2B-2026-12-01.xlsx").writeBytes(byteArrayOf(9))
        File(dir, "2B-2026-12-25.xlsx.part").writeBytes(byteArrayOf(8))
        assertTrue(writeExportWorkbook(context, "2B-2026-12-25.xlsx", bytes))
        val names = dir.listFiles()?.map { it.name }?.sorted().orEmpty()
        assertEquals(listOf("2B-2026-12-25.xlsx"), names)
        assertEquals(bytes.toList(), File(dir, "2B-2026-12-25.xlsx").readBytes().toList())
    }

    @Test
    fun share_usesTheSpreadsheetMimeType() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        assertTrue(runBlocking { shareExport(activity, "2B-2026-12-25.xlsx", bytes) })
        val chooser = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals(EXPORT_MIME, send?.type)
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", send?.type)
    }

    @Test
    fun failedWrite_leavesNoPartialWorkbook() = runBlocking {
        File(context.cacheDir, "exports").writeText("not a folder")
        assertFalse(writeExportWorkbook(context, "2B-2026-12-25.xlsx", bytes))
        val leftovers = context.cacheDir.walkTopDown().filter { it.isFile && it.extension == "xlsx" }.toList()
        assertTrue(leftovers.isEmpty())
        assertFalse(File(context.cacheDir, "exports/2B-2026-12-25.xlsx").exists())
    }
}
