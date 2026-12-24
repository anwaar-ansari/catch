package com.anwaa.catchapp.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StoredAttachment(
    val kind: String,
    val displayName: String,
    val mimeType: String,
    val localPath: String,
    val sizeBytes: Long,
)

object AttachmentStore {
    private const val DIR_NAME = "attachments"

    fun dir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun file(context: Context, localPath: String): File = File(dir(context), localPath)

    suspend fun copyFromUri(context: Context, incoming: IncomingAttachment): StoredAttachment? =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val mime = incoming.mimeType
                ?: resolver.getType(incoming.uri)
                ?: "application/octet-stream"
            val displayName = (incoming.displayName ?: incoming.localFile?.name ?: queryDisplayName(context, incoming.uri) ?: fallbackNameFor(mime))
                .trim()
                .take(90)
                .ifBlank { fallbackNameFor(mime) }
            val extension = extensionFor(displayName, mime)
            val localName = "${UUID.randomUUID()}.${extension}"
            val target = File(dir(context), localName)
            val copied = runCatching {
                val inputStream = incoming.localFile?.inputStream() ?: resolver.openInputStream(incoming.uri)
                inputStream?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching false
                true
            }.getOrDefault(false)
            if (!copied || !target.exists() || target.length() == 0L) {
                target.delete()
                return@withContext null
            }
            val kind = when {
                mime.startsWith("audio/", ignoreCase = true) -> AttachmentKind.AUDIO
                mime.startsWith("image/", ignoreCase = true) -> AttachmentKind.IMAGE
                else -> AttachmentKind.FILE
            }
            StoredAttachment(
                kind = kind,
                displayName = displayName,
                mimeType = mime,
                localPath = localName,
                sizeBytes = target.length(),
            )
        }

    fun delete(context: Context, localPath: String) {
        runCatching { File(dir(context), localPath).delete() }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun fallbackNameFor(mime: String): String = when {
        mime.startsWith("audio/") -> "Voice note"
        mime.startsWith("image/") -> "Photo"
        else -> "Attachment"
    }

    private fun extensionFor(displayName: String, mime: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
        if (fromName.matches(Regex("[a-z0-9]{1,5}"))) return fromName
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.lowercase()
        if (!fromMime.isNullOrBlank()) return fromMime
        return when {
            mime.startsWith("audio/") -> "m4a"
            mime.startsWith("image/") -> "jpg"
            else -> "bin"
        }
    }
}
