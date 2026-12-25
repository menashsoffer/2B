package com.menash.myself.guards

import com.menash.myself.MyselfApp
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = MyselfApp::class)
class LayerBoundariesTest {

    @Test
    fun `fix 2 - MyselfApp Application owns AppContainer and HouseholdSession survives recreation`() {
        val app = ApplicationProvider.getApplicationContext<Application>() as MyselfApp
        val container1 = app.appContainer
        container1.householdSession.setHouseholdId("household-survives-rotation")

        // Simulate Activity recreation reading from Application again
        val appAfterRecreation = ApplicationProvider.getApplicationContext<Application>() as MyselfApp
        val container2 = appAfterRecreation.appContainer

        assertSame(container1, container2)
        assertEquals("household-survives-rotation", container2.householdSession.requireHouseholdId())
    }

    @Test
    fun `fix 4 and step 7 - zero data-layer or ModelMappers imports in feature and ui and files under 300 lines`() {
        val projectRoot = File(System.getProperty("user.dir") ?: ".")
        val srcRoot = if (File(projectRoot, "src/main/java").exists()) {
            File(projectRoot, "src/main/java/com/menash/myself")
        } else {
            File(projectRoot, "app/src/main/java/com/menash/myself")
        }

        val targetDirs = listOf(File(srcRoot, "feature"), File(srcRoot, "shell"))
        val violations = mutableListOf<String>()

        targetDirs.forEach { dir ->
            dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { ktFile ->
                val lines = ktFile.readLines()
                if (lines.size >= 300) {
                    violations.add("${ktFile.name} has ${lines.size} lines (must be < 300)")
                }
                lines.forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("import com.menash.myself.core.data.legacy.") ||
                        trimmed.contains("ModelMappers")
                    ) {
                        violations.add("${ktFile.name}:${idx + 1} forbidden reference: $trimmed")
                    }
                }
            }
        }

        assertTrue("Architectural violations found:\n${violations.joinToString("\n")}", violations.isEmpty())
    }
}
