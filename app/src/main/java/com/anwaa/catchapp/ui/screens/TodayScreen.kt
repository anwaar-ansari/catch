package com.anwaa.catchapp.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anwaa.catchapp.data.NoteEntity
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.util.CalendarGlanceEvent
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.CatchCheck
import com.anwaa.catchapp.ui.components.EmptyState
import com.anwaa.catchapp.ui.components.SectionHeader
import com.anwaa.catchapp.ui.components.SoftDivider
import com.anwaa.catchapp.ui.components.SourceTag
import com.anwaa.catchapp.ui.components.TagTone
import com.anwaa.catchapp.ui.components.TaskRow
import com.anwaa.catchapp.ui.components.taskScheduleText
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.CatchSerif
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.MossSoft
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.util.TimeUtils
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    viewModel: CatchViewModel,
    onOpenNote: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onCapture: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val state by viewModel.todayState.collectAsStateWithLifecycle()
    val inbox by viewModel.inbox.collectAsStateWithLifecycle()
    val allTasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val calendarEvents by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val focusPickerState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showFocusPicker by rememberSaveable { mutableStateOf(false) }
    var showStillHere by rememberSaveable { mutableStateOf(false) }

    val isEmpty = state.isLoaded && inbox.isEmpty() && allTasks.isEmpty()
    val today = LocalDate.now()
    val now = System.currentTimeMillis()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header") {
            TodayHeader(
                dateHeading = TimeUtils.formatDateHeading(today),
                greeting = TimeUtils.greeting(now),
                onOpenSettings = onOpenSettings,
            )
        }

        if (!state.isLoaded) {
            item(key = "loading") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 80.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Moss,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Getting things ready…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        } else if (isEmpty) {
            item(key = "empty") {
                CatchCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                ) {
                    EmptyState(
                        icon = Icons.Rounded.Add,
                        title = "Nothing here yet.",
                        body = "Catch a thought, a voice note, or something from WhatsApp. It all lands here, and you don’t have to organise it.",
                        actionLabel = "Catch something",
                        onAction = onCapture,
                        secondaryLabel = "See an example day",
                        onSecondary = { viewModel.loadExamples() },
                    )
                }
            }
        } else {
            item(key = "brain_dump") {
                BrainDumpCard(onClick = onCapture)
            }

            item(key = "focus") {
                FocusCard(
                    focusTasks = state.focusTasks,
                    is24Hour = is24Hour,
                    onChoose = { showFocusPicker = true },
                    onComplete = { viewModel.completeTask(it) },
                    onOpenTask = onOpenTask,
                )
            }

            if (state.dueToday.isNotEmpty()) {
                item(key = "also_today_header") {
                    SectionHeader(title = "ALSO TODAY", modifier = Modifier.padding(top = 4.dp))
                }
                item(key = "also_today") {
                    TaskGroupCard(
                        tasks = state.dueToday,
                        is24Hour = is24Hour,
                        onComplete = { viewModel.completeTask(it) },
                        onOpenTask = onOpenTask,
                    )
                }
            }

            if (state.overdue.isNotEmpty()) {
                item(key = "still_here") {
                    StillHereCard(
                        tasks = state.overdue,
                        is24Hour = is24Hour,
                        expanded = showStillHere,
                        onToggle = { showStillHere = !showStillHere },
                        onComplete = { viewModel.completeTask(it) },
                        onOpenTask = onOpenTask,
                    )
                }
            }

            if (calendarEvents.isNotEmpty()) {
                item(key = "calendar_header") {
                    SectionHeader(title = "ON YOUR CALENDAR", modifier = Modifier.padding(top = 4.dp))
                }
                item(key = "calendar") {
                    CalendarGlanceCard(events = calendarEvents, is24Hour = is24Hour)
                }
            }

            state.resurfacedNote?.let { note ->
                item(key = "resurface_header") {
                    SectionHeader(title = "FROM YOUR NOTES", modifier = Modifier.padding(top = 4.dp))
                }
                item(key = "resurface") {
                    ResurfaceCard(
                        note = note,
                        is24Hour = is24Hour,
                        onOpen = { onOpenNote(note.id) },
                        onDismiss = { viewModel.dismissResurface() },
                    )
                }
            }

            item(key = "footer") {
                Text(
                    text = "That’s enough for today.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showFocusPicker) {
        ModalBottomSheet(
            onDismissRequest = { showFocusPicker = false },
            sheetState = focusPickerState,
            containerColor = Paper,
            dragHandle = { SheetHandle() },
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        ) {
            FocusPickerContent(
                tasks = state.openTasks,
                is24Hour = is24Hour,
                onToggle = { task, focused ->
                    viewModel.setFocusToday(task.id, focused)
                },
                onDone = { showFocusPicker = false },
            )
        }
    }
}

@Composable
private fun TodayHeader(
    dateHeading: String,
    greeting: String,
    onOpenSettings: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = dateHeading.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing,
            )
            Surface(
                onClick = onOpenSettings,
                shape = CircleShape,
                color = Sage,
                contentColor = InkSoft,
            ) {
                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = greeting,
            style = MaterialTheme.typography.displayMedium,
            color = Ink,
            fontFamily = CatchSerif,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "A short list for today.",
            style = MaterialTheme.typography.bodyLarge,
            color = InkSoft,
        )
    }
}

