package com.menash.myself.feature.learning

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.feature.learning.data.LearningData
import com.menash.myself.feature.learning.data.LearningRepository
import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

private class FakeLearningRepository(data: LearningData) : LearningRepository {
    val state = MutableStateFlow(data)
    var fail = false
    override fun observe() = state
    override suspend fun save(lesson: Lesson) {
        if (fail) error("offline")
        state.update { old -> old.copy(lessons = old.lessons.filter { it.id != lesson.id } + lesson) }
    }
    override suspend fun delete(id: String) {
        if (fail) error("offline")
        state.update { old -> old.copy(lessons = old.lessons.filter { it.id != id }) }
    }
    override suspend fun saveSettings(settings: LearningSettings) {
        if (fail) error("offline")
        state.update { it.copy(settings = settings) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LearningViewModelTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val shared = "https://youtu.be/dQw4w9WgXcQ?si=abc"

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private var ids = 0
    private val published = mutableListOf<WidgetSnapshot>()
    private fun viewModel(repo: LearningRepository, title: String? = "איך לומדים") = LearningViewModel(
        repo, { title }, { today }, DefaultErrorReporter(), widget = { published += it },
        days = flowOf(today), millis = { 100L + ids }, newId = { "l${ids++}" },
    )

    private fun lesson(id: String, on: LocalDate = today, topic: String = "AI", note: String = "") =
        Lesson(id, "https://www.youtube.com/watch?v=abcdefghij$id", "abcdefghij$id", "t$id", on, topic, note, LessonSource.SELF, 1)

    @Test
    fun aSharedLinkOpensTheSheetWithTheTitleFilledIn() {
        val vm = viewModel(FakeLearningRepository(LearningData(ready = true)))
        vm.add(shared)
        val editor = vm.ui.value.editor!!
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", editor.draft.url)
        assertEquals("איך לומדים", editor.draft.title)
        assertFalse(editor.loadingTitle)
        assertEquals(today, editor.draft.watchedOn)
    }

    @Test
    fun aTitleTypedMeanwhileIsNeverOverwritten() {
        val gate = CompletableDeferred<String?>()
        val vm = LearningViewModel(
            FakeLearningRepository(LearningData(ready = true)), { gate.await() }, { today }, DefaultErrorReporter(), days = flowOf(today),
        )
        vm.add(shared)
        assertTrue(vm.ui.value.editor!!.loadingTitle)
        vm.update { it.copy(title = "שלי") }
        gate.complete("מהאינטרנט")
        assertEquals("שלי", vm.ui.value.editor!!.draft.title)
    }

    @Test
    fun savingWithoutANoteCountsAsWatched_andMovesToday() {
        val repo = FakeLearningRepository(LearningData(ready = true))
        val vm = viewModel(repo)
        vm.add(shared)
        vm.update { it.copy(topic = " AI ", source = LessonSource.INSTINCT) }
        vm.save()
        assertNull(vm.ui.value.editor)
        val saved = repo.state.value.lessons.single()
        assertTrue(saved.watchedOnly)
        assertEquals("AI", saved.topic)
        assertEquals(LessonSource.INSTINCT, saved.source)
        assertEquals(1, vm.ui.value.progress!!.count)
        assertEquals(1, vm.ui.value.learningDays)
        assertEquals(1, published.last().today(today))
    }

    @Test
    fun theSameVideoTwiceADayWarnsOnce_thenSaves() {
        val repo = FakeLearningRepository(LearningData(ready = true))
        val vm = viewModel(repo)
        vm.add(shared); vm.save()
        vm.add(shared); vm.save()
        assertTrue(vm.ui.value.editor!!.duplicateWarned)
        assertEquals(1, repo.state.value.lessons.size)
        vm.save()
        assertEquals(2, repo.state.value.lessons.size)
    }

    @Test
    fun aFailedSaveKeepsTheSheetAndTheSameId() {
        val repo = FakeLearningRepository(LearningData(ready = true)).apply { fail = true }
        val vm = viewModel(repo)
        vm.add(shared)
        val id = vm.ui.value.editor!!.draft.id
        vm.save()
        val editor = vm.ui.value.editor!!
        assertFalse(editor.saving)
        assertNotNull(editor.saveError)
        repo.fail = false
        vm.save()
        assertEquals(listOf(id), repo.state.value.lessons.map { it.id })
    }

    @Test
    fun noLinkIsRefused() {
        val vm = viewModel(FakeLearningRepository(LearningData(ready = true)))
        vm.add()
        vm.save()
        assertEquals(LessonError.NO_LINK, vm.ui.value.editor!!.error)
    }

    @Test
    fun editAndDelete() {
        val repo = FakeLearningRepository(LearningData(ready = true, lessons = listOf(lesson("a"))))
        val vm = viewModel(repo)
        vm.edit(repo.state.value.lessons.single())
        vm.update { it.copy(note = "דבר אחד") }
        vm.save()
        assertEquals("דבר אחד", repo.state.value.lessons.single().note)
        vm.edit(repo.state.value.lessons.single())
        vm.requestDelete(true)
        assertTrue(vm.ui.value.editor!!.confirmDelete)
        vm.delete()
        assertTrue(repo.state.value.lessons.isEmpty())
        assertNull(vm.ui.value.editor)
    }

    @Test
    fun searchAndTopicFilterNarrowTheLibrary_aSecondTapClearsTheTopic() {
        val repo = FakeLearningRepository(
            LearningData(ready = true, lessons = listOf(lesson("a", topic = "AI", note = "agents"), lesson("b", today.minusDays(1), topic = "ניהול"))),
        )
        val vm = viewModel(repo)
        assertEquals(2, vm.ui.value.results.size)
        vm.filter("ניהול")
        assertEquals(listOf("b"), vm.ui.value.results.map { it.id })
        vm.filter("ניהול")
        assertNull(vm.ui.value.topic)
        vm.search("agents")
        assertEquals(listOf("a"), vm.ui.value.results.map { it.id })
    }

    @Test
    fun settingsRefuseAMinimumAboveTheGoal_andSaveAValidPlan() {
        val repo = FakeLearningRepository(LearningData(ready = true))
        val vm = viewModel(repo)
        vm.editSettings()
        vm.updateSettings { it.copy(goal = "1", minimum = "2") }
        vm.saveSettings()
        assertTrue(vm.ui.value.settings!!.invalid)
        vm.updateSettings { it.copy(goal = "3", minimum = "1", ifThen = "אחרי הקפה") }
        vm.saveSettings()
        assertNull(vm.ui.value.settings)
        assertEquals(LearningSettings(3, 1, "אחרי הקפה"), repo.state.value.settings)
        assertEquals("אחרי הקפה", vm.ui.value.ifThen)
    }

    @Test
    fun nothingIsShownBeforeTheVideosAreRead() {
        val vm = viewModel(FakeLearningRepository(LearningData()))
        assertNull(vm.ui.value.progress)
        assertTrue(published.isEmpty())
    }

    @Test
    fun csvHoldsEveryVideo() {
        val vm = viewModel(FakeLearningRepository(LearningData(ready = true, lessons = listOf(lesson("a"), lesson("b")))))
        assertEquals(3, vm.csv().trim().lines().size)
    }
}
