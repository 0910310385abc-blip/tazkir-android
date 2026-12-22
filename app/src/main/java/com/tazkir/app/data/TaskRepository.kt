package com.tazkir.app.data

import android.content.Context
import com.tazkir.app.model.RepeatInterval
import com.tazkir.app.model.TaskItem
import com.tazkir.app.model.TaskLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CompletionResult(
    val updatedTask: TaskItem,
    val nextRecurringTask: TaskItem?
)

interface TaskStorage {
    val tasksFlow: StateFlow<List<TaskItem>>
    fun reload()
    fun getAllTasks(): List<TaskItem>
    fun getTaskById(taskId: Long): TaskItem?
    fun addTask(task: TaskItem): TaskItem
    fun updateTask(task: TaskItem): TaskItem
    fun deleteTask(taskId: Long)
    fun clearCompletedTasks()
    fun toggleTaskCompletion(taskId: Long, nowMillis: Long = System.currentTimeMillis()): CompletionResult?
    fun snoozeTask(taskId: Long, snoozeMillis: Long, nowMillis: Long = System.currentTimeMillis()): TaskItem?
}

class SqliteTaskRepository private constructor(
    private val dbHelper: TaskDatabaseHelper
) : TaskStorage {

    private val lock = Any()
    private val _tasksFlow = MutableStateFlow<List<TaskItem>>(emptyList())
    override val tasksFlow: StateFlow<List<TaskItem>> = _tasksFlow.asStateFlow()

    init {
        reload()
    }

    override fun reload() {
        synchronized(lock) {
            _tasksFlow.value = dbHelper.getAllTasks()
        }
    }

    override fun getAllTasks(): List<TaskItem> = synchronized(lock) {
        dbHelper.getAllTasks()
    }

    override fun getTaskById(taskId: Long): TaskItem? = synchronized(lock) {
        dbHelper.getTaskById(taskId)
    }

    override fun addTask(task: TaskItem): TaskItem = synchronized(lock) {
        val insertedId = dbHelper.insertTask(task)
        val saved = task.copy(id = insertedId)
        _tasksFlow.value = dbHelper.getAllTasks()
        saved
    }

    override fun updateTask(task: TaskItem): TaskItem = synchronized(lock) {
        dbHelper.updateTask(task)
        _tasksFlow.value = dbHelper.getAllTasks()
        task
    }

    override fun deleteTask(taskId: Long) {
        synchronized(lock) {
            dbHelper.deleteTask(taskId)
            _tasksFlow.value = dbHelper.getAllTasks()
        }
    }

    override fun clearCompletedTasks() {
        synchronized(lock) {
            dbHelper.deleteCompletedTasks()
            _tasksFlow.value = dbHelper.getAllTasks()
        }
    }

    override fun toggleTaskCompletion(taskId: Long, nowMillis: Long): CompletionResult? = synchronized(lock) {
        val existing = dbHelper.getTaskById(taskId) ?: return null
        val newCompleted = !existing.isCompleted
        val updated = existing.copy(
            isCompleted = newCompleted,
            completedAtMillis = if (newCompleted) nowMillis else null
        )
        dbHelper.updateTask(updated)

        var nextTask: TaskItem? = null
        if (newCompleted &&
            existing.repeatInterval != RepeatInterval.NONE &&
            existing.reminderTimeMillis != null
        ) {
            val nextReminder = TaskLogic.computeNextReminderMillis(
                currentReminderMillis = existing.reminderTimeMillis,
                repeatInterval = existing.repeatInterval,
                nowMillis = nowMillis
            )
            if (nextReminder != null) {
                val draftNext = existing.copy(
                    id = 0L,
                    reminderTimeMillis = nextReminder,
                    isCompleted = false,
                    createdAtMillis = nowMillis,
                    completedAtMillis = null
                )
                val nextId = dbHelper.insertTask(draftNext)
                nextTask = draftNext.copy(id = nextId)
            }
        }

        _tasksFlow.value = dbHelper.getAllTasks()
        CompletionResult(updatedTask = updated, nextRecurringTask = nextTask)
    }

    override fun snoozeTask(taskId: Long, snoozeMillis: Long, nowMillis: Long): TaskItem? = synchronized(lock) {
        val existing = dbHelper.getTaskById(taskId) ?: return null
        val updated = existing.copy(
            reminderTimeMillis = nowMillis + snoozeMillis,
            isCompleted = false,
            completedAtMillis = null
        )
        dbHelper.updateTask(updated)
        _tasksFlow.value = dbHelper.getAllTasks()
        updated
    }

    companion object {
        @Volatile
        private var instance: SqliteTaskRepository? = null

        fun getInstance(context: Context): SqliteTaskRepository {
            return instance ?: synchronized(this) {
                instance ?: SqliteTaskRepository(TaskDatabaseHelper(context)).also {
                    instance = it
                }
            }
        }
    }
}
