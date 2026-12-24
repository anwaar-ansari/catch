package com.anwaa.catchapp.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anwaa.catchapp.data.AiStatus
import com.anwaa.catchapp.data.AttachmentEntity
import com.anwaa.catchapp.data.AttachmentKind
import com.anwaa.catchapp.data.NoteEntity
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.data.TaskStatus
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.components.AttachmentImage
import com.anwaa.catchapp.ui.components.AudioAttachmentPlayer
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.EmptyDottedSlot
import com.anwaa.catchapp.ui.components.FileAttachmentChip
import com.anwaa.catchapp.ui.components.InlineNotice
import com.anwaa.catchapp.ui.components.PrimaryButton
import com.anwaa.catchapp.ui.components.SectionHeader
import com.anwaa.catchapp.ui.components.SoftDivider
import com.anwaa.catchapp.ui.components.SoftIconButton
import com.anwaa.catchapp.ui.components.SourceTag
import com.anwaa.catchapp.ui.components.TagTone
import com.anwaa.catchapp.ui.components.TaskRow
import com.anwaa.catchapp.ui.components.noteDateLabel
import com.anwaa.catchapp.ui.components.sourceTone
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.CatchSerif
import com.anwaa.catchapp.ui.theme.Error
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.LimeSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.LineStrong
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.ui.theme.Terracotta
import com.anwaa.catchapp.ui.theme.TerracottaSoft
import com.anwaa.catchapp.ui.theme.White

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
    viewModel: CatchViewModel,
    noteId: Long,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onSearchLabel: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val noteFlow = remember(noteId) { viewModel.noteFlow(noteId) }
    val attachmentsFlow = remember(noteId) { viewModel.attachmentsFlow(noteId) }
    val tasksFlow = remember(noteId) { viewModel.tasksForNoteFlow(noteId) }
    val note by noteFlow.collectAsStateWithLifecycle(initialValue = null)
    val attachments by attachmentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val linkedTasks by tasksFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val aiState by viewModel.aiSettingsState.collectAsStateWithLifecycle()

    val labelList = note?.labels.orEmpty().split(',').map { it.trim() }.filter { it.isNotBlank() }
    val hasTranscript = !note?.transcript.isNullOrBlank()

    var editing by rememberSaveable(noteId) { mutableStateOf(false) }
    var editTitle by rememberSaveable(noteId) { mutableStateOf("") }
    var editBody by rememberSaveable(noteId) { mutableStateOf("") }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    val current = note
    if (current == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(22.dp),
        ) {
            SoftIconButton(Icons.Rounded.ArrowBack, "Back", onBack)
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "topbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SoftIconButton(Icons.Rounded.ArrowBack, "Back", onBack)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!editing) {
                        SoftIconButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = "Edit note",
                            onClick = {
                                editTitle = current.title
                                editBody = current.body
                                editing = true
                            },
                        )
                    }
                    SoftIconButton(
                        icon = if (current.archivedAt == null) Icons.Rounded.Archive else Icons.Rounded.Unarchive,
                        contentDescription = if (current.archivedAt == null) "Archive note" else "Restore note",
                        onClick = {
                            if (current.archivedAt == null) {
                                viewModel.archiveNote(noteId)
                                onBack()
                            } else {
                                viewModel.unarchiveNote(noteId)
                            }
                        },
                    )
                    SoftIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete note",
                        onClick = { showDeleteDialog = true },
                        tint = Error,
                    )
                }
            }
        }

        if (current.archivedAt != null) {
            item(key = "archived_notice") {
                InlineNotice(
                    text = "Archived. It’s out of your inbox, but still searchable.",
                    tone = TagTone.Paper,
                )
            }
        }

        item(key = "meta") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                SourceTag(text = current.source, tone = sourceTone(current.source))
                if (current.isPrivate) {
                    SourceTag(text = "Private", tone = TagTone.Paper)
                }
                Text(
                    text = noteDateLabel(current.createdAt, is24Hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                )
            }
        }

        if (editing) {
            item(key = "editor") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Title") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleLarge.copy(color = Ink),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    OutlinedTextField(
                        value = editBody,
                        onValueChange = { editBody = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Note") },
                        minLines = 6,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(
                            text = "Save changes",
                            onClick = {
                                viewModel.updateNote(noteId, editTitle, editBody)
                                editing = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = { editing = false },
                            modifier = Modifier.height(54.dp),
                            shape = RoundedCornerShape(50),
                            color = PaperDeep,
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = InkSoft)
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "title") {
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = Ink,
                    fontFamily = CatchSerif,
                )
            }

            item(key = "private_toggle") {
                PrivateNoteRow(
                    isPrivate = current.isPrivate,
                    onToggle = { checked -> viewModel.setNotePrivate(noteId, checked) },
                )
            }

            when {
                current.isPrivate -> Unit
                current.aiStatus == AiStatus.PENDING || current.aiStatus == AiStatus.PROCESSING -> {
                    item(key = "ai_working") {
                        AiWorkingCard(hasAudio = attachments.any { it.kind == AttachmentKind.AUDIO })
                    }
                }
                current.aiStatus == AiStatus.FAILED -> {
                    item(key = "ai_failed") {
                        AiFailedCard(
                            message = current.aiError ?: "The assistant couldn't finish this note.",
                            onRetry = { viewModel.queueAiProcessing(noteId) },
                        )
                    }
                }
                current.aiStatus == AiStatus.DONE -> {
                    val gist = current.gist.orEmpty()
                    if (gist.isNotBlank() || labelList.isNotEmpty()) {
                        item(key = "gist_header") {
                            SectionHeader(
                                title = "IN A LINE",
                                actionLabel = if (aiState.isReady) "Tidy again" else null,
                                onAction = if (aiState.isReady) {
                                    { viewModel.queueAiProcessing(noteId) }
                                } else {
                                    null
                                },
                            )
                        }
                        item(key = "gist_card") {
                            AiGistCard(
                                gist = gist,
                                labels = labelList,
                                onLabelClick = onSearchLabel,
                            )
                        }
                    }
                }
                else -> Unit
            }

            item(key = "body") {
                if (current.body.isNotBlank()) {
                    Text(
                        text = current.body,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.headlineSmall.lineHeight),
                        color = Ink,
                    )
                } else if (attachments.any { it.kind == AttachmentKind.AUDIO } && !hasTranscript) {
                    Text(
                        text = "Voice note. Press play below.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkSoft,
                        fontFamily = CatchSerif,
                    )
                }
            }

            val transcript = current.transcript.orEmpty()
            if (transcript.isNotBlank()) {
                item(key = "transcript_header") {
                    SectionHeader(title = "TRANSCRIPT", modifier = Modifier.padding(top = 4.dp))
                }
                item(key = "transcript") {
                    CatchCard(
                        modifier = Modifier.fillMaxWidth(),
                        color = PaperDeep.copy(alpha = 0.7f),
                        borderColor = Line.copy(alpha = 0.7f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Text(
                            text = transcript,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.headlineSmall.lineHeight),
                            color = InkSoft,
                        )
                    }
                }
            }

            val ocr = current.ocrText.orEmpty()
            if (ocr.isNotBlank() &&
                !ocr.trim().equals(current.body.trim(), ignoreCase = true) &&
                !ocr.trim().equals(transcript.trim(), ignoreCase = true)
            ) {
                item(key = "ocr_header") {
                    SectionHeader(title = "TEXT FROM PHOTO", modifier = Modifier.padding(top = 4.dp))
                }
                item(key = "ocr") {
                    CatchCard(
                        modifier = Modifier.fillMaxWidth(),
                        color = PaperDeep.copy(alpha = 0.7f),
                        borderColor = Line.copy(alpha = 0.7f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Text(
                            text = ocr,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.headlineSmall.lineHeight),
                            color = InkSoft,
                        )
                    }
                }
            }
        }

        if (attachments.isNotEmpty()) {
            item(key = "attachments") {
                AttachmentStack(attachments)
            }
        }

        if (!editing && current.aiStatus == AiStatus.NONE && aiState.isReady && !current.isPrivate) {
            item(key = "ai_offer") {
                AiOfferCard(onClick = { viewModel.queueAiProcessing(noteId) })
            }
        }

        item(key = "actions_header") {
            SectionHeader(
                title = if (linkedTasks.isEmpty()) "NEXT STEPS" else "NEXT STEPS · ${linkedTasks.count { it.status == TaskStatus.OPEN }} OPEN",
                actionLabel = if (linkedTasks.isEmpty()) null else "Add",
                onAction = if (linkedTasks.isEmpty()) null else {
                    {
                        viewModel.openNewTask(
                            noteId = current.id,
                            presetTitle = current.title,
                            presetNotes = "",
                        )
                    }
                },
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (linkedTasks.isEmpty()) {
            item(key = "no_tasks") {
                EmptyDottedSlot(
                    text = "Add a task from this note",
                    onClick = {
                        viewModel.openNewTask(
                            noteId = current.id,
                            presetTitle = current.title,
                            presetNotes = "",
                        )
                    },
                )
            }
        } else {
            item(key = "tasks") {
                CatchCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Column {
                        linkedTasks.forEachIndexed { index, task ->
                            TaskRow(
                                task = task,
                                is24Hour = is24Hour,
                                onToggle = {
                                    if (task.status == TaskStatus.OPEN) viewModel.completeTask(task.id)
                                    else viewModel.reopenTask(task.id)
                                },
                                onClick = { onOpenTask(task.id) },
                            )
                            if (index < linkedTasks.lastIndex) SoftDivider(Modifier.padding(start = 48.dp))
                        }
                    }
                }
            }
        }

        item(key = "footer_note") {
            Text(
                text = if (aiState.isReady) {
                    "Stored on this phone. The assistant only sees notes you’ve allowed it to read."
                } else {
                    "Stored on this phone. There’s no account to sign into."
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Delete this note?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = CatchSerif,
                )
            },
            text = {
                Text(
                    text = "This removes the note and its attachments. Any tasks made from it stay on your list.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteNote(noteId)
                        onBack()
                    },
                ) {
                    Text("Delete", color = Error, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Keep it", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }
}

@Composable
private fun PrivateNoteRow(isPrivate: Boolean, onToggle: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (isPrivate) LimeSoft.copy(alpha = 0.55f) else Paper,
        border = BorderStroke(1.dp, Line),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isPrivate) Moss else Sage),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (isPrivate) White else Moss,
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Keep this note private",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                )
                Text(
                    text = if (isPrivate) {
                        "The assistant won’t read, transcribe, or tidy it."
                    } else {
                        "Blocks the assistant from reading or transcribing it."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            Switch(
                checked = isPrivate,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = White,
                    checkedTrackColor = Moss,
                    uncheckedThumbColor = White,
                    uncheckedTrackColor = LineStrong,
                    uncheckedBorderColor = LineStrong,
                ),
            )
        }
    }
}

