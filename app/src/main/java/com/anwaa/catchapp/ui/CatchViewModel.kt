package com.anwaa.catchapp.ui

import android.content.Context
import android.net.Uri
import android.text.format.DateFormat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anwaa.catchapp.ai.AiConfig
import com.anwaa.catchapp.ai.AiException
import com.anwaa.catchapp.ai.AiSettingsStore
import com.anwaa.catchapp.data.AttachmentKind
import com.anwaa.catchapp.data.CatchPrefs
import com.anwaa.catchapp.data.CatchRepository
import com.anwaa.catchapp.data.IncomingAttachment
import com.anwaa.catchapp.data.NoteEntity
import com.anwaa.catchapp.data.Recurrence
import com.anwaa.catchapp.data.SearchResults
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.data.TaskStatus
import com.anwaa.catchapp.reminders.DailyPromptScheduler
import com.anwaa.catchapp.util.CalendarGlance
import com.anwaa.catchapp.util.CalendarGlanceEvent
import com.anwaa.catchapp.util.QuietHours
import com.anwaa.catchapp.util.TimeUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CaptureDraft(
    val body: String,
    val source: String = "Catch",
    val incomingAttachments: List<IncomingAttachment> = emptyList(),
    val asTask: Boolean = false,
    val dueAt: Long? = null,
    val remindAt: Long? = null,
    val recurrence: String = Recurrence.NONE,
    val focusToday: Boolean = false,
    val taskTitle: String? = null,
)

data class TodayUiState(
    val focusTasks: List<TaskEntity> = emptyList(),
    val dueToday: List<TaskEntity> = emptyList(),
    val overdue: List<TaskEntity> = emptyList(),
    val resurfacedNote: NoteEntity? = null,
    val openTasks: List<TaskEntity> = emptyList(),
    val isLoaded: Boolean = false,
)

data class TaskEditorRequest(
    val task: TaskEntity? = null,
    val noteId: Long? = null,
    val defaultDueToday: Boolean = false,
    val defaultFocusToday: Boolean = false,
    val presetTitle: String = "",
    val presetNotes: String = "",
)

data class PreferencesUiState(
    val quietHoursEnabled: Boolean = true,
    val quietStartMinute: Int = 22 * 60,
    val quietEndMinute: Int = 7 * 60,
    val lastBackupAt: Long = 0L,
    val dailyBriefEnabled: Boolean = false,
    val dailyBriefMinute: Int = 8 * 60,
    val eveningPromptEnabled: Boolean = false,
    val eveningPromptMinute: Int = 21 * 60,
)

data class UiUndoRequest(
    val message: String,
    val actionLabel: String = "Undo",
    val onUndo: () -> Unit,
)

