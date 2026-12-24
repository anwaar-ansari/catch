package com.anwaa.catchapp.capture

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.anwaa.catchapp.CatchApp
import com.anwaa.catchapp.data.IncomingAttachment
import kotlinx.coroutines.launch

/**
 * The Android share-sheet target. It renders no UI: it copies shared content into
 * Catch's local store, says "Saved", and finishes so the user can return to WhatsApp.
 */
class ShareTargetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CatchApp
        val intent = intent ?: run { finish(); return }
        val action = intent.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) {
            finish()
            return
        }
        val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotBlank() }
        val fallbackMime = intent.type ?: "*/*"
        val streamUris = mutableListOf<Uri>()
        if (action == Intent.ACTION_SEND) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { streamUris += it }
        } else {
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?.let { streamUris += it }
        }
        val dedupedUris = streamUris.distinct()

        if (sharedText.isBlank() && dedupedUris.isEmpty()) {
            Toast.makeText(this, "There was nothing to save", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val referrer = runCatching { referrer?.toString().orEmpty() }.getOrDefault("")
        val launchedFrom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { launchedFromPackage }.getOrNull().orEmpty()
        } else {
            ""
        }
        val source = when {
            referrer.contains("whatsapp", ignoreCase = true) ||
                launchedFrom.contains("whatsapp", ignoreCase = true) -> "WhatsApp"
            else -> "Shared"
        }
        val attachments = dedupedUris.map { uri ->
            IncomingAttachment(
                uri = uri,
                mimeType = runCatching { contentResolver.getType(uri) }.getOrNull()
                    ?.takeIf { it.isNotBlank() && it != "*/*" }
                    ?: fallbackMime,
            )
        }

        lifecycleScope.launch {
            try {
                app.repository.captureNote(
                    body = sharedText.ifBlank { subject.orEmpty() },
                    source = source,
                    title = subject,
                    incomingAttachments = attachments,
                )
                val message = when {
                    attachments.any { it.mimeType?.startsWith("audio/") == true } -> "Voice note saved"
                    attachments.any { it.mimeType?.startsWith("image/") == true } && sharedText.isBlank() -> "Photo saved"
                    else -> "Saved to Catch"
                }
                Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(applicationContext, "Couldn't save that. Try again.", Toast.LENGTH_SHORT).show()
            } finally {
                finish()
            }
        }
    }
}
