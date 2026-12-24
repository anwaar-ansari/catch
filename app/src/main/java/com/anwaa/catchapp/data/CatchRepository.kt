package com.anwaa.catchapp.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.room.withTransaction
import com.anwaa.catchapp.ai.AiClient
import com.anwaa.catchapp.ai.AiConfig
import com.anwaa.catchapp.ai.AiException
import com.anwaa.catchapp.ai.AiSettingsStore
import com.anwaa.catchapp.ai.AiTaskCandidate
import com.anwaa.catchapp.ai.AiWorkScheduler
import com.anwaa.catchapp.ai.OcrScheduler
import com.anwaa.catchapp.reminders.Notifications
import com.anwaa.catchapp.reminders.ReminderScheduler
import com.anwaa.catchapp.util.QuietHours
import com.anwaa.catchapp.util.SearchQuery
import com.anwaa.catchapp.util.TimeUtils
import com.anwaa.catchapp.util.TitleUtils
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class CatchRepository(
    private val context: Context,
    private val db: CatchDatabase,
    val prefs: CatchPrefs,
    private val aiSettings: AiSettingsStore,
    private val aiClient: AiClient,
) {
    private val noteDao = db.noteDao()
    private val taskDao = db.taskDao()
    private val attachmentDao = db.attachmentDao()

    val inbox: Flow<List<NoteEntity>> = noteDao.observeInbox()
    val allNotes: Flow<List<NoteEntity>> = noteDao.observeAll()
    val allTasks: Flow<List<TaskEntity>> = taskDao.observeAll()
    val openTasks: Flow<List<TaskEntity>> = taskDao.observeOpen()
    val allAttachments: Flow<List<AttachmentEntity>> = attachmentDao.observeAll()

    fun observeNote(id: Long): Flow<NoteEntity?> = noteDao.observeNote(id)
    fun observeAttachments(noteId: Long): Flow<List<AttachmentEntity>> = attachmentDao.observeForNote(noteId)
    fun observeTasksForNote(noteId: Long): Flow<List<TaskEntity>> = taskDao.observeForNote(noteId)
    fun observeTask(id: Long): Flow<TaskEntity?> = taskDao.observeTask(id)

    suspend fun getNote(id: Long): NoteEntity? = noteDao.getById(id)
    suspend fun getTask(id: Long): TaskEntity? = taskDao.getById(id)
    suspend fun getActiveNotes(): List<NoteEntity> = noteDao.getActive()
    suspend fun getTodayFocusTasks(limit: Int = CatchRepository.MAX_FOCUS): List<TaskEntity> =
        taskDao.getFocusTasks(TimeUtils.todayKey(), limit)

    suspend fun captureNote(
        body: String,
        source: String = "Catch",
        title: String? = null,
        incomingAttachments: List<IncomingAttachment> = emptyList(),
        asTask: Boolean = false,
        dueAt: Long? = null,
        remindAt: Long? = null,
        recurrence: String = Recurrence.NONE,
        focusToday: Boolean = false,
    ): Long {
        val stored = incomingAttachments.mapNotNull { AttachmentStore.copyFromUri(context, it) }
        val trimmed = body.trim()
        val fallback = when (stored.firstOrNull()?.kind) {
            AttachmentKind.AUDIO -> "Voice note"
            AttachmentKind.IMAGE -> "Photo"
            else -> stored.firstOrNull()?.displayName ?: "Untitled note"
        }
        val finalTitle = title?.trim()?.takeIf { it.isNotBlank() }
            ?: TitleUtils.deriveTitle(trimmed, fallback)
        val now = System.currentTimeMillis()
        val adjustedRemind = adjustReminder(remindAt, now)
        val aiConfig = aiSettings.load()
        val hasAudio = stored.any { it.kind == AttachmentKind.AUDIO }
        val hasImage = stored.any { it.kind == AttachmentKind.IMAGE }
        // Photo notes wait for on-device OCR first; the OCR worker queues the AI pass afterwards.
        val autoAi = aiConfig.isUsable && aiConfig.autoProcess && !hasImage && (trimmed.isNotBlank() || hasAudio)
        var createdTask: TaskEntity? = null

        val noteId = db.withTransaction {
            val id = noteDao.insert(
                NoteEntity(
                    title = finalTitle,
                    body = trimmed,
                    source = source,
                    createdAt = now,
                    updatedAt = now,
                    aiStatus = if (autoAi) AiStatus.PENDING else AiStatus.NONE,
                )
            )
            stored.forEach { attachment ->
                attachmentDao.insert(
                    AttachmentEntity(
                        noteId = id,
                        kind = attachment.kind,
                        displayName = attachment.displayName,
                        mimeType = attachment.mimeType,
                        localPath = attachment.localPath,
                        sizeBytes = attachment.sizeBytes,
                        createdAt = now,
                    )
                )
            }
            if (asTask) {
                val taskTitle = if (trimmed.isNotBlank()) TitleUtils.deriveTitle(trimmed, finalTitle) else finalTitle
                val focus = if (focusToday && taskDao.countFocus(TimeUtils.todayKey()) < MAX_FOCUS) {
                    TimeUtils.todayKey()
                } else {
                    null
                }
                val task = TaskEntity(
                    noteId = id,
                    title = taskTitle,
                    notes = if (taskTitle == trimmed) "" else trimmed,
                    dueAt = dueAt,
                    remindAt = adjustedRemind,
                    recurrence = recurrence.takeIf { it in Recurrence.all } ?: Recurrence.NONE,
                    focusDate = focus,
                    createdAt = now,
                    updatedAt = now,
                )
                val taskId = taskDao.insert(task)
                createdTask = task.copy(id = taskId)
            }
            id
        }
        createdTask?.let { syncReminder(it) }
        if (autoAi) AiWorkScheduler.enqueue(context, noteId)
        if (hasImage) OcrScheduler.enqueue(context, noteId)
        return noteId
    }

    suspend fun updateNote(noteId: Long, title: String, body: String) {
        val existing = noteDao.getById(noteId) ?: return
        val cleanTitle = title.trim().takeIf { it.isNotBlank() }
            ?: TitleUtils.deriveTitle(body, existing.title.ifBlank { "Untitled note" })
        noteDao.update(
            existing.copy(
                title = cleanTitle,
                body = body.trim(),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun archiveNote(noteId: Long) {
        noteDao.archive(noteId, System.currentTimeMillis())
    }

    suspend fun unarchiveNote(noteId: Long) {
        noteDao.unarchive(noteId, System.currentTimeMillis())
    }

    suspend fun deleteNote(noteId: Long) {
        AiWorkScheduler.cancel(context, noteId)
        OcrScheduler.cancel(context, noteId)
        val attachments = attachmentDao.getForNote(noteId)
        db.withTransaction {
            noteDao.delete(noteId)
        }
        attachments.forEach { AttachmentStore.delete(context, it.localPath) }
    }

    suspend fun addTask(
        noteId: Long? = null,
        title: String,
        notes: String = "",
        dueAt: Long? = null,
        remindAt: Long? = null,
        recurrence: String = Recurrence.NONE,
        focusToday: Boolean = false,
        waitingOn: Boolean = false,
        waitingFor: String = "",
    ): Long {
        val now = System.currentTimeMillis()
        val adjustedRemind = adjustReminder(remindAt, now)
        val cleanTitle = title.trim().ifBlank { "New task" }
        val focus = if (!waitingOn && focusToday && taskDao.countFocus(TimeUtils.todayKey()) < MAX_FOCUS) {
            TimeUtils.todayKey()
        } else {
            null
        }
        val task = TaskEntity(
            noteId = noteId,
            title = cleanTitle,
            notes = notes.trim(),
            dueAt = dueAt,
            remindAt = adjustedRemind,
            recurrence = recurrence.takeIf { it in Recurrence.all } ?: Recurrence.NONE,
            focusDate = focus,
            waitingOn = waitingOn,
            waitingFor = if (waitingOn) waitingFor.trim().take(80) else "",
            createdAt = now,
            updatedAt = now,
        )
        val id = taskDao.insert(task)
        syncReminder(task.copy(id = id))
        return id
    }

    suspend fun updateTask(task: TaskEntity): TaskEntity {
        val now = System.currentTimeMillis()
        val adjusted = task.copy(
            title = task.title.trim().ifBlank { "New task" },
            notes = task.notes.trim(),
            remindAt = adjustReminder(task.remindAt, now),
            recurrence = task.recurrence.takeIf { it in Recurrence.all } ?: Recurrence.NONE,
            focusDate = if (task.waitingOn) null else task.focusDate,
            waitingFor = if (task.waitingOn) task.waitingFor.trim().take(80) else "",
            updatedAt = now,
        )
        taskDao.update(adjusted)
        syncReminder(adjusted)
        return adjusted
    }

    suspend fun completeTask(taskId: Long): CompletionUndo? {
        val task = taskDao.getById(taskId) ?: return null
        if (task.status == TaskStatus.DONE) return null
        val now = System.currentTimeMillis()
        var nextTask: TaskEntity? = null
        db.withTransaction {
            taskDao.update(
                task.copy(
                    status = TaskStatus.DONE,
                    completedAt = now,
                    updatedAt = now,
                    focusDate = null,
                )
            )
            if (task.recurrence != Recurrence.NONE) {
                val (nextDue, nextRemindRaw) = TimeUtils.nextOccurrence(task)
                if (nextDue != null || nextRemindRaw != null) {
                    val nextRemind = adjustReminder(nextRemindRaw, now)
                    val copy = task.copy(
                        id = 0,
                        status = TaskStatus.OPEN,
                        dueAt = nextDue,
                        remindAt = nextRemind,
                        focusDate = null,
                        createdAt = now,
                        updatedAt = now,
                        completedAt = null,
                    )
                    val newId = taskDao.insert(copy)
                    nextTask = copy.copy(id = newId)
                }
            }
        }
        ReminderScheduler.cancel(context, taskId)
        Notifications.cancel(context, taskId)
        nextTask?.let { syncReminder(it) }
        return CompletionUndo(completedTask = task, nextTaskId = nextTask?.id)
    }

    suspend fun undoCompleteTask(undo: CompletionUndo) {
        undo.nextTaskId?.let { nextId ->
            ReminderScheduler.cancel(context, nextId)
            Notifications.cancel(context, nextId)
            taskDao.delete(nextId)
        }
        val current = taskDao.getById(undo.completedTask.id) ?: return
        val today = TimeUtils.todayKey()
        val restoreFocus = if (
            !undo.completedTask.waitingOn &&
            undo.completedTask.focusDate == today &&
            taskDao.countFocus(today) < MAX_FOCUS
        ) {
            today
        } else {
            null
        }
        val restored = current.copy(
            status = TaskStatus.OPEN,
            completedAt = null,
            focusDate = restoreFocus,
            updatedAt = System.currentTimeMillis(),
        )
        taskDao.update(restored)
        syncReminder(restored)
    }

    suspend fun postponeNotToday(taskId: Long) {
        val task = taskDao.getById(taskId) ?: return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val tomorrow = today.plusDays(1)
        val due = task.dueAt
        val newDue = when {
            due == null -> TimeUtils.at(tomorrow, 9, 0, zone)
            !TimeUtils.localDate(due, zone).isAfter(today) -> {
                val time = TimeUtils.localTime(due, zone)
                TimeUtils.at(tomorrow, time.hour, time.minute, zone)
            }
            else -> due
        }
        val remind = task.remindAt
        val newRemind = if (remind != null && !TimeUtils.localDate(remind, zone).isAfter(today)) {
            val time = TimeUtils.localTime(remind, zone)
            adjustReminder(TimeUtils.at(tomorrow, time.hour, time.minute, zone), now)
        } else {
            remind
        }
        val updated = task.copy(dueAt = newDue, remindAt = newRemind, focusDate = null, updatedAt = now)
        taskDao.update(updated)
        syncReminder(updated)
    }

    suspend fun postponeToWeekend(taskId: Long) {
        val task = taskDao.getById(taskId) ?: return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val weekendDate = when (today.dayOfWeek) {
            java.time.DayOfWeek.SATURDAY, java.time.DayOfWeek.SUNDAY -> today
            else -> today.plusDays((java.time.DayOfWeek.SATURDAY.value - today.dayOfWeek.value).toLong())
        }
        val dueAt = TimeUtils.at(weekendDate, 9, 0, zone)
        val remindAt = if (task.remindAt != null) {
            val anchor = if (weekendDate == today) TimeUtils.nextDefaultReminder(today, now, zone) else dueAt
            adjustReminder(anchor, now)
        } else {
            null
        }
        val updated = task.copy(dueAt = dueAt, remindAt = remindAt, focusDate = null, updatedAt = now)
        taskDao.update(updated)
        syncReminder(updated)
    }

    suspend fun reopenTask(taskId: Long) {
        val task = taskDao.getById(taskId) ?: return
        val updated = task.copy(
            status = TaskStatus.OPEN,
            completedAt = null,
            updatedAt = System.currentTimeMillis(),
        )
        taskDao.update(updated)
        syncReminder(updated)
    }

    suspend fun deleteTask(taskId: Long) {
        ReminderScheduler.cancel(context, taskId)
        Notifications.cancel(context, taskId)
        taskDao.delete(taskId)
    }

    suspend fun snoozeTask(taskId: Long, newRemindAt: Long) {
        val task = taskDao.getById(taskId) ?: return
        val now = System.currentTimeMillis()
        val updated = task.copy(
            remindAt = adjustReminder(newRemindAt, now),
            updatedAt = now,
        )
        taskDao.update(updated)
        syncReminder(updated)
    }

    suspend fun moveTaskToTomorrow(taskId: Long) {
        val task = taskDao.getById(taskId) ?: return
        val now = System.currentTimeMillis()
        val tomorrow = LocalDate.now().plusDays(1)
        val morning = TimeUtils.at(tomorrow, 9, 0)
        val updated = task.copy(
            dueAt = morning,
            remindAt = adjustReminder(morning, now),
            focusDate = null,
            updatedAt = now,
        )
        taskDao.update(updated)
        syncReminder(updated)
    }

    suspend fun markReminderFired(taskId: Long) {
        val task = taskDao.getById(taskId) ?: return
        taskDao.update(task.copy(remindAt = null, updatedAt = System.currentTimeMillis()))
    }

    /** Returns false when today already has three chosen tasks. */
    suspend fun setFocusToday(taskId: Long, focused: Boolean): Boolean {
        val task = taskDao.getById(taskId) ?: return false
        if (task.waitingOn) return false
        val today = TimeUtils.todayKey()
        if (focused && task.focusDate != today) {
            if (taskDao.countFocus(today) >= MAX_FOCUS) return false
        }
        taskDao.update(
            task.copy(
                focusDate = if (focused) today else null,
                updatedAt = System.currentTimeMillis(),
            )
        )
        return true
    }

    suspend fun search(rawQuery: String): SearchResults {
        val cleaned = rawQuery.trim()
        if (cleaned.isBlank()) return SearchResults(emptyList(), emptyList())
        val fts = SearchQuery.toFtsQuery(cleaned)
        val ftsNotes = if (fts != null) runCatching { noteDao.search(fts) }.getOrDefault(emptyList()) else emptyList()
        val like = SearchQuery.cleanLike(cleaned)
        val derivedNotes = if (like.isNotBlank()) {
            runCatching { noteDao.searchDerived(like) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val notes = (ftsNotes + derivedNotes).distinctBy { it.id }.sortedByDescending { it.createdAt }
        val tasks = if (like.isNotBlank()) taskDao.search(like) else emptyList()
        return SearchResults(notes = notes, tasks = tasks)
    }

    suspend fun setNotePrivate(noteId: Long, isPrivate: Boolean) {
        val existing = noteDao.getById(noteId) ?: return
        val now = System.currentTimeMillis()
        if (isPrivate) {
            AiWorkScheduler.cancel(context, noteId)
            OcrScheduler.cancel(context, noteId)
            val wasWorking = existing.aiStatus == AiStatus.PENDING || existing.aiStatus == AiStatus.PROCESSING
            noteDao.update(
                existing.copy(
                    isPrivate = true,
                    aiStatus = if (wasWorking) AiStatus.NONE else existing.aiStatus,
                    aiError = if (wasWorking) null else existing.aiError,
                    updatedAt = now,
                )
            )
        } else {
            noteDao.update(existing.copy(isPrivate = false, updatedAt = now))
        }
    }

    suspend fun queueAiProcessing(noteId: Long): Boolean {
        val config = aiSettings.load()
        if (!config.isUsable) return false
        val note = noteDao.getById(noteId) ?: return false
        if (note.isPrivate) return false
        noteDao.updateAiStatus(noteId, AiStatus.PENDING, null, System.currentTimeMillis())
        AiWorkScheduler.enqueue(context, noteId, replace = true)
        return true
    }

    /**
     * Runs one note through transcription (when audio is present), tidy-up, and
     * explicit-commitment extraction. Raw text and audio are never overwritten.
     */
    suspend fun processNote(noteId: Long) {
        val config = aiSettings.load()
        val note = noteDao.getById(noteId) ?: return
        if (note.isPrivate) {
            noteDao.updateAiStatus(noteId, AiStatus.NONE, null, System.currentTimeMillis())
            return
        }
        if (!config.isUsable) {
            noteDao.updateAiStatus(
                noteId,
                if (note.aiStatus == AiStatus.PENDING) AiStatus.NONE else AiStatus.FAILED,
                "Add an assistant key in Settings first.",
                System.currentTimeMillis(),
            )
            return
        }
        noteDao.updateAiStatus(noteId, AiStatus.PROCESSING, null, System.currentTimeMillis())
        try {
            var workingNote = noteDao.getById(noteId) ?: note
            val allAttachments = attachmentDao.getForNote(noteId)
            if (allAttachments.any { it.kind == AttachmentKind.IMAGE } && workingNote.ocrText.isNullOrBlank()) {
                extractPhotoTextInternal(noteId, thenQueueAi = false)
                workingNote = noteDao.getById(noteId) ?: workingNote
            }
            val audioAttachments = allAttachments.filter { it.kind == AttachmentKind.AUDIO }
            var transcript = workingNote.transcript?.takeIf { it.isNotBlank() }
            if (transcript == null && audioAttachments.isNotEmpty()) {
                if (config.canTranscribe) {
                    val pieces = mutableListOf<String>()
                    for (attachment in audioAttachments) {
                        val file = AttachmentStore.file(context, attachment.localPath)
                        if (!file.exists()) continue
                        val text = aiClient.transcribe(
                            config = config,
                            file = file,
                            mimeType = attachment.mimeType.ifBlank { "audio/mpeg" },
                            displayName = attachment.displayName,
                        )
                        if (text.isNotBlank()) pieces += text
                    }
                    if (pieces.isNotEmpty()) transcript = pieces.joinToString("\n\n")
                } else if (workingNote.body.isBlank()) {
                    throw AiException("Add a transcription model in Settings to read voice notes.")
                }
            }

            if (workingNote.body.isBlank() && transcript.isNullOrBlank() && workingNote.ocrText.isNullOrBlank()) {
                throw AiException("There's no text to tidy yet. Add a few words, a photo with text, or a voice note.")
            }

            // Privacy check after any transcription/OCR delay and before sending anything else to the provider.
            if (noteDao.getById(noteId)?.isPrivate == true) {
                noteDao.updateAiStatus(noteId, AiStatus.NONE, null, System.currentTimeMillis())
                return
            }

            val analysis = aiClient.analyze(
                config = config,
                text = workingNote.body,
                transcript = transcript,
                source = workingNote.source,
                photoText = workingNote.ocrText,
            )
            val latest = noteDao.getById(noteId) ?: note
            // The user may have flipped "Keep private" while the provider call was in flight.
            if (latest.isPrivate) {
                noteDao.updateAiStatus(noteId, AiStatus.NONE, null, System.currentTimeMillis())
                return
            }
            val now = System.currentTimeMillis()
            val newTitle = analysis.title.ifBlank { latest.title }
            val newGist = analysis.gist.ifBlank { null }
            val labels = analysis.labels.joinToString(", ")
            val existingTitles = taskDao.getForNote(noteId)
                .map { it.title.trim().lowercase() }
                .toMutableSet()
            val createdTasks = mutableListOf<TaskEntity>()

            db.withTransaction {
                noteDao.update(
                    latest.copy(
                        title = newTitle,
                        transcript = transcript ?: latest.transcript,
                        gist = newGist,
                        labels = labels,
                        aiStatus = AiStatus.DONE,
                        aiError = null,
                        aiUpdatedAt = now,
                        updatedAt = now,
                    )
                )
                for (candidate in analysis.tasks) {
                    if (!candidate.explicit || candidate.confidence < AI_TASK_CONFIDENCE) continue
                    val title = candidate.title.trim().take(90)
                    if (title.isBlank()) continue
                    if (!existingTitles.add(title.lowercase())) continue
                    val (dueAt, remindAt) = resolveAiTaskTimes(candidate, now)
                    val task = TaskEntity(
                        noteId = noteId,
                        title = title,
                        notes = "Added by the assistant from this note.",
                        dueAt = dueAt,
                        remindAt = remindAt,
                        createdAt = now,
                        updatedAt = now,
                    )
                    val id = taskDao.insert(task)
                    createdTasks += task.copy(id = id)
                }
            }
            createdTasks.forEach { syncReminder(it) }
        } catch (e: Exception) {
            noteDao.updateAiStatus(
                noteId,
                AiStatus.FAILED,
                friendlyAiError(e),
                System.currentTimeMillis(),
            )
        }
    }

    suspend fun extractPhotoText(noteId: Long) {
        extractPhotoTextInternal(noteId, thenQueueAi = true)
    }

    private suspend fun extractPhotoTextInternal(noteId: Long, thenQueueAi: Boolean): String? = withContext(Dispatchers.IO) {
        val note = noteDao.getById(noteId) ?: return@withContext null
        if (note.isPrivate) return@withContext null
        val images = attachmentDao.getForNote(noteId).filter { it.kind == AttachmentKind.IMAGE }
        if (images.isEmpty()) return@withContext null

        val pieces = mutableListOf<String>()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            for (attachment in images) {
                val file = AttachmentStore.file(context, attachment.localPath)
                if (!file.exists()) continue
                val bitmap = decodeBitmapForOcr(file) ?: continue
                try {
                    val result = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
                    val text = result.text.trim()
                    if (text.isNotBlank()) pieces += text
                } finally {
                    bitmap.recycle()
                }
            }
        } catch (_: Exception) {
            // OCR failures should never block capture or the rest of the assistant.
        } finally {
            runCatching { recognizer.close() }
        }

        val combined = pieces.joinToString("\n\n").trim().ifBlank { null }
        val latest = noteDao.getById(noteId) ?: note
        if (latest.isPrivate) return@withContext null
        if (combined != null) {
            val ocrTitle = if (latest.body.isBlank() && latest.aiStatus != AiStatus.DONE) {
                TitleUtils.deriveTitle(combined, latest.title)
            } else {
                latest.title
            }
            noteDao.update(
                latest.copy(
                    title = ocrTitle,
                    ocrText = combined,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        if (thenQueueAi) {
            val config = aiSettings.load()
            val updated = noteDao.getById(noteId) ?: latest
            if (config.isUsable && config.autoProcess && !updated.isPrivate &&
                (updated.body.isNotBlank() || combined != null)
            ) {
                noteDao.updateAiStatus(noteId, AiStatus.PENDING, null, System.currentTimeMillis())
                AiWorkScheduler.enqueue(context, noteId)
            }
        }
        combined
    }

    private fun decodeBitmapForOcr(file: java.io.File): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxDimension = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDimension / sample > 2400) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    }

    suspend fun breakDownTask(title: String, notes: String): List<String> {
        val config = aiSettings.load()
        if (!config.isUsable) throw AiException("Add an assistant key in Settings first.")
        return aiClient.breakDown(config, title, notes)
    }

    private fun resolveAiTaskTimes(candidate: AiTaskCandidate, now: Long): Pair<Long?, Long?> {
        val zone = ZoneId.systemDefault()
        val parsedDate = candidate.dueDate?.let { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
        val parsedTime = candidate.time?.let { runCatching { LocalTime.parse(it.trim()) }.getOrNull() }
        if (parsedDate == null) {
            if (!candidate.remind) return null to null
            val next = TimeUtils.nextDefaultReminder(LocalDate.now(zone), now, zone)
            return next to adjustReminder(next, now)
        }
        val dueAt = TimeUtils.at(parsedDate, 9, 0, zone)
        if (!candidate.remind) return dueAt to null
        val time = parsedTime ?: LocalTime.of(9, 0)
        var candidateMillis = parsedDate.atTime(time).atZone(zone).toInstant().toEpochMilli()
        var date: LocalDate = parsedDate
        while (candidateMillis <= now) {
            date = date.plusDays(1)
            candidateMillis = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        }
        return dueAt to adjustReminder(candidateMillis, now)
    }

    private fun friendlyAiError(error: Throwable): String = when (error) {
        is AiException -> error.userMessage
        else -> "The assistant couldn't finish this note. Try again."
    }

    suspend fun reapplyQuietHours() {
        val now = System.currentTimeMillis()
        taskDao.getOpenWithReminders().forEach { task ->
            val at = task.remindAt ?: return@forEach
            if (at <= now) return@forEach
            val adjusted = adjustReminder(at, now) ?: return@forEach
            if (adjusted != at) {
                val updated = task.copy(remindAt = adjusted, updatedAt = now)
                taskDao.update(updated)
                syncReminder(updated)
            }
        }
    }

    suspend fun rescheduleAllReminders() {
        val now = System.currentTimeMillis()
        taskDao.getOpenWithReminders().forEach { task ->
            if (task.remindAt != null && task.remindAt > now) {
                ReminderScheduler.schedule(context, task)
            } else {
                ReminderScheduler.cancel(context, task.id)
            }
        }
    }

    suspend fun importKeep(uri: Uri): Int = KeepImporter.import(context, db, uri)

    suspend fun exportBackup(uri: Uri, passphrase: String? = null): Int {
        val count = BackupManager.export(context, db, uri, passphrase)
        prefs.lastBackupAt = System.currentTimeMillis()
        return count
    }

    suspend fun importBackup(uri: Uri, passphrase: String? = null): Int {
        AiWorkScheduler.cancelAll(context)
        OcrScheduler.cancelAll(context)
        taskDao.getAll().forEach {
            ReminderScheduler.cancel(context, it.id)
            Notifications.cancel(context, it.id)
        }
        val count = BackupManager.import(context, db, prefs, uri, passphrase)
        rescheduleAllReminders()
        return count
    }

    suspend fun clearAllData() {
        AiWorkScheduler.cancelAll(context)
        OcrScheduler.cancelAll(context)
        val tasks = taskDao.getAll()
        tasks.forEach {
            ReminderScheduler.cancel(context, it.id)
            Notifications.cancel(context, it.id)
        }
        AttachmentStore.dir(context).listFiles()?.forEach { it.delete() }
        db.withTransaction {
            attachmentDao.deleteAll()
            taskDao.deleteAll()
            noteDao.deleteAll()
        }
        prefs.dismissedResurfaceKey = null
    }

    suspend fun addExampleContent() {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val nextReminder = adjustReminder(TimeUtils.nextDefaultReminder(today, now), now)
        val inTwoDaysNine = adjustReminder(TimeUtils.at(today.plusDays(2), 9, 0), now)
        val yesterdayNine = TimeUtils.at(today.minusDays(1), 9, 0)
        val todayKey = today.toString()

        val createdTasks = mutableListOf<TaskEntity>()
        db.withTransaction {
            val dentistId = noteDao.insert(
                NoteEntity(
                    title = "Call the dentist about the filling",
                    body = "They said to call back after 3pm. Ask about moving it to next week.",
                    source = "WhatsApp",
                    createdAt = now - 2 * 60 * 60_000L,
                    updatedAt = now - 2 * 60 * 60_000L,
                )
            )
            val portfolioId = noteDao.insert(
                NoteEntity(
                    title = "Idea for the portfolio",
                    body = "A quiet case study: one project, three decisions, no hero image. Start with the before/after.",
                    source = "Catch",
                    createdAt = now - 26 * 60 * 60_000L,
                    updatedAt = now - 26 * 60 * 60_000L,
                )
            )
            val groceriesId = noteDao.insert(
                NoteEntity(
                    title = "Grocery list for the weekend",
                    body = "Oats, dates, yoghurt, lemons, coffee.",
                    source = "Voice",
                    createdAt = now - 2 * 24 * 60 * 60_000L,
                    updatedAt = now - 2 * 24 * 60 * 60_000L,
                )
            )
            val samId = noteDao.insert(
                NoteEntity(
                    title = "Sam's message about the budget",
                    body = "He needs the revised numbers before Thursday. I have the old sheet in Downloads.",
                    source = "WhatsApp",
                    createdAt = now - 3 * 24 * 60 * 60_000L,
                    updatedAt = now - 3 * 24 * 60 * 60_000L,
                )
            )
            val pensionId = noteDao.insert(
                NoteEntity(
                    title = "The pension letter",
                    body = "It's the one with the blue logo. Just read the first page and note the deadline.",
                    source = "Catch",
                    createdAt = now - 4 * 24 * 60 * 60_000L,
                    updatedAt = now - 4 * 24 * 60 * 60_000L,
                )
            )
            // Referencing portfolioId keeps the example note list honest even though it has no task.
            check(portfolioId > 0)

            val items = listOf(
                TaskEntity(
                    noteId = dentistId,
                    title = "Call the dentist",
                    dueAt = TimeUtils.at(today, 18, 0, zone),
                    recurrence = Recurrence.NONE,
                    focusDate = todayKey,
                    createdAt = now - 2 * 60 * 60_000L,
                    updatedAt = now - 2 * 60 * 60_000L,
                ),
                TaskEntity(
                    noteId = samId,
                    title = "Send Sam the revised budget",
                    dueAt = TimeUtils.at(today, 18, 0, zone),
                    remindAt = nextReminder,
                    recurrence = Recurrence.NONE,
                    focusDate = todayKey,
                    createdAt = now - 3 * 60 * 60_000L,
                    updatedAt = now - 3 * 60 * 60_000L,
                ),
                TaskEntity(
                    noteId = groceriesId,
                    title = "Buy groceries",
                    dueAt = TimeUtils.at(today, 18, 0, zone),
                    recurrence = Recurrence.NONE,
                    focusDate = todayKey,
                    createdAt = now - 24 * 60 * 60_000L,
                    updatedAt = now - 24 * 60 * 60_000L,
                ),
                TaskEntity(
                    title = "Book a haircut",
                    dueAt = yesterdayNine,
                    recurrence = Recurrence.NONE,
                    createdAt = now - 2 * 24 * 60 * 60_000L,
                    updatedAt = now - 2 * 24 * 60 * 60_000L,
                ),
                TaskEntity(
                    noteId = pensionId,
                    title = "Read the pension letter",
                    dueAt = inTwoDaysNine,
                    remindAt = inTwoDaysNine,
                    recurrence = Recurrence.NONE,
                    createdAt = now - 4 * 24 * 60 * 60_000L,
                    updatedAt = now - 4 * 24 * 60 * 60_000L,
                ),
            )
            items.forEach { item ->
                val id = taskDao.insert(item)
                createdTasks += item.copy(id = id)
            }
        }
        createdTasks.forEach { if (it.remindAt != null) syncReminder(it) }
    }

    private fun adjustReminder(remindAt: Long?, now: Long = System.currentTimeMillis()): Long? {
        if (remindAt == null) return null
        // A reminder in the past would fire immediately after editing; leave past times alone only when saving old data.
        if (remindAt <= now) return remindAt
        return QuietHours.adjust(
            remindAt = remindAt,
            enabled = prefs.quietHoursEnabled,
            startMinute = prefs.quietStartMinute,
            endMinute = prefs.quietEndMinute,
        )
    }

    private fun syncReminder(task: TaskEntity) {
        ReminderScheduler.cancel(context, task.id)
        val remindAt = task.remindAt
        if (task.status == TaskStatus.OPEN && remindAt != null && remindAt > System.currentTimeMillis()) {
            ReminderScheduler.schedule(context, task)
        }
    }

    companion object {
        const val MAX_FOCUS = 3
        const val AI_TASK_CONFIDENCE = 0.7
    }
}

data class SearchResults(
    val notes: List<NoteEntity>,
    val tasks: List<TaskEntity>,
)

data class CompletionUndo(
    val completedTask: TaskEntity,
    val nextTaskId: Long?,
)
