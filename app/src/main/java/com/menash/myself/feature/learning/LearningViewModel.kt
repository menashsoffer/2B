package com.menash.myself.feature.learning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.ui.BaseViewModel
import com.menash.myself.core.ui.ErrorMapper
import com.menash.myself.core.ui.UiEvent
import com.menash.myself.core.ui.UiEvents
import com.menash.myself.feature.learning.data.LearningData
import com.menash.myself.feature.learning.data.LearningRepository
import com.menash.myself.feature.learning.data.VideoTitles
import com.menash.myself.feature.learning.domain.DayProgress
import com.menash.myself.feature.learning.domain.LearningCsv
import com.menash.myself.feature.learning.domain.LearningProgress
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.TopicCount
import com.menash.myself.feature.learning.domain.YouTubeLink
import com.menash.myself.feature.money.dayChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.util.UUID

data class LessonEditor(
    val draft: LessonDraft,
    /** True when editing a saved video (it can then be deleted). */
    val existing: Boolean,
    val error: LessonError? = null,
    /** The same video is already saved that day; the next save goes through. */
    val duplicateWarned: Boolean = false,
    val loadingTitle: Boolean = false,
    val confirmDelete: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
)

data class LearningUi(
    val signedIn: Boolean = true,
    val ready: Boolean = false,
    val today: LocalDate = LocalDate.EPOCH,
    val progress: DayProgress? = null,
    val learningDays: Int = 0,
    /** Videos per day over the last 30 days, oldest first. */
    val window: List<Int> = emptyList(),
    val ifThen: String = "",
    val todayLessons: List<Lesson> = emptyList(),
    val topics: List<TopicCount> = emptyList(),
    val query: String = "",
    val topic: String? = null,
    /** The library: the search applied, newest first. */
    val results: List<Lesson> = emptyList(),
    val total: Int = 0,
    val editor: LessonEditor? = null,
    val settings: LearningSettingsEditor? = null,
)

