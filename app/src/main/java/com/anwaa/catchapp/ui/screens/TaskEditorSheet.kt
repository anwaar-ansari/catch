package com.anwaa.catchapp.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.anwaa.catchapp.data.Recurrence
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.reminders.Notifications
import com.anwaa.catchapp.ui.TaskEditorRequest
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.PillChip
import com.anwaa.catchapp.ui.components.PrimaryButton
import com.anwaa.catchapp.ui.theme.Error
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.LimeSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.LineStrong
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.MossSoft
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.ui.theme.White
import com.anwaa.catchapp.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private enum class DateChoice { NONE, TODAY, TOMORROW, PICK }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    request: TaskEditorRequest,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String,
        dueAt: Long?,
        remindAt: Long?,
        recurrence: String,
        focusToday: Boolean,
        waitingOn: Boolean,
        waitingFor: String,
    ) -> Unit,
    onDelete: (Long) -> Unit,
    quietAdjusted: (Long) -> Long = { it },
    aiReady: Boolean = false,
    onBreakDown: (String, String, (List<String>?) -> Unit) -> Unit = { _, _, callback -> callback(null) },
    onStartFocus: ((TaskEntity) -> Unit)? = null,
    onPostponeNotToday: (() -> Unit)? = null,
    onPostponeWeekend: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(Notifications.hasPermission(context)) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> notificationsAllowed = granted }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.hasPermission(context)) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else {
            notificationsAllowed = Notifications.hasPermission(context)
        }
    }

    val existing = request.task
    val today = remember { LocalDate.now() }
    val tomorrow = remember { today.plusDays(1) }
    val zone = ZoneId.systemDefault()
    val existingDate = remember(existing) {
        existing?.let { task ->
            (task.dueAt ?: task.remindAt)?.let { TimeUtils.localDate(it, zone) }
        }
    }
    val initialChoice = remember(existing, request) {
        when {
            existingDate == null -> if (request.defaultDueToday) DateChoice.TODAY else DateChoice.NONE
            existingDate == today -> DateChoice.TODAY
            existingDate == tomorrow -> DateChoice.TOMORROW
            existing != null -> DateChoice.PICK
            else -> DateChoice.NONE
        }
    }
    val defaultTodayMinute = remember {
        val millis = quietAdjusted(TimeUtils.nextDefaultReminder(today))
        TimeUtils.localTime(millis).let { it.hour * 60 + it.minute }
    }
    val initialMinute = remember(existing) {
        existing?.remindAt?.let { TimeUtils.localTime(it, zone).let { t -> t.hour * 60 + t.minute } } ?: defaultTodayMinute
    }

    var title by rememberSaveable { mutableStateOf(existing?.title ?: request.presetTitle) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes ?: request.presetNotes) }
    var dateChoice by rememberSaveable { mutableStateOf(initialChoice) }
    var customDateEpochDay by rememberSaveable {
        mutableLongStateOf((existingDate ?: today).toEpochDay())
    }
    var recurrence by rememberSaveable { mutableStateOf(existing?.recurrence ?: Recurrence.NONE) }
    var reminderOn by rememberSaveable { mutableStateOf(existing?.remindAt != null) }
    var reminderMinute by rememberSaveable { mutableIntStateOf(initialMinute) }
    var timeTouched by rememberSaveable { mutableStateOf(existing?.remindAt != null) }
    var focusToday by rememberSaveable {
        mutableStateOf(request.defaultFocusToday || existing?.focusDate == TimeUtils.todayKey())
    }
    var waitingOn by rememberSaveable { mutableStateOf(existing?.waitingOn ?: false) }
    var waitingFor by rememberSaveable { mutableStateOf(existing?.waitingFor ?: "") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var isBreakingDown by remember { mutableStateOf(false) }

    fun selectedDate(): LocalDate? = when (dateChoice) {
        DateChoice.NONE -> null
        DateChoice.TODAY -> today
        DateChoice.TOMORROW -> tomorrow
        DateChoice.PICK -> LocalDate.ofEpochDay(customDateEpochDay)
    }

    fun chooseDate(choice: DateChoice) {
        dateChoice = choice
        if (choice == DateChoice.NONE) reminderOn = false
        if (!timeTouched) {
            reminderMinute = when (choice) {
                DateChoice.TODAY -> defaultTodayMinute
                DateChoice.TOMORROW, DateChoice.PICK -> 9 * 60
                DateChoice.NONE -> reminderMinute
            }
        }
    }

    fun effectiveReminderFor(date: LocalDate, minute: Int): Long {
        val hour = minute / 60
        val min = minute % 60
        var candidate = TimeUtils.at(date, hour, min, zone)
        if (candidate <= System.currentTimeMillis()) {
            candidate = TimeUtils.at(date.plusDays(1), hour, min, zone)
        }
        return quietAdjusted(candidate)
    }

    val chosenDate = selectedDate()
    val previewRemindAt = if (reminderOn) chosenDate?.let { effectiveReminderFor(it, reminderMinute) } else null
    val previewDay = previewRemindAt?.let { millis ->
        val previewDate = TimeUtils.localDate(millis, zone)
        if (previewDate == chosenDate) "" else when {
            previewDate == today -> "today "
            previewDate == tomorrow -> "tomorrow "
            else -> TimeUtils.formatDayLabel(millis, zone, includeWeekdayWithinWeek = false).lowercase() + " "
        }
    }.orEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Paper,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
        ) {
            Text(
                text = if (existing == null) "Add a task" else "Edit task",
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
                fontFamily = com.anwaa.catchapp.ui.theme.CatchSerif,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Keep it small enough to start.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Task") },
                placeholder = { Text("Call the dentist") },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(color = Ink),
                shape = RoundedCornerShape(20.dp),
                colors = catchFieldColors(),
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("A little detail (optional)") },
                minLines = 2,
                maxLines = 8,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                shape = RoundedCornerShape(20.dp),
                colors = catchFieldColors(),
            )

            if ((existing != null && existing.status == "OPEN" && onStartFocus != null) || aiReady) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!waitingOn && existing != null && existing.status == "OPEN" && onStartFocus != null) {
                        Surface(
                            onClick = { onStartFocus(existing) },
                            shape = RoundedCornerShape(50),
                            color = Moss,
                            contentColor = White,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = White)
                                Text(
                                    text = "Start for 5 minutes",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = White,
                                )
                            }
                        }
                    }
                    if (aiReady) {
                        Surface(
                            onClick = {
                                if (!isBreakingDown && title.isNotBlank()) {
                                    isBreakingDown = true
                                    onBreakDown(title, notes) { steps ->
                                        isBreakingDown = false
                                        if (!steps.isNullOrEmpty()) {
                                            val block = "Small steps:\n" + steps.mapIndexed { index, step -> "${index + 1}. $step" }.joinToString("\n")
                                            notes = if (notes.isBlank()) block else notes.trimEnd() + "\n\n" + block
                                        }
                                    }
                                }
                            },
                            enabled = title.isNotBlank() && !isBreakingDown,
                            shape = RoundedCornerShape(50),
                            color = Sage,
                            contentColor = Moss,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                if (isBreakingDown) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), color = Moss, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp), tint = Moss)
                                }
                                Text(
                                    text = if (isBreakingDown) "Breaking it down…" else "Break it down into tiny steps",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Moss,
                                )
                            }
                        }
                    }
                }
            }

            if (existing != null && existing.status == "OPEN" && !waitingOn &&
                (onPostponeNotToday != null || onPostponeWeekend != null)
            ) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Push it:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                    )
                    if (onPostponeNotToday != null) {
                        PillChip("Not today", selected = false, onClick = onPostponeNotToday)
                    }
                    if (onPostponeWeekend != null) {
                        PillChip("This weekend", selected = false, onClick = onPostponeWeekend)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = if (waitingOn) LimeSoft.copy(alpha = 0.55f) else Paper,
                border = BorderStroke(1.dp, Line),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Waiting on someone?",
                                style = MaterialTheme.typography.titleSmall,
                                color = Ink,
                            )
                            Text(
                                text = if (waitingOn) {
                                    "It’ll move to Waiting on and stay out of Today’s three."
                                } else {
                                    "For things that depend on someone else."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Switch(
                            checked = waitingOn,
                            onCheckedChange = { checked ->
                                waitingOn = checked
                                if (checked) focusToday = false
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = White,
                                checkedTrackColor = Moss,
                                uncheckedThumbColor = White,
                                uncheckedTrackColor = LineStrong,
                                uncheckedBorderColor = LineStrong,
                            ),
                        )
                    }
                    AnimatedVisibility(visible = waitingOn) {
                        Column {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = waitingFor,
                                onValueChange = { waitingFor = it.take(80) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Who or what? (optional)") },
                                placeholder = { Text("Sam · budget numbers") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                                shape = RoundedCornerShape(20.dp),
                                colors = catchFieldColors(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "The date below becomes your follow-up date. If you turn on a reminder, Catch will remind you to check in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            FieldLabel(if (waitingOn) "FOLLOW UP" else "WHEN")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChip("No date", dateChoice == DateChoice.NONE, { chooseDate(DateChoice.NONE) })
                PillChip("Today", dateChoice == DateChoice.TODAY, { chooseDate(DateChoice.TODAY) })
                PillChip("Tomorrow", dateChoice == DateChoice.TOMORROW, { chooseDate(DateChoice.TOMORROW) })
                val pickLabel = if (dateChoice == DateChoice.PICK) {
                    "Pick date · " + java.time.format.DateTimeFormatter.ofPattern("d MMM").format(LocalDate.ofEpochDay(customDateEpochDay))
                } else {
                    "Pick date"
                }
                PillChip(pickLabel, dateChoice == DateChoice.PICK, {
                    showDatePicker = true
                }, leadingIcon = Icons.Rounded.Add)
            }

            Spacer(Modifier.height(14.dp))
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(22.dp),
                color = if (dateChoice == DateChoice.NONE) PaperDeep.copy(alpha = 0.55f) else Paper,
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (waitingOn) "Remind me to follow up" else "Remind me",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (dateChoice == DateChoice.NONE) Muted else Ink,
                            )
                            Text(
                                text = when {
                                    dateChoice == DateChoice.NONE ->
                                        if (waitingOn) "Pick a follow-up day first" else "Pick a day first"
                                    !reminderOn ->
                                        if (waitingOn) "Without a reminder, it will just sit in Waiting on." else "Without a reminder, it will just sit on its day."
                                    else -> {
                                        val verb = if (waitingOn) "Check in" else "Remind me"
                                        "$verb ${previewDay}at ${TimeUtils.formatMinuteOfDay(TimeUtils.localTime(previewRemindAt ?: 0L, zone).let { it.hour * 60 + it.minute }, is24Hour)}"
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Switch(
                            checked = reminderOn,
                            onCheckedChange = {
                                if (dateChoice != DateChoice.NONE) {
                                    if (it) ensureNotificationPermission()
                                    reminderOn = it
                                }
                            },
                            enabled = dateChoice != DateChoice.NONE,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = White,
                                checkedTrackColor = Moss,
                                uncheckedThumbColor = White,
                                uncheckedTrackColor = LineStrong,
                                uncheckedBorderColor = LineStrong,
                                disabledUncheckedTrackColor = Line,
                                disabledCheckedTrackColor = MossSoft,
                            ),
                        )
                    }
                    if (reminderOn && dateChoice != DateChoice.NONE) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PillChip("Morning · 9:00", reminderMinute == 9 * 60, {
                                reminderMinute = 9 * 60
                                timeTouched = true
                            })
                            PillChip("Afternoon · 13:00", reminderMinute == 13 * 60, {
                                reminderMinute = 13 * 60
                                timeTouched = true
                            })
                            PillChip("Evening · 18:00", reminderMinute == 18 * 60, {
                                reminderMinute = 18 * 60
                                timeTouched = true
                            })
                            val isAnchor = reminderMinute == 9 * 60 || reminderMinute == 13 * 60 || reminderMinute == 18 * 60
                            PillChip(
                                text = if (isAnchor) "Custom time" else "Custom · ${TimeUtils.formatMinuteOfDay(reminderMinute, is24Hour)}",
                                selected = !isAnchor,
                                onClick = { showTimePicker = true },
                            )
                        }
                    }
                    if (reminderOn && dateChoice != DateChoice.NONE && !notificationsAllowed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Notifications are off for Catch. Turn them on in Settings so this reminder can reach you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            FieldLabel("REPEAT")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChip("Never", recurrence == Recurrence.NONE, { recurrence = Recurrence.NONE })
                PillChip("Daily", recurrence == Recurrence.DAILY, { recurrence = Recurrence.DAILY })
                PillChip("Weekdays", recurrence == Recurrence.WEEKDAYS, { recurrence = Recurrence.WEEKDAYS })
                PillChip("Weekly", recurrence == Recurrence.WEEKLY, { recurrence = Recurrence.WEEKLY })
            }

            if (!waitingOn) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = Paper,
                    border = BorderStroke(1.dp, Line),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pick for today", style = MaterialTheme.typography.titleSmall, color = Ink)
                            Text(
                                text = if (focusToday) "One of today’s three." else "Keep it out of today’s three.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Switch(
                            checked = focusToday,
                            onCheckedChange = { focusToday = it },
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

            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = if (existing == null) "Add task" else "Save changes",
                onClick = {
                    val date = chosenDate
                    val remindAt = if (reminderOn && date != null) {
                        effectiveReminderFor(date, reminderMinute)
                    } else {
                        null
                    }
                    val dueAt = if (date != null) TimeUtils.at(date, 9, 0, zone) else null
                    onSave(
                        title.trim(),
                        notes.trim(),
                        dueAt,
                        remindAt,
                        recurrence,
                        focusToday && !waitingOn,
                        waitingOn,
                        waitingFor.trim(),
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = if (existing == null) Icons.Rounded.Add else null,
            )

            if (existing != null) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                ) {
                    Text(
                        text = "Delete task",
                        modifier = Modifier.padding(vertical = 13.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Error,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (customDateEpochDay * 86_400_000L),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        customDateEpochDay = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        chooseDate(DateChoice.PICK)
                    }
                    showDatePicker = false
                }) {
                    Text("Choose", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = InkSoft, style = MaterialTheme.typography.labelLarge)
                }
            },
            colors = androidx.compose.material3.DatePickerDefaults.colors(
                containerColor = Paper,
                titleContentColor = InkSoft,
                headlineContentColor = Ink,
                weekdayContentColor = InkSoft,
                subheadContentColor = Ink,
                navigationContentColor = Ink,
                yearContentColor = Ink,
                currentYearContentColor = Moss,
                selectedYearContentColor = White,
                selectedYearContainerColor = Moss,
                dayContentColor = Ink,
                selectedDayContentColor = White,
                selectedDayContainerColor = Moss,
                todayContentColor = Moss,
                todayDateBorderColor = Moss,
            ),
        ) {
            DatePicker(
                state = pickerState,
                colors = androidx.compose.material3.DatePickerDefaults.colors(
                    containerColor = Paper,
                    titleContentColor = InkSoft,
                    headlineContentColor = Ink,
                    weekdayContentColor = InkSoft,
                    subheadContentColor = Ink,
                    navigationContentColor = Ink,
                    yearContentColor = Ink,
                    currentYearContentColor = Moss,
                    selectedYearContentColor = White,
                    selectedYearContainerColor = Moss,
                    dayContentColor = Ink,
                    selectedDayContentColor = White,
                    selectedDayContainerColor = Moss,
                    todayContentColor = Moss,
                    todayDateBorderColor = Moss,
                ),
            )
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = reminderMinute / 60,
            initialMinute = reminderMinute % 60,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Reminder time",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = com.anwaa.catchapp.ui.theme.CatchSerif,
                )
            },
            text = {
                TimePicker(
                    state = timeState,
                    colors = androidx.compose.material3.TimePickerDefaults.colors(
                        clockDialColor = PaperDeep,
                        clockDialSelectedContentColor = White,
                        clockDialUnselectedContentColor = Ink,
                        selectorColor = Moss,
                        containerColor = Paper,
                        timeSelectorSelectedContainerColor = Moss,
                        timeSelectorSelectedContentColor = White,
                        timeSelectorUnselectedContainerColor = PaperDeep,
                        timeSelectorUnselectedContentColor = Ink,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    reminderMinute = timeState.hour * 60 + timeState.minute
                    timeTouched = true
                    reminderOn = true
                    showTimePicker = false
                }) {
                    Text("Set", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = InkSoft, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }

    if (showDeleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Delete this task?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = com.anwaa.catchapp.ui.theme.CatchSerif,
                )
            },
            text = {
                Text(
                    text = "The note it came from stays. Only the task is removed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(existing.id)
                }) {
                    Text("Delete", color = Error, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Keep it", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Muted,
        letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing,
    )
}
