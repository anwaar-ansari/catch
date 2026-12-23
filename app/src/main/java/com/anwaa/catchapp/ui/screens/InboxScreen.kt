package com.anwaa.catchapp.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.EmptyState
import com.anwaa.catchapp.ui.components.NoteCard
import com.anwaa.catchapp.ui.components.ScreenTitle
import com.anwaa.catchapp.ui.theme.Muted

@Composable
fun InboxScreen(
    viewModel: CatchViewModel,
    onOpenNote: (Long) -> Unit,
    onCapture: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val notes by viewModel.inbox.collectAsStateWithLifecycle()
    val attachments by viewModel.allAttachments.collectAsStateWithLifecycle()
    val attachmentsByNote = remember(attachments) { attachments.groupBy { it.noteId } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        item(key = "header") {
            ScreenTitle(
                title = "Inbox",
                kicker = if (notes.isEmpty()) null else "${notes.size} notes",
                subtitle = "Everything you’ve caught. No need to tidy it.",
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }

        if (notes.isEmpty()) {
            item(key = "empty") {
                CatchCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Inbox,
                        title = "A quiet inbox.",
                        body = "Share something from WhatsApp, talk it out, or type a line. It will wait here without asking you to sort it.",
                        actionLabel = "Catch something",
                        onAction = onCapture,
                    )
                }
            }
        } else {
            items(notes, key = { it.id }) { note ->
                NoteCard(
                    note = note,
                    is24Hour = is24Hour,
                    attachments = attachmentsByNote[note.id].orEmpty(),
                    onClick = { onOpenNote(note.id) },
                )
            }
            item(key = "footer") {
                Text(
                    text = "No unread count. Nothing to clear.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
