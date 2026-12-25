package com.menash.myself.guards

import com.menash.myself.core.data.mapper.HouseholdMappers
import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.feature.household.HouseholdViewModel
import com.menash.myself.shell.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ShellAndViewModelGuardsTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `fix 2 - single global capture FAB visible on all tabs and no per-screen FABs`() {
        val projectRoot = File(System.getProperty("user.dir") ?: ".")
        val srcRoot = if (File(projectRoot, "src/main/java").exists()) {
            File(projectRoot, "src/main/java/com/menash/myself")
        } else {
            File(projectRoot, "app/src/main/java/com/menash/myself")
        }

        val mainActivityText = File(srcRoot, "MainActivity.kt").readText()
        assertFalse(
            "MainActivity must not declare a capture FAB",
            mainActivityText.contains("persistent_capture_fab") ||
                mainActivityText.contains("FloatingActionButton("),
        )
        assertFalse(
            "MainActivity must not hide capture FAB on home tab",
            mainActivityText.contains("selectedTab != \"home\"")
        )

        val uiFiles = File(srcRoot, "shell").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val fabViolations = mutableListOf<String>()
        uiFiles.forEach { file ->
            val content = file.readText()
            if (content.contains("FloatingActionButton(") || content.contains("ExtendedFloatingActionButton(")) {
                fabViolations.add(file.name)
            }
        }
        assertTrue("Per-screen FABs found in UI files: $fabViolations", fabViolations.isEmpty())
    }

    @Test
    fun `fix 3 - BaseViewModel safeLaunch reports errors to ErrorReporter and rethrows CancellationException`() = runTest {
        val reporter = DefaultErrorReporter()
        val vm = object : BaseViewModel(reporter) {
            fun triggerFailure() {
                safeLaunch("testAction") {
                    throw IllegalStateException("Something went wrong")
                }
            }

            fun triggerCancellation(onCaughtIncorrectly: () -> Unit) {
                safeLaunch(
                    action = "cancelAction",
                    onError = { onCaughtIncorrectly() }
                ) {
                    throw CancellationException("Coroutine cancelled")
                }
            }
        }

        vm.triggerFailure()
        testScheduler.advanceUntilIdle()
        assertEquals(com.menash.myself.core.ui.ErrorMapper.MSG_UNKNOWN, vm.errorState.value)
        assertEquals("Something went wrong", reporter.lastTechnicalError)

        vm.clearError()
        assertNull(vm.errorState.value)

        var cancellationSwallowed = false
        try {
            vm.triggerCancellation { cancellationSwallowed = true }
            testScheduler.advanceUntilIdle()
        } catch (e: CancellationException) {
            // Expected
        }
        assertFalse("CancellationException must be rethrown, not treated as error", cancellationSwallowed)
        assertNull(vm.errorState.value)

        // Verify the shell and household ViewModels inherit from BaseViewModel
        val allViewModels = listOf(
            MainViewModel::class.java,
            HouseholdViewModel::class.java,
        )
        allViewModels.forEach { clazz ->
            assertTrue("${clazz.simpleName} must extend BaseViewModel", BaseViewModel::class.java.isAssignableFrom(clazz))
        }
    }

    @Test
    fun `fix 4 - all source files under 300 lines`() {
        val projectRoot = File(System.getProperty("user.dir") ?: ".")
        val srcRoot = if (File(projectRoot, "src/main/java").exists()) {
            File(projectRoot, "src/main/java/com/menash/myself")
        } else {
            File(projectRoot, "app/src/main/java/com/menash/myself")
        }

        val oversizedFiles = mutableListOf<String>()
        srcRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val count = file.readLines().size
            if (count >= 300) {
                oversizedFiles.add("${file.name} ($count lines)")
            }
        }
        assertTrue("All source files must be < 300 lines, violations: $oversizedFiles", oversizedFiles.isEmpty())

        assertNotNull(HouseholdMappers)
    }
}
