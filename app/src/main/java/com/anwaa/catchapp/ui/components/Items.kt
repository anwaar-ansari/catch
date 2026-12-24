package com.anwaa.catchapp.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anwaa.catchapp.data.AttachmentEntity
import com.anwaa.catchapp.data.AttachmentKind
import com.anwaa.catchapp.data.NoteEntity
import com.anwaa.catchapp.data.Recurrence
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.data.TaskStatus
import com.anwaa.catchapp.ui.theme.CatchSerif
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.util.TimeUtils
import java.time.ZoneId

fun taskScheduleText(
    task: TaskEntity,
    is24Hour: Boolean,
    zone: ZoneId = ZoneId.systemDefault(),
): String? {
    if (task.waitingOn) {
        val parts = mutableListOf<String>()
        parts += if (task.waitingFor.isNotBlank()) task.waitingFor else "Waiting"
        (task.dueAt ?: task.remindAt)?.let { followUp ->
            parts += "follow up ${TimeUtils.formatDayLabel(followUp, zone)}"
        }
        return parts.joinToString(" · ")
    }
    if (task.remindAt != null) return TimeUtils.scheduleLabel(task.remindAt, is24Hour, zone)
    if (task.dueAt != null) return TimeUtils.formatDayLabel(task.dueAt, zone)
    if (task.recurrence != Recurrence.NONE) return Recurrence.label(task.recurrence)
    return null
}

fun noteDateLabel(millis: Long, is24Hour: Boolean, zone: ZoneId = ZoneId.systemDefault()): String {
    val now = System.currentTimeMillis()
    val day = TimeUtils.formatDayLabel(millis, zone)
    return if (day == "Today" || day == "Yesterday") {
        "$day · ${TimeUtils.formatTime(millis, is24Hour, zone)}"
    } else {
        day
    }
}

@Composable
fun TaskRow(
    task: TaskEntity,
    is24Hour: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showNoteThread: Boolean = false,
) {
    val done = task.status == TaskStatus.DONE
    val meta = taskScheduleText(task, is24Hour)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CatchCheck(
            checked = done,
            onCheckedChange = { onToggle() },
            contentDescriptionText = task.title,
        )
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (done) Muted else Ink,
                textDecoration = if (done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!done && meta != null) {
                Spacer(Modifier.size(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    when {
                        task.waitingOn -> Icon(Icons.Rounded.HourglassEmpty, contentDescription = null, tint = Muted, modifier = Modifier.size(13.dp))
                        task.remindAt != null -> Icon(Icons.Rounded.Alarm, contentDescription = null, tint = Muted, modifier = Modifier.size(13.dp))
                        task.recurrence != Recurrence.NONE -> Icon(Icons.Rounded.Repeat, contentDescription = null, tint = Muted, modifier = Modifier.size(13.dp))
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSoft.copy(alpha = 0.9f),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun NoteCard(
    note: NoteEntity,
    is24Hour: Boolean,
    attachments: List<AttachmentEntity> = emptyList(),
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    CatchCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 18.dp,
            vertical = if (compact) 15.dp else 18.dp,
        ),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceTag(text = note.source, tone = sourceTone(note.source))
                    if (note.archivedAt != null) {
                        SourceTag(text = "Archived", tone = TagTone.Paper)
                    }
                    if (note.isPrivate) {
                        SourceTag(text = "Private", tone = TagTone.Paper)
                    }
                    if (note.aiStatus == com.anwaa.catchapp.data.AiStatus.PENDING ||
                        note.aiStatus == com.anwaa.catchapp.data.AiStatus.PROCESSING
                    ) {
                        SourceTag(text = "Tidying…", tone = TagTone.Lime)
                    }
                    if (attachments.isNotEmpty()) {
                        val kind = attachments.first().kind
                        Surface(color = PaperDeep, shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = when (kind) {
                                        AttachmentKind.AUDIO -> Icons.Rounded.Mic
                                        AttachmentKind.IMAGE -> Icons.Rounded.Image
                                        else -> Icons.Rounded.ChatBubbleOutline
                                    },
                                    contentDescription = null,
                                    tint = InkSoft,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (attachments.size > 1) "${attachments.size} files" else kind.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSoft,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = noteDateLabel(note.createdAt, is24Hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.size(if (compact) 10.dp else 13.dp))
            Text(
                text = note.title,
                style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                color = Ink,
                fontFamily = CatchSerif,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val previewText = note.gist?.takeIf { it.isNotBlank() }
                ?: note.body.takeIf { it.isNotBlank() }
                ?: note.transcript.orEmpty().ifBlank { note.ocrText.orEmpty() }
            if (previewText.isNotBlank() && !previewText.trim().equals(note.title.trim(), ignoreCase = true)) {
                Spacer(Modifier.size(7.dp))
                Text(
                    text = previewText.replace(Regex("\\s+"), " ").trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun TodayFocusBadge(modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Sage, shape = RoundedCornerShape(50)) {
        Text(
            text = "Today’s three",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Moss,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
    }
}
