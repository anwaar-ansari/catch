package com.anwaa.catchapp.ui.components

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anwaa.catchapp.data.AttachmentEntity
import com.anwaa.catchapp.data.AttachmentKind
import com.anwaa.catchapp.data.AttachmentStore
import com.anwaa.catchapp.ui.theme.Card
import com.anwaa.catchapp.ui.theme.Ink
import com.anwaa.catchapp.ui.theme.InkSoft
import com.anwaa.catchapp.ui.theme.Line
import com.anwaa.catchapp.ui.theme.Moss
import com.anwaa.catchapp.ui.theme.Muted
import com.anwaa.catchapp.ui.theme.PaperDeep
import com.anwaa.catchapp.ui.theme.Sage
import com.anwaa.catchapp.ui.theme.White
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AudioAttachmentPlayer(
    attachment: AttachmentEntity,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val file = remember(attachment.localPath) { AttachmentStore.file(context, attachment.localPath) }
    var isPlaying by remember { mutableStateOf(false) }
    var isPrepared by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    val player = remember { MediaPlayer() }

    LaunchedEffect(file.absolutePath) {
        runCatching {
            player.setDataSource(file.absolutePath)
            player.prepare()
            durationMs = player.duration.coerceAtLeast(0).toLong()
            isPrepared = true
        }
        player.setOnCompletionListener {
            isPlaying = false
            runCatching { player.seekTo(0) }
            positionMs = 0L
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            runCatching { positionMs = player.currentPosition.toLong() }
            delay(250)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Sage,
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (!isPrepared) return@IconButton
                    if (isPlaying) {
                        runCatching { player.pause() }
                        isPlaying = false
                    } else {
                        if (positionMs >= durationMs && durationMs > 0) runCatching { player.seekTo(0) }
                        runCatching { player.start() }
                        isPlaying = true
                    }
                },
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Moss),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Moss, contentColor = White),
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.displayName.ifBlank { "Voice note" },
                    style = MaterialTheme.typography.labelMedium,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Moss,
                    trackColor = Card,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (isPrepared) formatDuration(positionMs) + " / " + formatDuration(durationMs) else "Preparing…",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSoft,
                )
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Composable
fun AttachmentImage(
    attachment: AttachmentEntity,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val file = remember(attachment.localPath) { AttachmentStore.file(context, attachment.localPath) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)?.let { decodeScaledBitmap(it, 1400) }?.asImageBitmap()
                } else {
                    null
                }
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 160.dp, max = 340.dp)
            .clip(shape)
            .background(PaperDeep),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = attachment.displayName,
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth,
            )
        } else {
            Text(
                text = "Opening photo…",
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
            )
        }
    }
}

private fun decodeScaledBitmap(source: android.graphics.Bitmap, maxDimension: Int): android.graphics.Bitmap {
    val width = source.width
    val height = source.height
    if (width <= maxDimension && height <= maxDimension) return source
    val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
    val scaled = android.graphics.Bitmap.createScaledBitmap(
        source,
        (width * ratio).toInt().coerceAtLeast(1),
        (height * ratio).toInt().coerceAtLeast(1),
        true,
    )
    if (scaled !== source) source.recycle()
    return scaled
}

@Composable
fun FileAttachmentChip(attachment: AttachmentEntity, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Card,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = attachment.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (attachment.kind == AttachmentKind.FILE) "File saved with this note" else "Attachment",
                style = MaterialTheme.typography.labelSmall,
                color = InkSoft,
            )
        }
    }
}
