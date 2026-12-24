package com.anwaa.catchapp.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val source: String = "Catch",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val archivedAt: Long? = null,
    /** Raw transcript for voice notes. Kept separate from the user's own text. */
    val transcript: String? = null,
    /** A short assistant-written gist. */
    val gist: String? = null,
    /** Comma-separated, assistant-suggested labels. Optional and editable later. */
    val labels: String = "",
    val aiStatus: String = AiStatus.NONE,
    val aiError: String? = null,
    val aiUpdatedAt: Long? = null,
    /** When true, the assistant must never read, transcribe, or tidy this note. */
    val isPrivate: Boolean = false,
    /** On-device text extracted from photo attachments. */
    val ocrText: String? = null,
)

object AiStatus {
    const val NONE = "NONE"
    const val PENDING = "PENDING"
    const val PROCESSING = "PROCESSING"
    const val DONE = "DONE"
    const val FAILED = "FAILED"
}

@Fts4(contentEntity = NoteEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "notes_fts")
data class NoteFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowId: Long,
    val title: String,
    val body: String,
)

@Serializable
@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("noteId"), Index("status"), Index("focusDate")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long? = null,
    val title: String,
    val notes: String = "",
    val dueAt: Long? = null,
    val remindAt: Long? = null,
    val recurrence: String = Recurrence.NONE,
    val status: String = TaskStatus.OPEN,
    /** Local date (yyyy-MM-dd) this task was picked for the daily three. */
    val focusDate: String? = null,
    /** True for a follow-up item: waiting on someone or something, not doing it yourself. */
    val waitingOn: Boolean = false,
    /** Who or what is being waited on, e.g. "Sam" or "the landlord". */
    val waitingFor: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)

@Serializable
@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("noteId")],
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val kind: String,
    val displayName: String,
    val mimeType: String,
    /** File name inside filesDir/attachments, never an absolute path. */
    val localPath: String,
    val sizeBytes: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

object TaskStatus {
    const val OPEN = "OPEN"
    const val DONE = "DONE"
}

object Recurrence {
    const val NONE = "NONE"
    const val DAILY = "DAILY"
    const val WEEKDAYS = "WEEKDAYS"
    const val WEEKLY = "WEEKLY"

    val all = listOf(NONE, DAILY, WEEKDAYS, WEEKLY)

    fun label(value: String): String = when (value) {
        DAILY -> "Every day"
        WEEKDAYS -> "Weekdays"
        WEEKLY -> "Every week"
        else -> "Doesn't repeat"
    }
}

object AttachmentKind {
    const val AUDIO = "AUDIO"
    const val IMAGE = "IMAGE"
    const val FILE = "FILE"
}

data class IncomingAttachment(
    val uri: android.net.Uri,
    val mimeType: String? = null,
    val displayName: String? = null,
    /** Used for in-app recordings that already live in a local draft file. */
    val localFile: java.io.File? = null,
)
