package com.voznote.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.voznote.app.data.local.dao.CategoryDao
import com.voznote.app.data.local.dao.RecordingDao
import com.voznote.app.data.local.dao.ResourceDao
import com.voznote.app.data.local.dao.TaskDao
import com.voznote.app.data.local.entity.CategoryEntity
import com.voznote.app.data.local.entity.RecordingEntity
import com.voznote.app.data.local.entity.ResourceEntity
import com.voznote.app.data.local.entity.TaskEntity

@Database(
    entities = [
        RecordingEntity::class,
        TaskEntity::class,
        CategoryEntity::class,
        ResourceEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class VozNoteDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun taskDao(): TaskDao
    abstract fun categoryDao(): CategoryDao
    abstract fun resourceDao(): ResourceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordings ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Categories table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        color TEXT NOT NULL
                    )
                """)

                // Recreate recordings table with FK to categories + new columns
                // No DEFAULT values — Room expects 'undefined' for all columns
                db.execSQL("""
                    CREATE TABLE recordings_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        filePath TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        fileSizeBytes INTEGER NOT NULL,
                        transcription TEXT,
                        transcriptionStatus TEXT NOT NULL,
                        summary TEXT,
                        category TEXT,
                        tags TEXT,
                        isFavorite INTEGER NOT NULL,
                        categoryId INTEGER,
                        latitude REAL,
                        longitude REAL,
                        driveFileId TEXT,
                        syncStatus TEXT NOT NULL,
                        FOREIGN KEY (categoryId) REFERENCES categories(id) ON DELETE SET NULL ON UPDATE NO ACTION
                    )
                """)
                db.execSQL("""
                    INSERT INTO recordings_new (id, filePath, fileName, durationMs, createdAt, fileSizeBytes,
                        transcription, transcriptionStatus, summary, category, tags, isFavorite, driveFileId, syncStatus)
                    SELECT id, filePath, fileName, durationMs, createdAt, fileSizeBytes,
                        transcription, transcriptionStatus, summary, category, tags, isFavorite, driveFileId, syncStatus
                    FROM recordings
                """)
                db.execSQL("DROP TABLE recordings")
                db.execSQL("ALTER TABLE recordings_new RENAME TO recordings")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recordings_categoryId ON recordings(categoryId)")

                // Recreate tasks table with parentTaskId FK + new date columns
                // Use temp table → drop old → create final with correct FK → copy back
                db.execSQL("""
                    CREATE TABLE tasks_temp (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        priority TEXT NOT NULL,
                        category TEXT NOT NULL,
                        deadline INTEGER,
                        recordingId INTEGER NOT NULL,
                        isCompleted INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        parentTaskId INTEGER,
                        startDate INTEGER NOT NULL,
                        endDate INTEGER
                    )
                """)
                db.execSQL("""
                    INSERT INTO tasks_temp (id, title, description, priority, category, deadline,
                        recordingId, isCompleted, createdAt, startDate)
                    SELECT id, title, description, priority, category, deadline,
                        recordingId, isCompleted, createdAt, createdAt
                    FROM tasks
                """)
                db.execSQL("DROP TABLE tasks")
                // Create final tasks table with correct FKs referencing 'tasks' (not 'tasks_new')
                db.execSQL("""
                    CREATE TABLE tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT,
                        priority TEXT NOT NULL,
                        category TEXT NOT NULL,
                        deadline INTEGER,
                        recordingId INTEGER NOT NULL,
                        isCompleted INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        parentTaskId INTEGER,
                        startDate INTEGER NOT NULL,
                        endDate INTEGER,
                        FOREIGN KEY (recordingId) REFERENCES recordings(id) ON DELETE CASCADE,
                        FOREIGN KEY (parentTaskId) REFERENCES tasks(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("""
                    INSERT INTO tasks (id, title, description, priority, category, deadline,
                        recordingId, isCompleted, createdAt, parentTaskId, startDate, endDate)
                    SELECT id, title, description, priority, category, deadline,
                        recordingId, isCompleted, createdAt, parentTaskId, startDate, endDate
                    FROM tasks_temp
                """)
                db.execSQL("DROP TABLE tasks_temp")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_recordingId ON tasks(recordingId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_parentTaskId ON tasks(parentTaskId)")

                // Resources table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS resources (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        taskId INTEGER NOT NULL,
                        FOREIGN KEY (taskId) REFERENCES tasks(id) ON DELETE CASCADE
                    )
                """)
                db.execSQL("CREATE INDEX IF NOT EXISTS index_resources_taskId ON resources(taskId)")

                // Seed default categories
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Trabajo', '#1976D2')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Personal', '#388E3C')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Idea', '#F57C00')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Recordatorio', '#7B1FA2')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Reunion', '#0097A7')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Compras', '#E64A19')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Salud', '#C2185B')")
                db.execSQL("INSERT INTO categories (name, color) VALUES ('Estudio', '#455A64')")
            }
        }
    }
}
