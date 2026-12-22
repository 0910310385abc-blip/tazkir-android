package com.tazkir.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tazkir.app.data.TaskStorage
import com.tazkir.app.model.RepeatInterval
import com.tazkir.app.model.TaskCategory
import com.tazkir.app.model.TaskFilter
import com.tazkir.app.model.TaskItem
import com.tazkir.app.model.TaskLogic
import com.tazkir.app.model.TaskPriority
import com.tazkir.app.model.TaskStats
import com.tazkir.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val visibleTasks: List<TaskItem> = emptyList(),
    val stats: TaskStats = TaskStats(),
    val selectedFilter: TaskFilter = TaskFilter.ALL,
    val selectedCategory: TaskCategory? = null,
    val searchQuery: String = "",
    val editingTask: TaskItem? = null,
    val isSheetOpen: Boolean = false
)

class MainViewModel(
    private val storage: TaskStorage,
    private val scheduler: ReminderScheduler,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(TaskFilter.ALL)
    private val selectedCategory = MutableStateFlow<TaskCategory?>(null)
    private val searchQuery = MutableStateFlow("")
    private val editingTask = MutableStateFlow<TaskItem?>(null)
    private val isSheetOpen = MutableStateFlow(false)
    private val refreshTick = MutableStateFlow(0L)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        storage.tasksFlow,
        selectedFilter,
        selectedCategory,
        searchQuery,
        combine(editingTask, isSheetOpen, refreshTick) { edit, open, tick -> Triple(edit, open, tick) }
    ) { tasks, filter, category, query, sheetState ->
        val now = clock()
        val visible = TaskLogic.filterAndSortTasks(
            tasks = tasks,
            filter = filter,
            categoryFilter = category,
            query = query,
            nowMillis = now
        )
        val stats = TaskLogic.computeStats(tasks, now)
        MainUiState(
            visibleTasks = visible,
            stats = stats,
            selectedFilter = filter,
            selectedCategory = category,
            searchQuery = query,
            editingTask = sheetState.first,
            isSheetOpen = sheetState.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    fun refreshFromStorage() {
        storage.reload()
        refreshTick.value = clock()
    }

    fun selectFilter(filter: TaskFilter) {
        selectedFilter.value = filter
    }

    fun selectCategory(category: TaskCategory?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openAddSheet() {
        editingTask.value = null
        isSheetOpen.value = true
    }

    fun openEditSheet(task: TaskItem) {
        editingTask.value = task
        isSheetOpen.value = true
    }

    fun closeSheet() {
        isSheetOpen.value = false
        editingTask.value = null
    }

    fun saveTask(
        title: String,
        notes: String,
        reminderTimeMillis: Long?,
        priority: TaskPriority,
        category: TaskCategory,
        repeatInterval: RepeatInterval
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return

        val existing = editingTask.value
        val saved = if (existing == null) {
            val newTask = TaskItem(
                title = cleanTitle,
                notes = notes.trim(),
                reminderTimeMillis = reminderTimeMillis,
                priority = priority,
                category = category,
                repeatInterval = repeatInterval,
                isCompleted = false,
                createdAtMillis = clock()
            )
            storage.addTask(newTask)
        } else {
            val updated = existing.copy(
                title = cleanTitle,
                notes = notes.trim(),
                reminderTimeMillis = reminderTimeMillis,
                priority = priority,
                category = category,
                repeatInterval = repeatInterval
            )
            storage.updateTask(updated)
        }

        if (saved.reminderTimeMillis != null && !saved.isCompleted) {
            scheduler.schedule(saved)
        } else {
            scheduler.cancel(saved.id)
        }

        closeSheet()
        viewModelScope.launch {
            _messages.emit(
                if (existing == null) "تمت إضافة المهمة" else "تم تحديث المهمة"
            )
        }
    }

    fun toggleTaskCompletion(task: TaskItem) {
        val result = storage.toggleTaskCompletion(task.id, clock()) ?: return
        if (result.updatedTask.isCompleted) {
            scheduler.cancel(result.updatedTask.id)
            result.nextRecurringTask?.let { nextTask ->
                scheduler.schedule(nextTask)
            }
            viewModelScope.launch {
                val msg = if (result.nextRecurringTask != null) {
                    "أحسنت! تمت جدولة التذكير المتكرر القادم"
                } else {
                    "تم إنجاز المهمة"
                }
                _messages.emit(msg)
            }
        } else {
            if (result.updatedTask.reminderTimeMillis != null) {
                scheduler.schedule(result.updatedTask)
            }
        }
    }

    fun snooze15Minutes(task: TaskItem) {
        val snoozed = storage.snoozeTask(task.id, 15 * 60 * 1000L, clock()) ?: return
        scheduler.schedule(snoozed)
        viewModelScope.launch {
            _messages.emit("تم تأجيل التذكير 15 دقيقة")
        }
    }

    fun deleteTask(task: TaskItem) {
        scheduler.cancel(task.id)
        storage.deleteTask(task.id)
        viewModelScope.launch {
            _messages.emit("تم حذف المهمة")
        }
    }

    fun clearCompletedTasks() {
        storage.getAllTasks()
            .filter { it.isCompleted }
            .forEach { scheduler.cancel(it.id) }
        storage.clearCompletedTasks()
        viewModelScope.launch {
            _messages.emit("تم مسح المهام المكتملة")
        }
    }

    class Factory(
        private val storage: TaskStorage,
        private val scheduler: ReminderScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(storage, scheduler) as T
        }
    }
}