data class AiSettingsUiState(
    val enabled: Boolean = false,
    val autoProcess: Boolean = true,
    val baseUrl: String = AiConfig.DEFAULT_BASE_URL,
    val chatModel: String = AiConfig.DEFAULT_CHAT_MODEL,
    val transcriptionModel: String = AiConfig.DEFAULT_TRANSCRIBE_MODEL,
    val hasKey: Boolean = false,
) {
    val isReady: Boolean get() = enabled && hasKey
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CatchViewModel(
    private val repository: CatchRepository,
    private val prefs: CatchPrefs,
    private val aiSettings: AiSettingsStore,
    private val appContext: Context,
) : ViewModel() {

    val inbox: StateFlow<List<NoteEntity>> = repository.inbox
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = repository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTasks: StateFlow<List<TaskEntity>> = repository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allAttachments: StateFlow<List<com.anwaa.catchapp.data.AttachmentEntity>> = repository.allAttachments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val refreshTick = MutableStateFlow(0)

    val todayState: StateFlow<TodayUiState> = combine(
        repository.allTasks,
        repository.inbox,
        refreshTick,
    ) { tasks, notes, _ ->
        val zone = java.time.ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val todayKey = today.toString()
        val startToday = TimeUtils.startOfDay(today, zone)
        val startTomorrow = TimeUtils.startOfDay(today.plusDays(1), zone)
        val open = tasks.filter { it.status == TaskStatus.OPEN }

        val focus = open
            .filter { it.focusDate == todayKey && !it.waitingOn }
            .sortedWith(compareBy<TaskEntity> { it.dueAt ?: Long.MAX_VALUE }.thenBy { it.createdAt })
            .take(CatchRepository.MAX_FOCUS)

        val overdue = open
            .filter { it.focusDate != todayKey && it.dueAt != null && it.dueAt < startToday }
            .sortedBy { it.dueAt }

        val dueToday = open
            .filter {
                it.focusDate != todayKey &&
                    it.dueAt != null &&
                    it.dueAt >= startToday &&
                    it.dueAt < startTomorrow
            }
            .sortedBy { it.dueAt }

        val activeNotes = notes.filter { it.archivedAt == null }
        val openNoteIds = open.mapNotNull { it.noteId }.toSet()
        val olderNotes = activeNotes.filter { it.createdAt < startToday }
        val candidatePool = olderNotes.filter { it.id !in openNoteIds }.ifEmpty { olderNotes }
        val dismissed = prefs.dismissedResurfaceKey == todayKey
        val resurfaced = if (!dismissed && candidatePool.isNotEmpty()) {
            candidatePool[Math.floorMod(todayKey.hashCode(), candidatePool.size)]
        } else {
            null
        }

        TodayUiState(
            focusTasks = focus,
            dueToday = dueToday,
            overdue = overdue,
            resurfacedNote = resurfaced,
            openTasks = open.filter { !it.waitingOn },
            isLoaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<SearchResults> = _searchQuery
        .debounce(180)
        .flatMapLatest { query ->
            if (query.isBlank()) flowOf(SearchResults(emptyList(), emptyList()))
            else kotlinx.coroutines.flow.flow {
                emit(runCatching { repository.search(query) }.getOrElse { SearchResults(emptyList(), emptyList()) })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults(emptyList(), emptyList()))

    private val _taskEditor = MutableStateFlow<TaskEditorRequest?>(null)
    val taskEditor: StateFlow<TaskEditorRequest?> = _taskEditor.asStateFlow()

    private val _focusTask = MutableStateFlow<TaskEntity?>(null)
    val focusTask: StateFlow<TaskEntity?> = _focusTask.asStateFlow()

    private val _prefsState = MutableStateFlow(loadPrefs())
    val prefsState: StateFlow<PreferencesUiState> = _prefsState.asStateFlow()

    private val _aiSettingsState = MutableStateFlow(loadAiSettings())
    val aiSettingsState: StateFlow<AiSettingsUiState> = _aiSettingsState.asStateFlow()

    private val _resumeTick = MutableStateFlow(0)
    val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarGlanceEvent>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarGlanceEvent>> = _calendarEvents.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: MutableSharedFlow<String> = _messages

    private val _undoRequests = MutableSharedFlow<UiUndoRequest>(extraBufferCapacity = 4)
    val undoRequests: MutableSharedFlow<UiUndoRequest> = _undoRequests

    fun use24Hour(): Boolean = DateFormat.is24HourFormat(appContext)

    /** Preview exactly what the scheduler will do with a reminder inside quiet hours. */
    fun quietAdjusted(millis: Long): Long = QuietHours.adjust(
        remindAt = millis,
        enabled = prefs.quietHoursEnabled,
        startMinute = prefs.quietStartMinute,
        endMinute = prefs.quietEndMinute,
    )

    fun noteFlow(noteId: Long) = repository.observeNote(noteId)
    fun attachmentsFlow(noteId: Long) = repository.observeAttachments(noteId)
    fun tasksForNoteFlow(noteId: Long) = repository.observeTasksForNote(noteId)
    fun taskFlow(taskId: Long) = repository.observeTask(taskId)

    fun refreshToday() {
        refreshTick.update { it + 1 }
    }

    fun onAppResumed() {
        refreshToday()
        refreshCalendar()
        _prefsState.value = loadPrefs()
        _resumeTick.update { it + 1 }
    }

    fun refreshCalendar() {
        viewModelScope.launch {
            _calendarEvents.value = runCatching { CalendarGlance.todayEvents(appContext) }.getOrDefault(emptyList())
        }
    }

    fun saveCapture(draft: CaptureDraft) {
        viewModelScope.launch {
            runCatching {
                repository.captureNote(
                    body = draft.body,
                    source = draft.source,
                    title = draft.taskTitle,
                    incomingAttachments = draft.incomingAttachments,
                    asTask = draft.asTask,
                    dueAt = draft.dueAt,
                    remindAt = draft.remindAt,
                    recurrence = draft.recurrence,
                    focusToday = draft.focusToday,
                )
            }.onSuccess {
                _messages.tryEmit(if (draft.asTask) "Saved to notes and tasks." else "Saved to notes.")
                refreshToday()
            }.onFailure {
                _messages.tryEmit("Couldn't save that. Try again.")
            }
        }
    }

    fun openNewTask(
        noteId: Long? = null,
        defaultDueToday: Boolean = false,
        defaultFocusToday: Boolean = false,
        presetTitle: String = "",
        presetNotes: String = "",
    ) {
        _taskEditor.value = TaskEditorRequest(
            task = null,
            noteId = noteId,
            defaultDueToday = defaultDueToday,
            defaultFocusToday = defaultFocusToday,
            presetTitle = presetTitle,
            presetNotes = presetNotes,
        )
    }

    fun openTaskEditor(taskId: Long) {
        viewModelScope.launch {
            val task = repository.getTask(taskId)
            if (task == null) {
                _messages.tryEmit("That task is no longer here.")
            } else {
                _taskEditor.value = TaskEditorRequest(task = task)
            }
        }
    }

    fun dismissTaskEditor() {
        _taskEditor.value = null
    }

    fun startFocusSession(taskId: Long) {
        viewModelScope.launch {
            val task = repository.getTask(taskId)
            when {
                task == null -> _messages.tryEmit("That task is no longer here.")
                task.status == TaskStatus.DONE -> _messages.tryEmit("That one is already done.")
                task.waitingOn -> _messages.tryEmit("Waiting items don't have a start timer. Follow up when the date comes.")
                else -> {
                    _taskEditor.value = null
                    _focusTask.value = task
                }
            }
        }
    }

    fun dismissFocusSession() {
        _focusTask.value = null
    }

    fun saveTask(
        request: TaskEditorRequest,
        title: String,
        notes: String,
        dueAt: Long?,
        remindAt: Long?,
        recurrence: String,
        focusToday: Boolean,
        waitingOn: Boolean = false,
        waitingFor: String = "",
    ) {
        _taskEditor.value = null
        viewModelScope.launch {
            runCatching {
                val existing = request.task
                if (existing == null) {
                    repository.addTask(
                        noteId = request.noteId,
                        title = title,
                        notes = notes,
                        dueAt = dueAt,
                        remindAt = remindAt,
                        recurrence = recurrence,
                        focusToday = focusToday && !waitingOn,
                        waitingOn = waitingOn,
                        waitingFor = waitingFor,
                    )
                } else {
                    repository.updateTask(
                        existing.copy(
                            title = title,
                            notes = notes,
                            dueAt = dueAt,
                            remindAt = remindAt,
                            recurrence = recurrence,
                            waitingOn = waitingOn,
                            waitingFor = if (waitingOn) waitingFor else "",
                        )
                    )
                    val alreadyFocused = existing.focusDate == TimeUtils.todayKey()
                    if (waitingOn) {
                        if (alreadyFocused) repository.setFocusToday(existing.id, false)
                    } else if (focusToday && !alreadyFocused) {
                        val added = repository.setFocusToday(existing.id, true)
                        if (!added) _messages.tryEmit("Today already has three. Finish or swap one first.")
                    } else if (!focusToday && alreadyFocused) {
                        repository.setFocusToday(existing.id, false)
                    }
                }
                refreshToday()
            }.onSuccess {
                _messages.tryEmit(
                    when {
                        request.task == null && waitingOn -> "Waiting item added."
                        request.task == null -> "Task added."
                        waitingOn -> "Saved. It’s in Waiting on now."
                        else -> "Task saved."
                    }
                )
            }.onFailure {
                _messages.tryEmit("Couldn't save the task. Try again.")
            }
        }
    }

    fun deleteTask(taskId: Long) {
        _taskEditor.value = null
        viewModelScope.launch {
            runCatching { repository.deleteTask(taskId) }
                .onSuccess {
                    _messages.tryEmit("Task deleted.")
                    refreshToday()
                }
        }
    }

    fun completeTask(taskId: Long) {
        viewModelScope.launch {
            runCatching { repository.completeTask(taskId) }
                .onSuccess { undo ->
                    if (undo != null) {
                        _undoRequests.tryEmit(
                            UiUndoRequest(message = "Done. It's off your list.") {
                                viewModelScope.launch {
                                    runCatching { repository.undoCompleteTask(undo) }
                                    refreshToday()
                                    _messages.tryEmit("Back on your list.")
                                }
                            }
                        )
                    }
                    refreshToday()
                }
        }
    }

    fun postponeTask(taskId: Long, toWeekend: Boolean) {
        _taskEditor.value = null
        viewModelScope.launch {
            runCatching {
                if (toWeekend) repository.postponeToWeekend(taskId) else repository.postponeNotToday(taskId)
            }.onSuccess {
                _messages.tryEmit(if (toWeekend) "Moved to the weekend." else "Moved to tomorrow.")
                refreshToday()
            }.onFailure {
                _messages.tryEmit("Couldn't move that task. Try again.")
            }
        }
    }

    fun reopenTask(taskId: Long) {
        viewModelScope.launch {
            runCatching { repository.reopenTask(taskId) }
                .onSuccess {
                    _messages.tryEmit("Back on the list.")
                    refreshToday()
                }
        }
    }

    fun setFocusToday(taskId: Long, focused: Boolean) {
        viewModelScope.launch {
            val changed = repository.setFocusToday(taskId, focused)
            if (!changed) {
                _messages.tryEmit("Three is the most that fits today. Swap or finish one first.")
            }
            refreshToday()
        }
    }

    fun updateNote(noteId: Long, title: String, body: String) {
        viewModelScope.launch {
            runCatching { repository.updateNote(noteId, title, body) }
                .onSuccess {
                    _messages.tryEmit("Note saved.")
                    refreshToday()
                }
                .onFailure { _messages.tryEmit("Couldn't save the note. Try again.") }
        }
    }

    fun archiveNote(noteId: Long) {
        viewModelScope.launch {
            runCatching { repository.archiveNote(noteId) }
                .onSuccess {
                    _undoRequests.tryEmit(
                        UiUndoRequest(message = "Archived. It's still searchable.") {
                            viewModelScope.launch {
                                runCatching { repository.unarchiveNote(noteId) }
                                refreshToday()
                                _messages.tryEmit("Back in your inbox.")
                            }
                        }
                    )
                    refreshToday()
                }
        }
    }

    fun unarchiveNote(noteId: Long) {
        viewModelScope.launch {
            runCatching { repository.unarchiveNote(noteId) }
                .onSuccess {
                    _messages.tryEmit("Back in your inbox.")
                    refreshToday()
                }
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteNote(noteId) }
                .onSuccess {
                    _messages.tryEmit("Note deleted.")
                    refreshToday()
                }
        }
    }

    fun setSearchQuery(value: String) {
        _searchQuery.value = value
    }

    fun dismissResurface() {
        prefs.dismissedResurfaceKey = TimeUtils.todayKey()
        refreshToday()
    }

    fun loadExamples() {
        viewModelScope.launch {
            runCatching { repository.addExampleContent() }
                .onSuccess {
                    _messages.tryEmit("Example day added.")
                    refreshToday()
                }
                .onFailure { _messages.tryEmit("Couldn't add the examples.") }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            runCatching { repository.clearAllData() }
                .onSuccess {
                    _messages.tryEmit("Everything cleared.")
                    refreshToday()
                }
                .onFailure { _messages.tryEmit("Couldn't clear everything.") }
        }
    }

    fun importKeep(uri: Uri) {
        viewModelScope.launch {
            runCatching { repository.importKeep(uri) }
                .onSuccess { count ->
                    _messages.tryEmit("Imported $count notes from Google Keep.")
                    refreshToday()
                }
                .onFailure { error ->
                    _messages.tryEmit(error.message ?: "Couldn't import that Google Keep file.")
                }
        }
    }

    fun exportBackup(uri: Uri, passphrase: String? = null) {
        viewModelScope.launch {
            runCatching { repository.exportBackup(uri, passphrase) }
                .onSuccess { count ->
                    _messages.tryEmit("Backup saved · $count notes")
                    _prefsState.value = loadPrefs()
                }
                .onFailure { _messages.tryEmit("Backup failed. Try another folder.") }
        }
    }

    fun importBackup(uri: Uri, passphrase: String? = null) {
        viewModelScope.launch {
            runCatching { repository.importBackup(uri, passphrase) }
                .onSuccess { count ->
                    _messages.tryEmit("Backup restored · $count notes")
                    refreshToday()
                    _prefsState.value = loadPrefs()
                }
                .onFailure {
                    _messages.tryEmit(it.message ?: "That backup couldn't be restored.")
                }
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        prefs.quietHoursEnabled = enabled
        _prefsState.value = loadPrefs()
        viewModelScope.launch { repository.reapplyQuietHours() }
    }

    fun setQuietStart(minuteOfDay: Int) {
        prefs.quietStartMinute = minuteOfDay
        _prefsState.value = loadPrefs()
        viewModelScope.launch { repository.reapplyQuietHours() }
    }

    fun setQuietEnd(minuteOfDay: Int) {
        prefs.quietEndMinute = minuteOfDay
        _prefsState.value = loadPrefs()
        viewModelScope.launch { repository.reapplyQuietHours() }
    }

    fun setDailyBriefEnabled(enabled: Boolean) {
        prefs.dailyBriefEnabled = enabled
        _prefsState.value = loadPrefs()
        DailyPromptScheduler.rescheduleAll(appContext, prefs)
    }

    fun setDailyBriefMinute(minuteOfDay: Int) {
        prefs.dailyBriefMinute = minuteOfDay
        _prefsState.value = loadPrefs()
        DailyPromptScheduler.rescheduleAll(appContext, prefs)
    }

    fun setEveningPromptEnabled(enabled: Boolean) {
        prefs.eveningPromptEnabled = enabled
        _prefsState.value = loadPrefs()
        DailyPromptScheduler.rescheduleAll(appContext, prefs)
    }

    fun setEveningPromptMinute(minuteOfDay: Int) {
        prefs.eveningPromptMinute = minuteOfDay
        _prefsState.value = loadPrefs()
        DailyPromptScheduler.rescheduleAll(appContext, prefs)
    }

    fun saveAiSettings(
        enabled: Boolean,
        autoProcess: Boolean,
        baseUrl: String,
        chatModel: String,
        transcriptionModel: String,
        apiKeyInput: String?,
    ) {
        val cleanedBaseUrl = AiConfig.normalizeBaseUrl(baseUrl)
        val validUrl = cleanedBaseUrl.startsWith("http://") || cleanedBaseUrl.startsWith("https://")
        if (!validUrl) {
            _messages.tryEmit("That base URL doesn't look right.")
            return
        }
        aiSettings.save(
            enabled = enabled,
            autoProcess = autoProcess,
            baseUrl = cleanedBaseUrl,
            chatModel = chatModel,
            transcriptionModel = transcriptionModel,
            newApiKey = apiKeyInput?.takeIf { it.isNotBlank() },
        )
        val saved = aiSettings.load()
        _aiSettingsState.value = loadAiSettings()
        _messages.tryEmit(
            when {
                enabled && !saved.hasKey -> "Saved. Add an API key to turn the assistant on."
                enabled -> "Assistant is on. New captures can be tidied automatically."
                else -> "Assistant is off."
            }
        )
        refreshToday()
    }

    fun clearAiKey() {
        aiSettings.clearKey()
        _aiSettingsState.value = loadAiSettings()
        _messages.tryEmit("Key removed. Notes and reminders work as before.")
    }

    fun setNotePrivate(noteId: Long, isPrivate: Boolean) {
        viewModelScope.launch {
            runCatching { repository.setNotePrivate(noteId, isPrivate) }
                .onSuccess {
                    _messages.tryEmit(if (isPrivate) "Kept private. The assistant won’t read or transcribe it." else "Private is off. You can use the assistant on this note again.")
                    refreshToday()
                }
                .onFailure { _messages.tryEmit("Couldn't change that. Try again.") }
        }
    }

    fun queueAiProcessing(noteId: Long) {
        viewModelScope.launch {
            val note = repository.getNote(noteId)
            if (note?.isPrivate == true) {
                _messages.tryEmit("This note is private. Turn off Keep private first.")
                return@launch
            }
            if (repository.queueAiProcessing(noteId)) {
                _messages.tryEmit("Assistant is reading this note…")
                refreshToday()
            } else {
                _messages.tryEmit("Add an assistant key in Settings first.")
            }
        }
    }

    fun breakDownTask(
        title: String,
        notes: String,
        onResult: (List<String>?) -> Unit,
    ) {
        if (title.isBlank()) {
            _messages.tryEmit("Give the task a name first.")
            onResult(null)
            return
        }
        viewModelScope.launch {
            runCatching { repository.breakDownTask(title, notes) }
                .onSuccess { onResult(it) }
                .onFailure { error ->
                    _messages.tryEmit(
                        when (error) {
                            is AiException -> error.userMessage
                            else -> "The assistant couldn't break that down. Try again."
                        }
                    )
                    onResult(null)
                }
        }
    }

    private fun loadPrefs(): PreferencesUiState = PreferencesUiState(
        quietHoursEnabled = prefs.quietHoursEnabled,
        quietStartMinute = prefs.quietStartMinute,
        quietEndMinute = prefs.quietEndMinute,
        lastBackupAt = prefs.lastBackupAt,
        dailyBriefEnabled = prefs.dailyBriefEnabled,
        dailyBriefMinute = prefs.dailyBriefMinute,
        eveningPromptEnabled = prefs.eveningPromptEnabled,
        eveningPromptMinute = prefs.eveningPromptMinute,
    )

    private fun loadAiSettings(): AiSettingsUiState {
        val config = aiSettings.load()
        return AiSettingsUiState(
            enabled = config.enabled,
            autoProcess = config.autoProcess,
            baseUrl = config.baseUrl,
            chatModel = config.chatModel,
            transcriptionModel = config.transcriptionModel,
            hasKey = config.hasKey,
        )
    }

    companion object {
        fun factory(
            repository: CatchRepository,
            prefs: CatchPrefs,
            aiSettings: AiSettingsStore,
            context: Context,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CatchViewModel(repository, prefs, aiSettings, context.applicationContext) }
            }
    }
}
