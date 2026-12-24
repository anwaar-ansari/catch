package com.anwaa.catchapp.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupFile(
    val version: Int = 4,
    val exportedAt: Long = System.currentTimeMillis(),
    val notes: List<NoteEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
)

object BackupManager {
    private const val BACKUP_JSON = "backup.json"
    private const val ATTACHMENT_PREFIX = "attachments/"
    private const val MAX_JSON_BYTES = 20 * 1024 * 1024
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun export(context: Context, db: CatchDatabase, uri: Uri, passphrase: String? = null): Int = withContext(Dispatchers.IO) {
        val backup = BackupFile(
            notes = db.noteDao().getAll(),
            tasks = db.taskDao().getAll(),
            attachments = db.attachmentDao().getAll(),
        )
        val resolver = context.contentResolver
        resolver.openOutputStream(uri)?.use { rawOutput ->
            val output = if (passphrase.isNullOrBlank()) rawOutput else BackupCrypto.wrapForEncryption(rawOutput, passphrase)
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry(BACKUP_JSON))
                zip.write(json.encodeToString(backup).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                for (attachment in backup.attachments) {
                    val safeName = File(attachment.localPath).name
                    if (safeName != attachment.localPath) continue
                    val file = AttachmentStore.file(context, attachment.localPath)
                    if (!file.exists()) continue
                    zip.putNextEntry(ZipEntry(ATTACHMENT_PREFIX + attachment.localPath))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } ?: error("Could not open the selected backup file.")
        backup.notes.size
    }

    suspend fun import(
        context: Context,
        db: CatchDatabase,
        prefs: CatchPrefs,
        uri: Uri,
        passphrase: String? = null,
    ): Int = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var backup: BackupFile? = null
        val files = mutableMapOf<String, ByteArray>()

        resolver.openInputStream(uri)?.use { rawInput ->
            val buffered = BufferedInputStream(rawInput)
            val encrypted = BackupCrypto.isEncrypted(buffered)
            val input = BackupCrypto.wrapForDecryption(buffered, passphrase)
            try {
                ZipInputStream(input).use { zip ->
                    var entry: ZipEntry? = zip.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory) {
                            if (name == BACKUP_JSON) {
                                val bytes = readLimited(zip, MAX_JSON_BYTES)
                                    ?: error("The backup description is too large.")
                                backup = json.decodeFromString<BackupFile>(bytes.toString(Charsets.UTF_8))
                            } else if (name.startsWith(ATTACHMENT_PREFIX)) {
                                val safeName = File(name.removePrefix(ATTACHMENT_PREFIX)).name
                                if (safeName.isNotBlank() && name == ATTACHMENT_PREFIX + safeName) {
                                    files[safeName] = readLimited(zip, 80 * 1024 * 1024)
                                        ?: error("An attachment in the backup is too large.")
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } catch (e: IOException) {
                if (encrypted) throw IllegalStateException("Wrong passphrase, or the backup is damaged.", e) else throw e
            }
        } ?: error("Could not open the backup.")

        val parsed = backup ?: error("That file is not a Catch backup.")
        require(parsed.version in 1..4) { "This backup was made by a newer version of Catch." }

        val validNotes = parsed.notes.map { note ->
            if (note.aiStatus !in setOf(AiStatus.NONE, AiStatus.DONE, AiStatus.FAILED)) {
                note.copy(aiStatus = AiStatus.NONE, aiError = null)
            } else {
                note
            }
        }
        val noteIds = validNotes.map { it.id }.toSet()
        val validTasks = parsed.tasks.map { task ->
            if (task.noteId != null && task.noteId !in noteIds) task.copy(noteId = null) else task
        }.map { task ->
            if (task.recurrence !in Recurrence.all) task.copy(recurrence = Recurrence.NONE) else task
        }.map { task ->
            if (task.status != TaskStatus.OPEN && task.status != TaskStatus.DONE) task.copy(status = TaskStatus.OPEN) else task
        }
        val validAttachments = parsed.attachments.filter { attachment ->
            attachment.noteId in noteIds &&
                File(attachment.localPath).name == attachment.localPath &&
                files.containsKey(attachment.localPath)
        }

        val attachmentDir = AttachmentStore.dir(context)
        attachmentDir.listFiles()?.forEach { it.delete() }
        for (attachment in validAttachments) {
            val bytes = files[attachment.localPath] ?: continue
            File(attachmentDir, attachment.localPath).writeBytes(bytes)
        }

        db.withTransaction {
            db.attachmentDao().deleteAll()
            db.taskDao().deleteAll()
            db.noteDao().deleteAll()
            if (validNotes.isNotEmpty()) db.noteDao().insertAll(validNotes)
            if (validTasks.isNotEmpty()) db.taskDao().insertAll(validTasks)
            if (validAttachments.isNotEmpty()) db.attachmentDao().insertAll(validAttachments)
        }
        prefs.lastBackupAt = System.currentTimeMillis()
        validNotes.size
    }

    private fun readLimited(input: ZipInputStream, limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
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