@Composable
private fun BrainDumpCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = PaperDeep.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Line),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Card),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Moss, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "What’s on your mind?",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Type it or say it. You can tidy it later.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                )
            }
            Icon(Icons.Rounded.Mic, contentDescription = null, tint = Moss, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun FocusCard(
    focusTasks: List<TaskEntity>,
    is24Hour: Boolean,
    onChoose: () -> Unit,
    onComplete: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 17.dp),
        borderColor = if (focusTasks.isEmpty()) Line else Moss.copy(alpha = 0.28f),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    SourceTag(text = "Today’s three", tone = TagTone.Lime)
                    if (focusTasks.isNotEmpty()) {
                        Text(
                            text = "${focusTasks.size} of 3",
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted,
                        )
                    }
                }
                Surface(
                    onClick = onChoose,
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                    contentColor = Moss,
                ) {
                    Text(
                        text = if (focusTasks.isEmpty()) "Choose" else "Swap",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Moss,
                    )
                }
            }
            if (focusTasks.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Pick up to three things for today. The rest can wait.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = onChoose,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Sage,
                    contentColor = Moss,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(7.dp))
                        Text("Choose today’s three", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                Spacer(Modifier.height(7.dp))
                focusTasks.forEachIndexed { index, task ->
                    TaskRow(
                        task = task,
                        is24Hour = is24Hour,
                        onToggle = { onComplete(task.id) },
                        onClick = { onOpenTask(task.id) },
                    )
                    if (index < focusTasks.lastIndex) {
                        SoftDivider(Modifier.padding(start = 50.dp))
                    }
                }
                if (focusTasks.size < 3) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        onClick = onChoose,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = PaperDeep.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, Line),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                            Text(
                                text = "One more for today",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSoft,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskGroupCard(
    tasks: List<TaskEntity>,
    is24Hour: Boolean,
    onComplete: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column {
            tasks.forEachIndexed { index, task ->
                TaskRow(
                    task = task,
                    is24Hour = is24Hour,
                    onToggle = { onComplete(task.id) },
                    onClick = { onOpenTask(task.id) },
                )
                if (index < tasks.lastIndex) SoftDivider(Modifier.padding(start = 48.dp))
            }
        }
    }
}

