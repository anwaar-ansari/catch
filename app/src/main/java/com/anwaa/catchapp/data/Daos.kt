package com.anwaa.catchapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE archivedAt IS NULL ORDER BY createdAt DESC")
    fun observeInbox(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeNote(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE archivedAt IS NULL ORDER BY createdAt DESC")
    suspend fun getActive(): List<NoteEntity>

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    suspend fun getAll(): List<NoteEntity>

    @Query(
        """
        SELECT notes.* FROM notes
        JOIN notes_fts ON notes.id = notes_fts.rowid
        WHERE notes_fts MATCH :query
        ORDER BY notes.createdAt DESC
        LIMIT 60
        """
    )
    suspend fun search(query: String): List<NoteEntity>

    @Query(
        """
        SELECT * FROM notes
        WHERE instr(lower(COALESCE(transcript, '')), lower(:query)) > 0
           OR instr(lower(COALESCE(gist, '')), lower(:query)) > 0
           OR instr(lower(COALESCE(ocrText, '')), lower(:query)) > 0
           OR instr(lower(labels), lower(:query)) > 0
           OR instr(lower(title), lower(:query)) > 0
        ORDER BY createdAt DESC
        LIMIT 60
        """
    )
    suspend fun searchDerived(query: String): List<NoteEntity>

    @Query("UPDATE notes SET aiStatus = :status, aiError = :error, aiUpdatedAt = :timestamp WHERE id = :id")
    suspend fun updateAiStatus(id: Long, status: String, error: String?, timestamp: Long)

    @Query("UPDATE notes SET isPrivate = :isPrivate, updatedAt = :timestamp WHERE id = :id")
    suspend fun setPrivate(id: Long, isPrivate: Boolean, timestamp: Long)

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Insert
    suspend fun insertAll(notes: List<NoteEntity>)

    @Update
    suspend fun update(note: NoteEntity)

    @Query("UPDATE notes SET archivedAt = :timestamp, updatedAt = :timestamp WHERE id = :id")
    suspend fun archive(id: Long, timestamp: Long)

    @Query("UPDATE notes SET archivedAt = NULL, updatedAt = :timestamp WHERE id = :id")
    suspend fun unarchive(id: Long, timestamp: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Query(
        """
        SELECT * FROM tasks
        ORDER BY CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, createdAt DESC
        """
    )
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'OPEN' ORDER BY dueAt IS NULL, dueAt ASC, createdAt DESC")
    fun observeOpen(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE noteId = :noteId ORDER BY createdAt DESC")
    fun observeForNote(noteId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE noteId = :noteId ORDER BY createdAt DESC")
    suspend fun getForNote(noteId: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeTask(id: Long): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE status = 'OPEN' AND remindAt IS NOT NULL")
    suspend fun getOpenWithReminders(): List<TaskEntity>

    @Query("SELECT * FROM tasks")
    suspend fun getAll(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'OPEN' AND focusDate = :date")
    suspend fun countFocus(date: String): Int

    @Query(
        """
        SELECT * FROM tasks
        WHERE status = 'OPEN' AND waitingOn = 0 AND focusDate = :date
        ORDER BY CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, createdAt ASC
        LIMIT :limit
        """
    )
    suspend fun getFocusTasks(date: String, limit: Int): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE instr(lower(title), lower(:query)) > 0 ORDER BY createdAt DESC LIMIT 40")
    suspend fun search(query: String): List<TaskEntity>

    @Insert
    suspend fun insert(task: TaskEntity): Long

    @Insert
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM tasks WHERE status = 'DONE' AND completedAt IS NOT NULL AND completedAt < :before")
    suspend fun deleteCompletedBefore(before: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE noteId = :noteId ORDER BY createdAt ASC")
    fun observeForNote(noteId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE noteId = :noteId ORDER BY createdAt ASC")
    suspend fun getForNote(noteId: Long): List<AttachmentEntity>

    @Query("SELECT * FROM attachments")
    suspend fun getAll(): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attachment: AttachmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(attachments: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE noteId = :noteId")
    suspend fun deleteForNote(noteId: Long)

    @Query("DELETE FROM attachments")
    suspend fun deleteAll()
}
