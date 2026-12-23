package com.anwaa.catchapp.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.data.TaskStatus
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.EmptyState
import com.anwaa.catchapp.ui.components.ScreenTitle
import com.anwaa.catchapp.ui.components.SectionHeader
import com.anwaa.catchapp.ui.components.SoftDivider
import com.anwaa.catchapp.ui.components.TaskRow
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.White
import com.anwaa.catchapp.util.TimeUtils
import java.time.LocalDate

private enum class TaskTab { OPEN, DONE }

@Composable
fun TasksScreen(
    viewModel: CatchViewModel,
    onOpenTask: (Long) -> Unit,
    onAddTask: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val tasks by viewModel.allTasks.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(TaskTab.OPEN) }

    val open = tasks.filter { it.status == TaskStatus.OPEN }
    val done = tasks.filter { it.status == TaskStatus.DONE }.sortedByDescending { it.completedAt ?: 0L }
    val today = LocalDate.now()
    val startToday = TimeUtils.startOfDay(today)
    val startTomorrow = TimeUtils.startOfDay(today.plusDays(1))
    val regular = open.filter { !it.waitingOn }
    val waiting = remember(open) {
        open.filter { it.waitingOn }
            .sortedWith(compareBy<TaskEntity> { it.dueAt ?: Long.MAX_VALUE }.thenBy { it.createdAt })
    }

    val overdue = remember(regular, startToday) {
        regular.filter { it.dueAt != null && it.dueAt < startToday }.sortedBy { it.dueAt }
    }
    val dueToday = remember(regular, startToday, startTomorrow) {
        regular.filter { it.dueAt != null && it.dueAt >= startToday && it.dueAt < startTomorrow }.sortedBy { it.dueAt }
    }
    val upcoming = remember(regular, startTomorrow) {
        regular.filter { it.dueAt != null && it.dueAt >= startTomorrow }.sortedBy { it.dueAt }
    }
    val anytime = remember(regular) {
        regular.filter { it.dueAt == null }.sortedByDescending { it.createdAt }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            Box(modifier = Modifier.fillMaxWidth()) {
                ScreenTitle(
                    title = "Tasks",
                    kicker = "NOTES WITH A NEXT STEP",
                    subtitle = "No projects. No backlog score. Just the next things.",
                    modifier = Modifier.padding(end = 62.dp),
                )
                Surface(
                    onClick = onAddTask,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(52.dp),
                    shape = CircleShape,
                    color = Moss,
                    contentColor = White,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add a task", modifier = Modifier.size(26.dp))
                    }
                }
            }
        }

        item(key = "tabs") {
            TaskTabs(
                tab = tab,
                openCount = open.size,
                doneCount = done.size,
                onSelect = { tab = it },
            )
        }

        if (tab == TaskTab.OPEN) {
            if (open.isEmpty()) {
                item(key = "empty_open") {
                    CatchCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.TaskAlt,
                            title = "Nothing on the list.",
                            body = "When something needs doing, add it here. It can be as small as “call the dentist.”",
                            actionLabel = "Add a task",
                            onAction = onAddTask,
                        )
                    }
                }
            } else {
                if (overdue.isNotEmpty()) {
                    item(key = "overdue_header") { SectionHeader("STILL HERE") }
                    item(key = "overdue") {
                        TaskGroupCard(
                            tasks = overdue,
                            is24Hour = is24Hour,
                            onToggle = { viewModel.completeTask(it) },
                            onClick = onOpenTask,
                        )
                    }
                }
                if (dueToday.isNotEmpty()) {
                    item(key = "today_header") { SectionHeader("TODAY") }
                    item(key = "today") {
                        TaskGroupCard(
                            tasks = dueToday,
                            is24Hour = is24Hour,
                            onToggle = { viewModel.completeTask(it) },
                            onClick = onOpenTask,
                        )
                    }
                }
                if (upcoming.isNotEmpty()) {
                    item(key = "upcoming_header") { SectionHeader("UPCOMING") }
                    item(key = "upcoming") {
                        TaskGroupCard(
                            tasks = upcoming,
                            is24Hour = is24Hour,
                            onToggle = { viewModel.completeTask(it) },
                            onClick = onOpenTask,
                        )
                    }
                }
                if (anytime.isNotEmpty()) {
                    item(key = "anytime_header") { SectionHeader("ANYTIME") }
                    item(key = "anytime") {
                        TaskGroupCard(
                            tasks = anytime,
                            is24Hour = is24Hour,
                            onToggle = { viewModel.completeTask(it) },
                            onClick = onOpenTask,
                        )
                    }
                }
                if (waiting.isNotEmpty()) {
                    item(key = "waiting_header") { SectionHeader("WAITING ON") }
                    item(key = "waiting") {
                        TaskGroupCard(
                            tasks = waiting,
                            is24Hour = is24Hour,
                            onToggle = { viewModel.completeTask(it) },
                            onClick = onOpenTask,
                        )
                    }
                    item(key = "waiting_hint") {
                        Text(
                            text = "These move at someone else’s pace. Check them when the follow-up comes, or tap the circle when it’s handled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                item(key = "footer") {
                    Text(
                        text = "You can leave the rest for later.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            if (done.isEmpty()) {
                item(key = "empty_done") {
                    CatchCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        EmptyState(
                            icon = Icons.Rounded.TaskAlt,
                            title = "Nothing finished yet.",
                            body = "That’s okay. A slow day still counts. When you finish something, it will rest here.",
                        )
                    }
                }
            } else {
                item(key = "done_list") {
                    TaskGroupCard(
                        tasks = done,
                        is24Hour = is24Hour,
                        onToggle = { viewModel.reopenTask(it) },
                        onClick = onOpenTask,
                    )
                }
                item(key = "done_footer") {
                    Text(
                        text = "Finished things stay here quietly. They are not a score.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskTabs(
    tab: TaskTab,
    openCount: Int,
    doneCount: Int,
    onSelect: (TaskTab) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = PaperDeep,
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            TaskTabButton(
                label = if (openCount == 0) "Open" else "Open · $openCount",
                selected = tab == TaskTab.OPEN,
                onClick = { onSelect(TaskTab.OPEN) },
                modifier = Modifier.weight(1f),
            )
            TaskTabButton(
                label = if (doneCount == 0) "Done" else "Done · $doneCount",
                selected = tab == TaskTab.DONE,
                onClick = { onSelect(TaskTab.DONE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TaskTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (selected) Card else Color.Transparent,
        contentColor = if (selected) Ink else InkSoft,
        shadowElevation = if (selected) 1.dp else 0.dp,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(vertical = 11.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Ink else InkSoft,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TaskGroupCard(
    tasks: List<TaskEntity>,
    is24Hour: Boolean,
    onToggle: (Long) -> Unit,
    onClick: (Long) -> Unit,
) {
    CatchCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Column {
            tasks.forEachIndexed { index, task ->
                TaskRow(
                    task = task,
                    is24Hour = is24Hour,
                    onToggle = { onToggle(task.id) },
                    onClick = { onClick(task.id) },
                )
                if (index < tasks.lastIndex) SoftDivider(Modifier.padding(start = 48.dp))
            }
        }
    }
}