@Composable
private fun StillHereCard(
    tasks: List<TaskEntity>,
    is24Hour: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onComplete: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = Sage.copy(alpha = 0.72f),
        borderColor = Color.Transparent,
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Card.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tasks.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Moss,
                    )
                }
                Spacer(Modifier.size(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Still here",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = if (tasks.size == 1) "One thing can wait a little longer." else "${tasks.size} things can wait a little longer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Hide older tasks" else "Show older tasks",
                    tint = InkSoft,
                    modifier = Modifier.size(24.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(bottom = 6.dp)) {
                    SoftDivider()
                    tasks.forEachIndexed { index, task ->
                        TaskRow(
                            task = task,
                            is24Hour = is24Hour,
                            onToggle = { onComplete(task.id) },
                            onClick = { onOpenTask(task.id) },
                        )
                        if (index < tasks.lastIndex) SoftDivider(Modifier.padding(start = 48.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarGlanceCard(
    events: List<CalendarGlanceEvent>,
    is24Hour: Boolean,
) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = Card,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column {
            events.forEachIndexed { index, event ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (event.allDay) "All day" else TimeUtils.formatTime(event.start, is24Hour),
                        style = MaterialTheme.typography.labelMedium,
                        color = Moss,
                        modifier = Modifier.width(72.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink,
                        maxLines = 1,
                    )
                }
                if (index < events.lastIndex) SoftDivider(Modifier.padding(start = 80.dp))
            }
        }
    }
}

@Composable
private fun ResurfaceCard(
    note: NoteEntity,
    is24Hour: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        color = Sage.copy(alpha = 0.62f),
        borderColor = Color.Transparent,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 17.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceTag(text = note.source, tone = sourceToneFor(note.source))
                    Text(
                        text = "Worth another look",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSoft,
                    )
                }
                Text(
                    text = TimeUtils.formatDayLabel(note.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = note.title,
                style = MaterialTheme.typography.headlineSmall,
                color = Ink,
                fontFamily = CatchSerif,
            )
            if (note.body.isNotBlank() && !note.body.trim().equals(note.title.trim(), ignoreCase = true)) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = note.body.replace(Regex("\\s+"), " ").trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                    maxLines = 2,
                )
            }
            Spacer(Modifier.height(13.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onOpen,
                    shape = RoundedCornerShape(50),
                    color = Ink,
                    contentColor = Paper,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Text("Open note", style = MaterialTheme.typography.labelMedium, color = Paper)
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp), tint = Paper)
                    }
                }
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                ) {
                    Text(
                        text = "Not now",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSoft,
                    )
                }
            }
        }
    }
}

private fun sourceToneFor(source: String): TagTone = com.anwaa.catchapp.ui.components.sourceTone(source)

@Composable
private fun FocusPickerContent(
    tasks: List<TaskEntity>,
    is24Hour: Boolean,
    onToggle: (TaskEntity, Boolean) -> Unit,
    onDone: () -> Unit,
) {
    val today = TimeUtils.todayKey()
    val selectedCount = tasks.count { it.focusDate == today }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
    ) {
        Text(
            text = "Pick up to three",
            style = MaterialTheme.typography.headlineLarge,
            color = Ink,
            fontFamily = CatchSerif,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Choose up to three. You can swap them any time.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSoft,
        )
        Spacer(Modifier.height(14.dp))
        if (tasks.isEmpty()) {
            Text(
                text = "No open tasks yet. Add one from the center button first.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(tasks, key = { it.id }) { task ->
                    val selected = task.focusDate == today
                    val meta = taskScheduleText(task, is24Hour)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onToggle(task, !selected) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CatchCheck(
                            checked = selected,
                            onCheckedChange = { onToggle(task, it) },
                            contentDescriptionText = task.title,
                        )
                        Spacer(Modifier.size(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Ink,
                                maxLines = 2,
                            )
                            if (meta != null) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Muted,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            color = Moss,
            contentColor = Card,
        ) {
            Text(
                text = if (selectedCount == 0) "Done" else "Done · $selectedCount chosen",
                modifier = Modifier.padding(vertical = 15.dp),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                color = Card,
            )
        }
    }
}

@Composable
fun SheetHandle() {
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 4.dp)
            .size(width = 42.dp, height = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(Line)
    )
}
