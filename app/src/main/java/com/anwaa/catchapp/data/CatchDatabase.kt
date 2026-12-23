package com.anwaa.catchapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        NoteEntity::class,
        NoteFtsEntity::class,
        TaskEntity::class,
        AttachmentEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class CatchDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun taskDao(): TaskDao
    abstract fun attachmentDao(): AttachmentDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN transcript TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN gist TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN labels TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE notes ADD COLUMN aiStatus TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE notes ADD COLUMN aiError TEXT")
                db.execSQL("ALTER TABLE notes ADD COLUMN aiUpdatedAt INTEGER")
            }
        }

        fun open(context: Context): CatchDatabase =
            Room.databaseBuilder(context.applicationContext, CatchDatabase::class.java, "catch.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