/** "למידה": today's videos against the goal, the last 30 days, and every video by topic. */
class LearningViewModel(
    private val learning: LearningRepository,
    private val titles: VideoTitles,
    private val today: () -> LocalDate,
    errorReporter: ErrorReporter,
    private val events: UiEvents? = null,
    private val widget: LearningWidgetSink = LearningWidgetSink {},
    days: Flow<LocalDate> = dayChanges(today),
    private val millis: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : BaseViewModel(errorReporter) {

    private val editor = MutableStateFlow<LessonEditor?>(null)
    private val settings = MutableStateFlow<LearningSettingsEditor?>(null)
    private val search = MutableStateFlow(Search())
    private val data: StateFlow<LearningData> = learning.observe().stateIn(viewModelScope, SharingStarted.Eagerly, LearningData())

    private data class Search(val query: String = "", val topic: String? = null)

    init {
        combine(data, days) { data, day -> data to day }
            .onEach { (data, day) -> if (data.ready) widget.publish(WidgetSnapshot.of(data, day)) }
            .launchIn(viewModelScope)
    }

    val ui: StateFlow<LearningUi> = combine(data, days, search, editor, settings) { data, day, search, editor, settings ->
        LearningUi(
            signedIn = data.signedIn,
            ready = data.ready,
            today = day,
            progress = if (data.ready) LearningProgress.day(data.lessons, day, data.settings) else null,
            learningDays = LearningProgress.learningDays(data.lessons, day, data.settings),
            window = LearningProgress.window(data.lessons, day),
            ifThen = data.settings.ifThen,
            todayLessons = data.lessons.filter { it.watchedOn == day }.sortedBy { it.createdAt },
            topics = LearningProgress.topics(data.lessons),
            query = search.query,
            topic = search.topic,
            results = LearningProgress.search(data.lessons, search.query, search.topic),
            total = data.lessons.size,
            editor = editor,
            settings = settings,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LearningUi())

    /** Opens the sheet for a new video; [shared] is the text another app shared (YouTube sends the link). */
    fun add(shared: String? = null) {
        val link = YouTubeLink.parse(shared)
        val draft = draftOf(newId(), link, today(), millis())
        editor.value = LessonEditor(draft, existing = false)
        if (draft.url.isNotEmpty() && draft.title.isBlank()) fetchTitle(draft.url)
    }

    fun edit(lesson: Lesson) {
        editor.value = LessonEditor(draftOf(lesson), existing = true)
    }

    fun update(transform: (LessonDraft) -> LessonDraft) {
        editor.update { current ->
            if (current == null || current.saving) return@update current
            val next = transform(current.draft)
            current.copy(draft = next, error = null, duplicateWarned = current.duplicateWarned && next.url == current.draft.url)
        }
    }

    /** Reads the title when a link is pasted into an empty title. */
    fun linkEntered() {
        val draft = editor.value?.draft ?: return
        val link = YouTubeLink.parse(draft.url) ?: return
        if (draft.title.isBlank()) fetchTitle(YouTubeLink.canonical(link))
    }

    fun save() {
        val current = editor.value?.takeUnless { it.saving } ?: return
        when (val result = buildLesson(current.draft, today())) {
            is LessonResult.Invalid -> editor.value = current.copy(error = result.error)
            is LessonResult.Valid -> submit(current, result.lesson)
        }
    }

    fun requestDelete(confirm: Boolean) {
        editor.update { if (it == null || it.saving || !it.existing) it else it.copy(confirmDelete = confirm) }
    }

    fun delete() {
        val current = editor.value?.takeUnless { it.saving || !it.existing } ?: return
        editor.value = current.copy(saving = true, confirmDelete = false, saveError = null)
        safeLaunch("deleteLesson", onError = { error ->
            editor.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            send(deleted = true) { learning.delete(current.draft.id) }
            editor.value = null
        }
    }

    fun dismiss() {
        if (editor.value?.saving != true) editor.value = null
    }

    fun search(query: String) = search.update { it.copy(query = query) }

    fun filter(topic: String?) = search.update { it.copy(topic = topic.takeIf { name -> name != it.topic }) }

    fun editSettings() {
        if (data.value.ready) settings.value = LearningSettingsEditor(settingsDraftOf(data.value.settings))
    }

    fun updateSettings(transform: (LearningSettingsDraft) -> LearningSettingsDraft) {
        settings.update { if (it == null || it.saving) it else it.copy(draft = transform(it.draft), invalid = false) }
    }

    fun saveSettings() {
        val current = settings.value?.takeUnless { it.saving } ?: return
        val built = buildSettings(current.draft) ?: run {
            settings.value = current.copy(invalid = true)
            return
        }
        settings.value = current.copy(saving = true, saveError = null)
        safeLaunch("saveLearningSettings", onError = { error ->
            settings.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            send { learning.saveSettings(built) }
            settings.value = null
        }
    }

    fun dismissSettings() {
        if (settings.value?.saving != true) settings.value = null
    }

    /** Every video as CSV, for analysis outside the app. */
    fun csv(): String = LearningCsv.export(data.value.lessons)

    private fun submit(current: LessonEditor, lesson: Lesson) {
        val saved = data.value.lessons.firstOrNull { it.id == lesson.id }
        if (saved == lesson) {
            editor.value = null
            return
        }
        val twin = LearningProgress.sameVideoSameDay(data.value.lessons, lesson.url, lesson.videoId, lesson.watchedOn, lesson.id)
        if (twin != null && !current.duplicateWarned) {
            editor.value = current.copy(duplicateWarned = true)
            return
        }
        editor.value = current.copy(saving = true, saveError = null)
        safeLaunch("saveLesson", onError = { error ->
            editor.update { it?.copy(saving = false, saveError = ErrorMapper.toFriendlyMessage(error)) }
        }, reportError = false) {
            send { learning.save(lesson) }
            editor.value = null
        }
    }

    private fun fetchTitle(url: String) {
        editor.update { it?.copy(loadingTitle = true) }
        safeLaunch("videoTitle", onError = { editor.update { it?.copy(loadingTitle = false) } }, reportError = false) {
            val title = titles.title(url)
            editor.update { current ->
                when {
                    current == null -> null
                    title != null && current.draft.title.isBlank() && current.draft.url == url ->
                        current.copy(draft = current.draft.copy(title = title), loadingTitle = false)
                    else -> current.copy(loadingTitle = false)
                }
            }
        }
    }

    /** Offline the write waits on the device, so the screen does not wait for the server. */
    private suspend fun send(deleted: Boolean = false, block: suspend () -> Unit) {
        val acknowledged = withTimeoutOrNull(ACK_TIMEOUT_MS) { block(); true } == true
        events?.send(if (!acknowledged) UiEvent.SavedOffline else if (deleted) UiEvent.DELETED else UiEvent.MONEY_SAVED)
    }

    companion object {
        private const val ACK_TIMEOUT_MS = 3_000L

        fun factory(
            learning: LearningRepository,
            titles: VideoTitles,
            today: () -> LocalDate,
            errorReporter: ErrorReporter,
            events: UiEvents? = null,
            widget: LearningWidgetSink = LearningWidgetSink {},
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                LearningViewModel(learning, titles, today, errorReporter, events, widget) as T
        }
    }
}
