package com.anwaa.catchapp.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage

@Composable
fun NoteDetailScreen(
    viewModel: CatchViewModel,
    noteId: Long,
    onBack: () -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val noteFlow = remember(noteId) { viewModel.noteFlow(noteId) }
    val attachmentsFlow = remember(noteId) { viewModel.attachmentsFlow(noteId) }
    val tasksFlow = remember(noteId) { viewModel.tasksForNoteFlow(noteId) }
    val note by noteFlow.collectAsStateWithLifecycle(initialValue = null)
    val attachments by attachmentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val linkedTasks by tasksFlow.collectAsStateWithLifecycle(initialValue = emptyList())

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
            item(key = "body") {
                if (current.body.isNotBlank()) {
                    Text(
                        text = current.body,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.headlineSmall.lineHeight),
                        color = Ink,
                    )
                } else if (attachments.any { it.kind == AttachmentKind.AUDIO }) {
                    Text(
                        text = "A voice note, kept just as you left it. Press play below.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkSoft,
                        fontFamily = CatchSerif,
                    )
                }
            }
        }

        if (attachments.isNotEmpty()) {
            item(key = "attachments") {
                AttachmentStack(attachments)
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
                text = "Kept on this phone. No account, no cloud.",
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
