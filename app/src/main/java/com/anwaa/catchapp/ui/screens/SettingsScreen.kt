package com.anwaa.catchapp.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anwaa.catchapp.BuildConfig
import com.anwaa.catchapp.reminders.Notifications
import com.anwaa.catchapp.ui.CatchViewModel
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.InlineNotice
import com.anwaa.catchapp.ui.components.PrimaryButton
import com.anwaa.catchapp.ui.components.QuietHoursRow
import com.anwaa.catchapp.ui.components.SectionHeader
import com.anwaa.catchapp.ui.components.SoftIconButton
import com.anwaa.catchapp.ui.components.SourceTag
import com.anwaa.catchapp.ui.components.TagTone
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.CatchSerif
import com.anwaa.catchapp.ui.theme.Error
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.LineStrong
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.MossSoft
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.ui.theme.Terracotta
import com.anwaa.catchapp.ui.theme.White
import com.anwaa.catchapp.util.CalendarGlance
import com.anwaa.catchapp.util.TimeUtils
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: CatchViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val prefs by viewModel.prefsState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiSettingsState.collectAsStateWithLifecycle()
    val resumeTick by viewModel.resumeTick.collectAsStateWithLifecycle()
    val notificationsOn = remember(resumeTick) { Notifications.hasPermission(context) }
    val calendarOn = remember(resumeTick) { CalendarGlance.hasPermission(context) }
    val exactAlarmsOn = remember(resumeTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: true
        } else {
            true
        }
    }

    var showQuietStartPicker by rememberSaveable { mutableStateOf(false) }
    var showQuietEndPicker by rememberSaveable { mutableStateOf(false) }
    var showBriefPicker by rememberSaveable { mutableStateOf(false) }
    var showEveningPicker by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportName by rememberSaveable { mutableStateOf("") }
    var importPassphrase by rememberSaveable { mutableStateOf("") }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var exportPassphrase by rememberSaveable { mutableStateOf("") }
    var exportPassphraseConfirm by rememberSaveable { mutableStateOf("") }
    var exportError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }

    var aiEnabled by rememberSaveable { mutableStateOf(aiState.enabled) }
    var aiAuto by rememberSaveable { mutableStateOf(aiState.autoProcess) }
    var aiBaseUrl by rememberSaveable { mutableStateOf(aiState.baseUrl) }
    var aiChatModel by rememberSaveable { mutableStateOf(aiState.chatModel) }
    var aiTranscribeModel by rememberSaveable { mutableStateOf(aiState.transcriptionModel) }
    var aiKeyInput by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(aiState) {
        aiEnabled = aiState.enabled
        aiAuto = aiState.autoProcess
        aiBaseUrl = aiState.baseUrl
        aiChatModel = aiState.chatModel
        aiTranscribeModel = aiState.transcriptionModel
        aiKeyInput = ""
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri, pendingExportPassphrase)
        pendingExportPassphrase = null
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
            pendingImportName = uri.lastPathSegment?.substringAfterLast('/') ?: "backup"
            importPassphrase = ""
        }
    }

    fun launchExport(passphrase: String?) {
        pendingExportPassphrase = passphrase
        val name = "catch-backup-${LocalDate.now()}.zip"
        runCatching { exportLauncher.launch(name) }
            .onFailure { pendingExportPassphrase = null }
    }
    val keepImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importKeep(uri)
    }
    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onAppResumed()
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onAppResumed()
    }

    fun openExactAlarmSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    )
                }
            }
    }

    fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                    )
                }
            }
    }

    fun enableNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.hasPermission(context)) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                .onFailure { openNotificationSettings() }
        } else {
            openNotificationSettings()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "top") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SoftIconButton(Icons.Rounded.ArrowBack, "Back", onBack)
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSoft,
                )
                Spacer(Modifier.size(44.dp))
            }
        }

        item(key = "title") {
            Text(
                text = "Make Catch\nfit your week.",
                style = MaterialTheme.typography.displaySmall,
                color = Ink,
                fontFamily = CatchSerif,
            )
        }

        item(key = "ai_header") { SectionHeader("SMART ASSISTANT", modifier = Modifier.padding(top = 4.dp)) }
        item(key = "ai_card") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                color = Sage.copy(alpha = 0.42f),
                borderColor = Line.copy(alpha = 0.7f),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Moss, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.size(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use the assistant", style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(
                                text = when {
                                    aiState.hasKey && aiEnabled -> "On. Key saved on this phone."
                                    aiState.hasKey -> "Off. Your key is still saved."
                                    else -> "Off. Add a key below to turn it on."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        }
                        Switch(
                            checked = aiEnabled,
                            onCheckedChange = { aiEnabled = it },
                            colors = catchSwitchColors(),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tidy new captures", style = MaterialTheme.typography.titleSmall, color = Ink)
                            Text(
                                text = "Transcribe voice notes and tidy new captures in the background.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        }
                        Switch(
                            checked = aiAuto,
                            onCheckedChange = { aiAuto = it },
                            enabled = aiEnabled,
                            colors = catchSwitchColors(),
                        )
                    }
                    OutlinedTextField(
                        value = aiKeyInput,
                        onValueChange = { aiKeyInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("API key") },
                        placeholder = {
                            Text(if (aiState.hasKey) "Saved — leave blank to keep" else "sk-…")
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    OutlinedTextField(
                        value = aiBaseUrl,
                        onValueChange = { aiBaseUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Base URL") },
                        supportingText = { Text("OpenAI-compatible. Usually ends in /v1.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Ink),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    OutlinedTextField(
                        value = aiChatModel,
                        onValueChange = { aiChatModel = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Tidy-up model") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    OutlinedTextField(
                        value = aiTranscribeModel,
                        onValueChange = { aiTranscribeModel = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Transcription model") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    Text(
                        text = "Only notes the assistant processes leave this phone. They go straight to the provider you set up here; there’s no Catch server in between.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                    if (aiEnabled && !aiState.hasKey && aiKeyInput.isBlank()) {
                        Text(
                            text = "Add an API key, then save to turn the assistant on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Terracotta,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PrimaryButton(
                            text = "Save assistant",
                            onClick = {
                                viewModel.saveAiSettings(
                                    enabled = aiEnabled,
                                    autoProcess = aiAuto,
                                    baseUrl = aiBaseUrl,
                                    chatModel = aiChatModel,
                                    transcriptionModel = aiTranscribeModel,
                                    apiKeyInput = aiKeyInput.takeIf { it.isNotBlank() },
                                )
                                aiKeyInput = ""
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (aiState.hasKey) {
                            Surface(
                                onClick = {
                                    viewModel.clearAiKey()
                                    aiKeyInput = ""
                                },
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                contentColor = InkSoft,
                            ) {
                                Text(
                                    text = "Remove key",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkSoft,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "ai_note") {
            Text(
                text = "The assistant only adds a task when the note clearly says you’ll do it, and it’s confident. It won’t change your original words or audio.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "reminders_header") { SectionHeader("REMINDERS") }
        item(key = "reminders_card") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Column {
                    SettingsActionRow(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "Notifications",
                        subtitle = if (notificationsOn) "On. Reminders can reach you." else "Off. Turn them on so reminders can arrive.",
                        actionLabel = if (notificationsOn) "Manage" else "Turn on",
                        onAction = { enableNotifications() },
                    )
                    com.anwaa.catchapp.ui.components.SoftDivider(Modifier.padding(start = 44.dp))
                    SettingsActionRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Exact reminder timing",
                        subtitle = if (exactAlarmsOn) "On. Reminders arrive at the time you picked." else "Off. Android may delay a reminder a little.",
                        actionLabel = if (exactAlarmsOn) null else "Allow",
                        onAction = if (exactAlarmsOn) null else ({ openExactAlarmSettings() }),
                    )
                    com.anwaa.catchapp.ui.components.SoftDivider(Modifier.padding(start = 44.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quiet hours", style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(
                                text = "Reminders that fall in this window wait until it ends.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        }
                        Switch(
                            checked = prefs.quietHoursEnabled,
                            onCheckedChange = viewModel::setQuietHoursEnabled,
                            colors = catchSwitchColors(),
                        )
                    }
                    if (prefs.quietHoursEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuietHoursRow(
                                label = "Starts",
                                time = TimeUtils.formatMinuteOfDay(prefs.quietStartMinute, is24Hour),
                                onClick = { showQuietStartPicker = true },
                            )
                            QuietHoursRow(
                                label = "Ends",
                                time = TimeUtils.formatMinuteOfDay(prefs.quietEndMinute, is24Hour),
                                onClick = { showQuietEndPicker = true },
                            )
                        }
                    }
                }
            }
        }
        item(key = "quiet_note") {
            Text(
                text = "Today’s three stays at three. Reminders only appear for tasks where you set one.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "daily_header") { SectionHeader("DAILY RHYTHM", modifier = Modifier.padding(top = 8.dp)) }
        item(key = "daily_card") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Morning brief", style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(
                                text = "A short reminder with Today’s three.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        }
                        Switch(
                            checked = prefs.dailyBriefEnabled,
                            onCheckedChange = { checked ->
                                if (checked && !notificationsOn) enableNotifications()
                                viewModel.setDailyBriefEnabled(checked)
                            },
                            colors = catchSwitchColors(),
                        )
                    }
                    if (prefs.dailyBriefEnabled) {
                        QuietHoursRow(
                            label = "Send at",
                            time = TimeUtils.formatMinuteOfDay(prefs.dailyBriefMinute, is24Hour),
                            onClick = { showBriefPicker = true },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    com.anwaa.catchapp.ui.components.SoftDivider(Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Evening brain dump", style = MaterialTheme.typography.titleMedium, color = Ink)
                            Text(
                                text = "One nudge to empty your head before bed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        }
                        Switch(
                            checked = prefs.eveningPromptEnabled,
                            onCheckedChange = { checked ->
                                if (checked && !notificationsOn) enableNotifications()
                                viewModel.setEveningPromptEnabled(checked)
                            },
                            colors = catchSwitchColors(),
                        )
                    }
                    if (prefs.eveningPromptEnabled) {
                        QuietHoursRow(
                            label = "Send at",
                            time = TimeUtils.formatMinuteOfDay(prefs.eveningPromptMinute, is24Hour),
                            onClick = { showEveningPicker = true },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
        item(key = "daily_note") {
            Text(
                text = if (notificationsOn) {
                    "Both are off unless you turn them on. They use the reminders channel above."
                } else {
                    "Turn on notifications under Reminders first if you want these to arrive."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "calendar_header") { SectionHeader("CALENDAR", modifier = Modifier.padding(top = 8.dp)) }
        item(key = "calendar_card") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show today’s events", style = MaterialTheme.typography.titleMedium, color = Ink)
                        Text(
                            text = "Catch reads today’s calendar and adds a small glance to the Today screen. It never adds or edits events.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                    if (calendarOn) {
                        SourceTag(text = "On", tone = TagTone.Lime)
                    } else {
                        Surface(
                            onClick = {
                                runCatching { calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR) }
                            },
                            shape = RoundedCornerShape(50),
                            color = Moss,
                            contentColor = White,
                        ) {
                            Text(
                                text = "Allow",
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = White,
                            )
                        }
                    }
                }
            }
        }

        item(key = "catch_header") { SectionHeader("WAYS TO CATCH", modifier = Modifier.padding(top = 4.dp)) }
        item(key = "catch_card") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                color = Sage.copy(alpha = 0.6f),
                borderColor = Color.Transparent,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TipRow(Icons.Rounded.ChatBubbleOutline, "From WhatsApp", "Long-press a message or voice note → Share → Catch.")
                    TipRow(Icons.Rounded.Widgets, "From the home screen", "Add the Catch widget for one-tap Type, Talk, and Photo.")
                    TipRow(Icons.Rounded.Schedule, "From Quick Settings", "Edit your tiles and add Catch for a shortcut from anywhere.")
                }
            }
        }

        item(key = "data_header") { SectionHeader("YOUR DATA", modifier = Modifier.padding(top = 4.dp)) }
        item(key = "data_card") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "A backup is one zip with your notes, tasks, and attachments. Keep it somewhere you trust.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                    Text(
                        text = if (prefs.lastBackupAt > 0L) {
                            "Last backup: ${TimeUtils.formatDayLabel(prefs.lastBackupAt, includeWeekdayWithinWeek = false)} · ${TimeUtils.formatTime(prefs.lastBackupAt, is24Hour)}"
                        } else {
                            "No backup yet."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                    )
                    PrimaryButton(
                        text = "Export backup",
                        onClick = {
                            exportPassphrase = ""
                            exportPassphraseConfirm = ""
                            exportError = null
                            showExportDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlineButton(
                        text = "Restore from backup",
                        onClick = {
                            runCatching { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
                        },
                    )
                    OutlineButton(
                        text = "Import from Google Keep (.zip)",
                        onClick = {
                            runCatching { keepImportLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
                        },
                    )
                    Text(
                        text = "Keep import reads text from a Google Takeout zip. Photos and drawings aren’t brought over.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                    com.anwaa.catchapp.ui.components.SoftDivider()
                    Surface(
                        onClick = { viewModel.loadExamples() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                    ) {
                        Text(
                            text = "Add an example day",
                            modifier = Modifier.padding(vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Moss,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Surface(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                    ) {
                        Text(
                            text = "Clear everything",
                            modifier = Modifier.padding(vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Error,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item(key = "about_header") { SectionHeader("ABOUT", modifier = Modifier.padding(top = 4.dp)) }
        item(key = "about") {
            CatchCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
                color = PaperDeep.copy(alpha = 0.55f),
                borderColor = Color.Transparent,
            ) {
                Column {
                    Text("Catch", style = MaterialTheme.typography.headlineSmall, color = Ink, fontFamily = CatchSerif)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}. Built for one person, stored on this phone, with no Catch account or analytics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "If Catch starts to feel like another job, turn a feature off. It’s supposed to make your week lighter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }
        }
    }

    if (showQuietStartPicker) {
        QuietTimeDialog(
            title = "Quiet hours start",
            initialMinute = prefs.quietStartMinute,
            is24Hour = is24Hour,
            onDismiss = { showQuietStartPicker = false },
            onConfirm = {
                viewModel.setQuietStart(it)
                showQuietStartPicker = false
            },
        )
    }
    if (showQuietEndPicker) {
        QuietTimeDialog(
            title = "Quiet hours end",
            initialMinute = prefs.quietEndMinute,
            is24Hour = is24Hour,
            onDismiss = { showQuietEndPicker = false },
            onConfirm = {
                viewModel.setQuietEnd(it)
                showQuietEndPicker = false
            },
        )
    }

    if (showBriefPicker) {
        QuietTimeDialog(
            title = "Morning brief time",
            initialMinute = prefs.dailyBriefMinute,
            is24Hour = is24Hour,
            onDismiss = { showBriefPicker = false },
            onConfirm = {
                viewModel.setDailyBriefMinute(it)
                showBriefPicker = false
            },
        )
    }
    if (showEveningPicker) {
        QuietTimeDialog(
            title = "Evening brain dump time",
            initialMinute = prefs.eveningPromptMinute,
            is24Hour = is24Hour,
            onDismiss = { showEveningPicker = false },
            onConfirm = {
                viewModel.setEveningPromptMinute(it)
                showEveningPicker = false
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Clear everything?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = CatchSerif,
                )
            },
            text = {
                Text(
                    text = "This removes every note, task, and attachment from this phone. It cannot be undone. Export a backup first if you want to keep them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    viewModel.clearAllData()
                }) {
                    Text("Clear everything", color = Error, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Keep my stuff", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Export backup",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = CatchSerif,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Add a passphrase to encrypt the zip, or export it as a plain zip you can open yourself.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft,
                    )
                    OutlinedTextField(
                        value = exportPassphrase,
                        onValueChange = {
                            exportPassphrase = it
                            exportError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Passphrase (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    OutlinedTextField(
                        value = exportPassphraseConfirm,
                        onValueChange = {
                            exportPassphraseConfirm = it
                            exportError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Repeat passphrase") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                    if (exportError != null) {
                        Text(
                            text = exportError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        exportPassphrase.length < 6 -> exportError = "Use at least 6 characters, or choose No encryption."
                        exportPassphrase != exportPassphraseConfirm -> exportError = "The two passphrases don't match."
                        else -> {
                            val pass = exportPassphrase
                            showExportDialog = false
                            launchExport(pass)
                        }
                    }
                }) {
                    Text("Encrypt & export", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    launchExport(null)
                }) {
                    Text("No encryption", color = InkSoft, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }

    val uriToImport = pendingImportUri
    if (uriToImport != null) {
        AlertDialog(
            onDismissRequest = {
                pendingImportUri = null
                importPassphrase = ""
            },
            containerColor = Paper,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Restore this backup?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink,
                    fontFamily = CatchSerif,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This replaces the notes, tasks, and attachments currently on this phone with the contents of “$pendingImportName”.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft,
                    )
                    OutlinedTextField(
                        value = importPassphrase,
                        onValueChange = { importPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Passphrase (only if encrypted)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(20.dp),
                        colors = catchFieldColors(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = uriToImport
                    val pass = importPassphrase.takeIf { it.isNotBlank() }
                    pendingImportUri = null
                    importPassphrase = ""
                    viewModel.importBackup(uri, pass)
                }) {
                    Text("Restore", color = Moss, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingImportUri = null
                    importPassphrase = ""
                }) {
                    Text("Cancel", color = InkSoft, style = MaterialTheme.typography.labelLarge)
                }
            },
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Moss, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
        if (actionLabel != null && onAction != null) {
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                color = MossSoft,
                contentColor = Moss,
            ) {
                Text(
                    text = actionLabel,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Moss,
                )
            }
        }
    }
}

@Composable
private fun TipRow(icon: ImageVector, title: String, body: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .padding(top = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Moss, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.size(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Ink)
            Text(body, style = MaterialTheme.typography.bodySmall, color = InkSoft)
        }
    }
}

@Composable
private fun OutlineButton(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = Card,
        border = BorderStroke(1.dp, LineStrong),
        contentColor = Ink,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(vertical = 15.dp),
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun catchSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = White,
    checkedTrackColor = Moss,
    uncheckedThumbColor = White,
    uncheckedTrackColor = LineStrong,
    uncheckedBorderColor = LineStrong,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietTimeDialog(
    title: String,
    initialMinute: Int,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = is24Hour,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Ink,
                fontFamily = CatchSerif,
            )
        },
        text = {
            TimePicker(
                state = state,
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
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Set", color = Moss, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = InkSoft, style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