@Composable
private fun AiWorkingCard(hasAudio: Boolean) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = LimeSoft,
        borderColor = Line.copy(alpha = 0.5f),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Moss,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.size(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasAudio) "Transcribing and tidying…" else "Tidying this note…",
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    text = "You can leave this screen. It’ll keep going.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                )
            }
        }
    }
}

@Composable
private fun AiFailedCard(message: String, onRetry: () -> Unit) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = TerracottaSoft.copy(alpha = 0.7f),
        borderColor = Line.copy(alpha = 0.4f),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
    ) {
        Column {
            Text(
                text = "ASSISTANT",
                style = MaterialTheme.typography.labelSmall,
                color = Terracotta,
                letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing,
            )
            Spacer(Modifier.size(5.dp))
            Text(
                text = "Couldn’t tidy this one.",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
            Spacer(Modifier.size(11.dp))
            Surface(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                color = Moss,
                contentColor = White,
            ) {
                Text(
                    text = "Try again",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = White,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiGistCard(
    gist: String,
    labels: List<String>,
    onLabelClick: ((String) -> Unit)? = null,
) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = Sage.copy(alpha = 0.72f),
        borderColor = Color.Transparent,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Column {
            if (gist.isNotBlank()) {
                Text(
                    text = gist,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = CatchSerif,
                )
            }
            if (labels.isNotEmpty()) {
                if (gist.isNotBlank()) Spacer(Modifier.size(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    labels.forEach { label ->
                        SourceTag(
                            text = label,
                            tone = TagTone.Lime,
                            onClick = onLabelClick?.let { click -> { click(label) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiOfferCard(onClick: () -> Unit) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = PaperDeep.copy(alpha = 0.6f),
        borderColor = Line,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Card),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Moss, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.size(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Let the assistant tidy this note",
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                    )
                    Spacer(Modifier.size(2.dp))
                    Text(
                        text = "It’ll write a short gist, add a few labels, and pull out any next step you clearly stated. Your words stay untouched.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(50),
                color = Moss,
                contentColor = White,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp), tint = White)
                    Text("Tidy with AI", style = MaterialTheme.typography.labelMedium, color = White)
                }
            }
        }
    }
}

@Composable
private fun AttachmentStack(attachments: List<AttachmentEntity>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        attachments.forEach { attachment ->
            when (attachment.kind) {
                AttachmentKind.AUDIO -> AudioAttachmentPlayer(attachment)
                AttachmentKind.IMAGE -> AttachmentImage(attachment)
                else -> FileAttachmentChip(attachment)
            }
        }
    }
}

@Composable
fun catchFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Moss,
    unfocusedBorderColor = Line,
    focusedContainerColor = Card,
    unfocusedContainerColor = Card,
    cursorColor = Moss,
    focusedLabelColor = Moss,
    unfocusedLabelColor = Muted,
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    focusedPlaceholderColor = Muted,
    unfocusedPlaceholderColor = Muted,
)
