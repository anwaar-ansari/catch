package com.anwaa.catchapp.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardVoice
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anwaa.catchapp.capture.CaptureModes
import com.anwaa.catchapp.data.IncomingAttachment
import com.anwaa.catchapp.reminders.Notifications
import com.anwaa.catchapp.ui.CaptureDraft
import com.anwaa.catchapp.ui.components.CatchCard
import com.anwaa.catchapp.ui.components.PillChip
import com.anwaa.catchapp.ui.components.PrimaryButton
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.LineStrong
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.ui.theme.White
import com.anwaa.catchapp.util.TimeUtils
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private enum class DueChoice { TODAY, TOMORROW, NONE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureSheet(
    initialMode: String,
    onDismiss: () -> Unit,
    onSave: (CaptureDraft) -> Unit,
    quietAdjusted: (Long) -> Long = { it },
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var body by rememberSaveable { mutableStateOf("") }
    var asTask by rememberSaveable { mutableStateOf(false) }
    var dueChoice by rememberSaveable { mutableStateOf(DueChoice.TODAY) }
    var reminderOn by rememberSaveable { mutableStateOf(false) }
    var photoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var voiceNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var didAutoLaunch by rememberSaveable { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(Notifications.hasPermission(context)) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = granted
    }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.hasPermission(context)) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else {
            notificationsAllowed = Notifications.hasPermission(context)
        }
    }

    var recordedFile by remember { mutableStateOf<File?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }

    fun startRecording() {
        if (isRecording) return
        runCatching {
            val dir = File(context.cacheDir, "voice_drafts").apply { mkdirs() }
            val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
            val newRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            newRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            newRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            newRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            newRecorder.setAudioEncodingBitRate(128_000)
            newRecorder.setAudioSamplingRate(44_100)
            newRecorder.setOutputFile(file.absolutePath)
            newRecorder.prepare()
            newRecorder.start()
            recorder = newRecorder
            recordingFile = file
            recordedFile = null
            recordingSeconds = 0
            isRecording = true
            voiceNotice = null
        }.onFailure {
            runCatching { recorder?.release() }
            recorder = null
            isRecording = false
            recordingFile?.delete()
            recordingFile = null
            voiceNotice = "Couldn’t start recording. Check that no other app is using the microphone."
        }
    }

    fun stopRecording() {
        if (!isRecording) return
        val active = recorder
        val file = recordingFile
        recorder = null
        isRecording = false
        val stoppedCleanly = runCatching { active?.stop() }.isSuccess
        runCatching { active?.release() }
        if (stoppedCleanly && file != null && file.exists() && file.length() > 0L) {
            recordedFile = file
        } else {
            file?.delete()
            recordingFile = null
            voiceNotice = "That recording was too short to keep. Try holding on a little longer."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            voiceNotice = "Microphone access is off, so Catch can’t record a voice note. Voice typing can still work without it."
        }
    }

    fun requestRecording() {
        if (isRecording) {
            stopRecording()
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startRecording()
        } else {
            runCatching { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                .onFailure { voiceNotice = "Microphone access isn’t available on this phone." }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1_000L)
                if (isRecording) recordingSeconds += 1
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    // The system recognizer is launched via an ActivityResult so we can read its text result
    // reliably across devices, without asking for the microphone permission ourselves.
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                body = if (body.isBlank()) spoken else body.trimEnd() + " " + spoken
                voiceNotice = null
            }
        }
    }

    fun startSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Catch a thought")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { speechLauncher.launch(intent) }
            .onFailure { voiceNotice = "Voice typing isn’t available on this phone. You can still type it." }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) photoUri = uri
    }

    fun pickPhoto() {
        runCatching {
            photoLauncher.launch(
                androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    LaunchedEffect(Unit) {
        if (!didAutoLaunch) {
            didAutoLaunch = true
            when (initialMode) {
                CaptureModes.VOICE -> requestRecording()
                CaptureModes.PHOTO -> pickPhoto()
            }
        }
    }

    val source = when (initialMode) {
        CaptureModes.VOICE -> "Voice"
        CaptureModes.PHOTO -> "Photo"
        else -> "Catch"
    }
    val dueDate = when (dueChoice) {
        DueChoice.TODAY -> LocalDate.now()
        DueChoice.TOMORROW -> LocalDate.now().plusDays(1)
        DueChoice.NONE -> null
    }
    val reminderPreview = dueDate?.let { quietAdjusted(TimeUtils.nextDefaultReminder(it)) }
    val reminderDayPrefix = reminderPreview?.let { preview ->
        val previewDate = TimeUtils.localDate(preview)
        if (previewDate == dueDate) "" else TimeUtils.formatDayLabel(preview, includeWeekdayWithinWeek = false).lowercase() + " "
    }.orEmpty()
    val canSave = body.isNotBlank() || photoUri != null || recordedFile != null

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
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
        ) {
            Text(
                text = "What’s on your mind?",
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
                fontFamily = com.anwaa.catchapp.ui.theme.CatchSerif,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Type or say whatever it is. You can tidy it later.",
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
            )
            Spacer(Modifier.height(16.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Card,
                border = BorderStroke(1.dp, Line),
            ) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(modifier = Modifier.weight(1f).heightIn(min = 92.dp, max = 190.dp)) {
                            if (body.isEmpty()) {
                                Text(
                                    text = "Type it, say it, or attach a photo…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Muted,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                            BasicTextField(
                                value = body,
                                onValueChange = { body = it },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
                                cursorBrush = SolidColor(Moss),
                            )
                        }
                        IconButton(
                            onClick = { requestRecording() },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isRecording) Moss else Sage),
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isRecording) "Stop recording" else "Record a voice note",
                                tint = if (isRecording) White else Moss,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = { startSpeech() },
                            shape = RoundedCornerShape(50),
                            color = PaperDeep,
                            contentColor = InkSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.KeyboardVoice, contentDescription = null, modifier = Modifier.size(15.dp), tint = InkSoft)
                                Text("Voice typing", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                            }
                        }
                        Surface(
                            onClick = { pickPhoto() },
                            shape = RoundedCornerShape(50),
                            color = PaperDeep,
                            contentColor = InkSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkSoft)
                                Text("Add photo", style = MaterialTheme.typography.labelSmall, color = InkSoft)
                            }
                        }
                    }
                    if (isRecording) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Sage,
                            contentColor = Moss,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Moss),
                                )
                                Text(
                                    text = "Recording · ${formatRecordDuration(recordingSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Moss,
                                )
                            }
                        }
                    }
                    if (recordedFile != null && !isRecording) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Sage,
                            contentColor = Moss,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 11.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Voice note attached · ${formatRecordDuration(recordingSeconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Moss,
                                )
                                IconButton(
                                    onClick = {
                                        recordedFile?.delete()
                                        recordedFile = null
                                        recordingFile = null
                                    },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove voice note", tint = Moss, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                    if (photoUri != null || isRecording) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (isRecording) {
                                Text(
                                    text = "Tap the square to stop.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Muted,
                                )
                            }
                            if (photoUri != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Sage,
                                    contentColor = Moss,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 11.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Photo attached", style = MaterialTheme.typography.labelSmall, color = Moss)
                                        IconButton(
                                            onClick = { photoUri = null },
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Moss, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (voiceNotice != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = voiceNotice.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSoft,
                )
            }

            Spacer(Modifier.height(16.dp))
            CaptureModeToggle(
                asTask = asTask,
                onSelect = { asTask = it },
            )

            AnimatedVisibility(visible = asTask) {
                Column {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "WHEN?",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillChip("Today", dueChoice == DueChoice.TODAY, {
                            dueChoice = DueChoice.TODAY
                        })
                        PillChip("Tomorrow", dueChoice == DueChoice.TOMORROW, {
                            dueChoice = DueChoice.TOMORROW
                        })
                        PillChip("No date", dueChoice == DueChoice.NONE, {
                            dueChoice = DueChoice.NONE
                            reminderOn = false
                        })
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = if (dueChoice == DueChoice.NONE) PaperDeep.copy(alpha = 0.5f) else Card,
                        border = BorderStroke(1.dp, Line),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Remind me",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (dueChoice == DueChoice.NONE) Muted else Ink,
                                )
                                Text(
                                    text = if (dueChoice == DueChoice.NONE) {
                                        "Add a date first"
                                    } else {
                                        "One reminder ${reminderDayPrefix}around ${TimeUtils.formatTime(reminderPreview ?: 0L, is24Hour = false)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Muted,
                                )
                            }
                            Switch(
                                checked = reminderOn,
                                onCheckedChange = { on ->
                                    if (dueChoice == DueChoice.NONE) dueChoice = DueChoice.TODAY
                                    if (on) ensureNotificationPermission()
                                    reminderOn = on
                                },
                                enabled = dueChoice != DueChoice.NONE || !reminderOn,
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
                    if (asTask && reminderOn && !notificationsAllowed) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Notifications are off for Catch, so this reminder won’t show until you turn them on in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = if (asTask) "Catch it + add task" else "Catch it",
                onClick = {
                    val dueAt = when {
                        dueDate == null -> null
                        else -> TimeUtils.at(dueDate, 9, 0)
                    }
                    val remindAt = if (asTask && reminderOn && dueDate != null) reminderPreview else null
                    val photoAttachment = photoUri?.let { uri ->
                        IncomingAttachment(
                            uri = uri,
                            mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "image/*",
                        )
                    }
                    val audioAttachment = recordedFile
                        ?.takeIf { it.exists() && it.length() > 0L }
                        ?.let { file ->
                            IncomingAttachment(
                                uri = Uri.fromFile(file),
                                mimeType = "audio/mp4",
                                displayName = "Voice note.m4a",
                                localFile = file,
                            )
                        }
                    onSave(
                        CaptureDraft(
                            body = body.trim(),
                            source = if (audioAttachment != null) "Voice" else source,
                            incomingAttachments = listOfNotNull(photoAttachment, audioAttachment),
                            asTask = asTask,
                            dueAt = dueAt,
                            remindAt = remindAt,
                            focusToday = asTask && dueChoice == DueChoice.TODAY,
                        )
                    )
                    onDismiss()
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = Icons.Rounded.Add,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = "Saved on this phone. Nothing is uploaded unless you use the assistant.",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatRecordDuration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun CaptureModeToggle(
    asTask: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = PaperDeep,
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            CaptureToggleOption(
                text = "Just a note",
                icon = Icons.Rounded.KeyboardVoice,
                selected = !asTask,
                onClick = { onSelect(false) },
                modifier = Modifier.weight(1f),
            )
            CaptureToggleOption(
                text = "Note + task",
                icon = Icons.Rounded.Add,
                selected = asTask,
                onClick = { onSelect(true) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CaptureToggleOption(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
        Row(
            modifier = Modifier.padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) Moss else InkSoft, modifier = Modifier.size(17.dp))
            Spacer(Modifier.size(6.dp))
            Text(text = text, style = MaterialTheme.typography.labelMedium, color = if (selected) Ink else InkSoft)
        }
    }
}
