package com.anwaa.catchapp.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anwaa.catchapp.data.TaskEntity
import com.anwaa.catchapp.ui.components.PillChip
import com.anwaa.catchapp.ui.components.PrimaryButton
import com.anwaa.catchapp.ui.theme.CatchSerif
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.Paper
import com.anwaa.catchapp.ui.theme.Sage
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerSheet(
    task: TaskEntity,
    onDismiss: () -> Unit,
    onMarkDone: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    var selectedMinutes by rememberSaveable { mutableIntStateOf(5) }
    var remainingMs by rememberSaveable { mutableLongStateOf(5 * 60_000L) }
    var endAtElapsed by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime() + 5 * 60_000L) }
    var isRunning by rememberSaveable { mutableStateOf(true) }
    var isFinished by rememberSaveable { mutableStateOf(false) }

    fun startWith(minutes: Int) {
        selectedMinutes = minutes
        remainingMs = minutes * 60_000L
        endAtElapsed = SystemClock.elapsedRealtime() + remainingMs
        isFinished = false
        isRunning = true
    }

    fun pause() {
        remainingMs = (endAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        isRunning = false
    }

    fun resume() {
        if (remainingMs <= 0L) {
            remainingMs = selectedMinutes * 60_000L
        }
        endAtElapsed = SystemClock.elapsedRealtime() + remainingMs
        isFinished = false
        isRunning = true
    }

    LaunchedEffect(isRunning, isFinished) {
        if (!isRunning || isFinished) return@LaunchedEffect
        while (isRunning && !isFinished) {
            val left = (endAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            remainingMs = left
            if (left <= 0L) {
                isRunning = false
                isFinished = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                break
            }
            delay(100L)
        }
    }

    val totalMs = (selectedMinutes * 60_000L).toFloat()
    val progress = if (totalMs > 0f) (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f) else 0f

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
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Start for ${selectedMinutes} minutes",
                style = MaterialTheme.typography.headlineLarge,
                color = Ink,
                fontFamily = CatchSerif,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    isFinished -> "That's ${selectedMinutes} minutes you gave it."
                    else -> "A small start is enough. You can stop when the timer ends."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 5, 10).forEach { minutes ->
                    PillChip(
                        text = "$minutes min",
                        selected = selectedMinutes == minutes,
                        onClick = {
                            if (minutes != selectedMinutes || isFinished) startWith(minutes)
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier.size(228.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(228.dp)) {
                    val strokeWidth = 12.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    drawArc(
                        color = Sage,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                    if (progress > 0f) {
                        drawArc(
                            color = Moss,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatCountdown(remainingMs),
                        style = MaterialTheme.typography.displayMedium,
                        color = Ink,
                        fontFamily = CatchSerif,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isFinished -> "done for now"
                            isRunning -> "counting down"
                            else -> "paused"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            if (task.title.isNotBlank()) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
            } else {
                Spacer(Modifier.height(2.dp))
            }

            PrimaryButton(
                text = when {
                    isFinished -> "Keep going · $selectedMinutes more"
                    isRunning -> "Pause"
                    else -> "Resume"
                },
                onClick = {
                    when {
                        isFinished -> startWith(selectedMinutes)
                        isRunning -> pause()
                        else -> resume()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onMarkDone,
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                ) {
                    Text(
                        text = "Mark task done",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Moss,
                    )
                }
                Text("·", color = Muted, style = MaterialTheme.typography.labelMedium)
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    color = Color.Transparent,
                ) {
                    Text(
                        text = if (isFinished) "Stop here" else "Stop timer",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSoft,
                    )
                }
            }
            Text(
                text = "You can stop whenever you need to.",
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun formatCountdown(ms: Long): String {
    val totalSeconds = ((ms.coerceAtLeast(0L) + 999L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
