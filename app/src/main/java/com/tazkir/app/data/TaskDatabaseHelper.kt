package com.tazkir.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.tazkir.app.model.RepeatInterval
import com.tazkir.app.model.TaskCategory
import com.tazkir.app.model.TaskItem
import com.tazkir.app.model.TaskPriority

class TaskDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_TASKS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITLE TEXT NOT NULL,
                $COL_NOTES TEXT NOT NULL DEFAULT '',
                $COL_REMINDER_TIME INTEGER,
                $COL_PRIORITY TEXT NOT NULL,
                $COL_CATEGORY TEXT NOT NULL,
                $COL_REPEAT_INTERVAL TEXT NOT NULL,
                $COL_IS_COMPLETED INTEGER NOT NULL DEFAULT 0,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_COMPLETED_AT INTEGER
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_tasks_completed ON $TABLE_TASKS ($COL_IS_COMPLETED)")
        db.execSQL("CREATE INDEX idx_tasks_reminder ON $TABLE_TASKS ($COL_REMINDER_TIME)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Future migrations go here cleanly without wiping user tasks
    }

    fun insertTask(task: TaskItem): Long {
        val values = task.toContentValues()
        return writableDatabase.insert(TABLE_TASKS, null, values)
    }

    fun updateTask(task: TaskItem): Int {
        val values = task.toContentValues()
        return writableDatabase.update(
            TABLE_TASKS,
            values,
            "$COL_ID = ?",
            arrayOf(task.id.toString())
        )
    }

    fun deleteTask(taskId: Long): Int {
        return writableDatabase.delete(
            TABLE_TASKS,
            "$COL_ID = ?",
            arrayOf(taskId.toString())
        )
    }

    fun deleteCompletedTasks(): Int {
        return writableDatabase.delete(
            TABLE_TASKS,
            "$COL_IS_COMPLETED = 1",
            null
        )
    }

    fun getTaskById(taskId: Long): TaskItem? {
        readableDatabase.query(
            TABLE_TASKS,
            null,
            "$COL_ID = ?",
            arrayOf(taskId.toString()),
            null,
            null,
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toTaskItem() else null
        }
    }

    fun getAllTasks(): List<TaskItem> {
        val list = mutableListOf<TaskItem>()
        readableDatabase.query(
            TABLE_TASKS,
            null,
            null,
            null,
            null,
            null,
            "$COL_CREATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.toTaskItem())
            }
        }
        return list
    }

    private fun TaskItem.toContentValues(): ContentValues = ContentValues().apply {
        put(COL_TITLE, title)
        put(COL_NOTES, notes)
        if (reminderTimeMillis != null) {
            put(COL_REMINDER_TIME, reminderTimeMillis)
        } else {
            putNull(COL_REMINDER_TIME)
        }
        put(COL_PRIORITY, priority.name)
        put(COL_CATEGORY, category.name)
        put(COL_REPEAT_INTERVAL, repeatInterval.name)
        put(COL_IS_COMPLETED, if (isCompleted) 1 else 0)
        put(COL_CREATED_AT, createdAtMillis)
        if (completedAtMillis != null) {
            put(COL_COMPLETED_AT, completedAtMillis)
        } else {
            putNull(COL_COMPLETED_AT)
        }
    }

    private fun Cursor.toTaskItem(): TaskItem {
        val reminderIdx = getColumnIndexOrThrow(COL_REMINDER_TIME)
        val completedAtIdx = getColumnIndexOrThrow(COL_COMPLETED_AT)
        return TaskItem(
            id = getLong(getColumnIndexOrThrow(COL_ID)),
            title = getString(getColumnIndexOrThrow(COL_TITLE)),
            notes = getString(getColumnIndexOrThrow(COL_NOTES)),
            reminderTimeMillis = if (isNull(reminderIdx)) null else getLong(reminderIdx),
            priority = TaskPriority.fromName(getString(getColumnIndexOrThrow(COL_PRIORITY))),
            category = TaskCategory.fromName(getString(getColumnIndexOrThrow(COL_CATEGORY))),
            repeatInterval = RepeatInterval.fromName(getString(getColumnIndexOrThrow(COL_REPEAT_INTERVAL))),
            isCompleted = getInt(getColumnIndexOrThrow(COL_IS_COMPLETED)) == 1,
            createdAtMillis = getLong(getColumnIndexOrThrow(COL_CREATED_AT)),
            completedAtMillis = if (isNull(completedAtIdx)) null else getLong(completedAtIdx)
        )
    }

    companion object {
        private const val DATABASE_NAME = "tazkir_tasks.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_TASKS = "tasks"
        private const val COL_ID = "id"
        private const val COL_TITLE = "title"
        private const val COL_NOTES = "notes"
        private const val COL_REMINDER_TIME = "reminder_time"
        private const val COL_PRIORITY = "priority"
        private const val COL_CATEGORY = "category"
        private const val COL_REPEAT_INTERVAL = "repeat_interval"
        private const val COL_IS_COMPLETED = "is_completed"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_COMPLETED_AT = "completed_at"
    }
}
