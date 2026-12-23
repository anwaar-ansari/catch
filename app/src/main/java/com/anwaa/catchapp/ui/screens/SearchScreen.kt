package com.anwaa.catchapp.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anwaa.catchapp.data.TaskStatus
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.EmptyState
import com.anwaa.catchapp.ui.components.NoteCard
import com.anwaa.catchapp.ui.components.ScreenTitle
import com.anwaa.catchapp.ui.components.SectionHeader
import com.anwaa.catchapp.ui.components.SoftDivider
import com.anwaa.catchapp.ui.components.TaskRow
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.PaperDeep

@Composable
fun SearchScreen(
    viewModel: CatchViewModel,
    onOpenNote: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val keyboard = LocalSoftwareKeyboardController.current
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val inbox by viewModel.inbox.collectAsStateWithLifecycle()
    val hasQuery = query.isNotBlank()
    val openTaskIds = rememberOpenTaskIds(results.tasks)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        item(key = "header") {
            ScreenTitle(
                title = "Find it",
                kicker = "SEARCH EVERYTHING",
                subtitle = "Use the words you’d say out loud.",
            )
        }
        item(key = "search") {
            SearchField(
                value = query,
                onValueChange = viewModel::setSearchQuery,
                onClear = { viewModel.setSearchQuery("") },
                onSearch = { keyboard?.hide() },
            )
        }

        if (!hasQuery) {
            if (inbox.isNotEmpty()) {
                item(key = "recent_header") {
                    SectionHeader(title = "LATELY", modifier = Modifier.padding(top = 4.dp))
                }
                items(inbox.take(3), key = { "recent_${it.id}" }) { note ->
                    NoteCard(
                        note = note,
                        is24Hour = is24Hour,
                        onClick = { onOpenNote(note.id) },
                        compact = true,
                    )
                }
                item(key = "search_hint") {
                    Text(
                        text = "Search checks note titles, note text, and task titles. Voice transcripts will be included once transcription is added.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                item(key = "empty") {
                    CatchCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.Search,
                            title = "Nothing to search yet.",
                            body = "Once you catch a few notes, this is where you’ll find the thing you half-remember.",
                        )
                    }
                }
            }
        } else if (results.notes.isEmpty() && results.tasks.isEmpty()) {
            item(key = "no_results") {
                CatchCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "Nothing matched that.",
                        body = "Try fewer words, or a word you’d actually say out loud.",
                        actionLabel = "Clear search",
                        onAction = { viewModel.setSearchQuery("") },
                    )
                }
            }
        } else {
            if (results.notes.isNotEmpty()) {
                item(key = "notes_header") {
                    SectionHeader(title = "NOTES · ${results.notes.size}")
                }
                items(results.notes, key = { "note_${it.id}" }) { note ->
                    NoteCard(
                        note = note,
                        is24Hour = is24Hour,
                        onClick = { onOpenNote(note.id) },
                        compact = true,
                    )
                }
            }
            if (results.tasks.isNotEmpty()) {
                item(key = "tasks_header") {
                    SectionHeader(
                        title = "TASKS · ${results.tasks.size}",
                        modifier = Modifier.padding(top = if (results.notes.isEmpty()) 0.dp else 6.dp),
                    )
                }
                item(key = "tasks") {
                    CatchCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Column {
                            results.tasks.forEachIndexed { index, task ->
                                TaskRow(
                                    task = task,
                                    is24Hour = is24Hour,
                                    onToggle = {
                                        if (task.status == TaskStatus.OPEN) viewModel.completeTask(task.id)
                                        else viewModel.reopenTask(task.id)
                                    },
                                    onClick = { onOpenTask(task.id) },
                                )
                                if (index < results.tasks.lastIndex) SoftDivider(Modifier.padding(start = 48.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberOpenTaskIds(tasks: List<com.anwaa.catchapp.data.TaskEntity>): Set<Long> =
    androidx.compose.runtime.remember(tasks) { tasks.filter { it.status == TaskStatus.OPEN }.map { it.id }.toSet() }

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Card)
            .border(1.dp, Line, shape)
            .padding(start = 17.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = Moss, modifier = Modifier.size(21.dp))
        Box(modifier = Modifier.weight(1f).padding(horizontal = 11.dp)) {
            if (value.isEmpty()) {
                Text(
                    text = "That thing about…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Muted,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
                cursorBrush = SolidColor(Moss),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Surface(
                onClick = onClear,
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = PaperDeep,
                contentColor = InkSoft,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
