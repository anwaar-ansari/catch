package com.anwaa.catchapp.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipInputStream

/**
 * Imports text notes from a Google Takeout Keep export zip (the "Keep" folder of HTML files).
 * Attachments and images are not imported.
 */
object KeepImporter {
    private const val MAX_HTML_BYTES = 3 * 1024 * 1024
    private val titleRegex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val contentRegex = Regex("<div[^>]*class=\"[^\"]*content[^\"]*\"[^>]*>(.*?)</div>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    suspend fun import(context: Context, db: CatchDatabase, uri: Uri): Int = withContext(Dispatchers.IO) {
        val notes = mutableListOf<NoteEntity>()
        val now = System.currentTimeMillis()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/')
                    val isKeepHtml = !entry.isDirectory &&
                        name.endsWith(".html", ignoreCase = true) &&
                        (name.contains("/Keep/", ignoreCase = true) || name.startsWith("Keep/", ignoreCase = true))
                    if (isKeepHtml) {
                        val bytes = readLimited(zip, MAX_HTML_BYTES)
                        if (bytes != null) {
                            val parsed = parseKeepHtml(bytes.toString(Charsets.UTF_8))
                            if (parsed != null) {
                                notes += NoteEntity(
                                    title = parsed.first,
                                    body = parsed.second,
                                    source = "Google Keep",
                                    createdAt = now - notes.size,
                                    updatedAt = now,
                                )
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } ?: error("Could not open that file.")
        if (notes.isEmpty()) {
            error("No Keep notes were found in that zip. In Google Takeout, choose Keep and import the Keep zip.")
        }
        db.withTransaction {
            notes.forEach { db.noteDao().insert(it) }
        }
        notes.size
    }

    /** Returns title to body, or null when the note is empty. */
    fun parseKeepHtml(html: String): Pair<String, String>? {
        val rawTitle = titleRegex.find(html)?.groupValues?.getOrNull(1)?.let { decodeHtml(stripTags(it)).trim() }.orEmpty()
        val contentSource = contentRegex.find(html)?.groupValues?.getOrNull(1) ?: html
        val body = htmlToPlainText(contentSource)
        val fallbackTitle = body.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }?.take(64).orEmpty()
        val title = rawTitle.takeUnless { it.isBlank() || it.equals("Note", ignoreCase = true) || it.equals("Untitled", ignoreCase = true) }
            ?: fallbackTitle
        if (title.isBlank() && body.isBlank()) return null
        return (title.ifBlank { "Keep note" }) to body
    }

    private fun htmlToPlainText(html: String): String {
        var text = html
        text = Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).replace(text, "")
        text = Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).replace(text, "")
        text = Regex("<li[^>]*class=\"[^\"]*\\bchecked\\b[^\"]*\"[^>]*>", RegexOption.IGNORE_CASE).replace(text, "\n[x] ")
        text = Regex("<li[^>]*class=\"[^\"]*unchecked[^\"]*\"[^>]*>", RegexOption.IGNORE_CASE).replace(text, "\n[ ] ")
        text = Regex("<li[^>]*>", RegexOption.IGNORE_CASE).replace(text, "\n• ")
        text = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE).replace(text, "\n")
        text = Regex("</(p|div|li|h[1-6]|tr)>", RegexOption.IGNORE_CASE).replace(text, "\n")
        text = stripTags(text)
        text = decodeHtml(text)
        return text.lines()
            .map { it.replace('\u00A0', ' ').trimEnd() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun stripTags(html: String): String = Regex("<[^>]+>").replace(html, "")

    private fun decodeHtml(text: String): String {
        var result = text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
        result = Regex("&#x([0-9a-fA-F]+);").replace(result) { match ->
            runCatching { String(Character.toChars(match.groupValues[1].toInt(16))) }.getOrDefault(match.value)
        }
        result = Regex("&#(\\d+);").replace(result) { match ->
            runCatching { String(Character.toChars(match.groupValues[1].toInt())) }.getOrDefault(match.value)
        }
        return result
    }

    private fun readLimited(input: ZipInputStream, limit: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
