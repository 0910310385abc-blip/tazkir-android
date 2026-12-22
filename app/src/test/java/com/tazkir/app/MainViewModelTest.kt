package com.tazkir.app

import com.tazkir.app.data.CompletionResult
import com.tazkir.app.data.TaskStorage
import com.tazkir.app.model.RepeatInterval
import com.tazkir.app.model.TaskCategory
import com.tazkir.app.model.TaskFilter
import com.tazkir.app.model.TaskItem
import com.tazkir.app.model.TaskLogic
import com.tazkir.app.model.TaskPriority
import com.tazkir.app.reminder.ReminderScheduler
import com.tazkir.app.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private var fakeNow = 1_800_000_000_000L

    private class FakeTaskStorage : TaskStorage {
        private var nextId = 1L
        private val items = linkedMapOf<Long, TaskItem>()
        private val _flow = MutableStateFlow<List<TaskItem>>(emptyList())
        override val tasksFlow: StateFlow<List<TaskItem>> = _flow.asStateFlow()

        override fun reload() {
            _flow.value = items.values.toList()
        }

        override fun getAllTasks(): List<TaskItem> = items.values.toList()

        override fun getTaskById(taskId: Long): TaskItem? = items[taskId]

        override fun addTask(task: TaskItem): TaskItem {
            val saved = task.copy(id = nextId++)
            items[saved.id] = saved
            reload()
            return saved
        }

        override fun updateTask(task: TaskItem): TaskItem {
            items[task.id] = task
            reload()
            return task
        }

        override fun deleteTask(taskId: Long) {
            items.remove(taskId)
            reload()
        }

        override fun clearCompletedTasks() {
            val completedIds = items.values.filter { it.isCompleted }.map { it.id }
            completedIds.forEach { items.remove(it) }
            reload()
        }

        override fun toggleTaskCompletion(taskId: Long, nowMillis: Long): CompletionResult? {
            val existing = items[taskId] ?: return null
            val newCompleted = !existing.isCompleted
            val updated = existing.copy(
                isCompleted = newCompleted,
                completedAtMillis = if (newCompleted) nowMillis else null
            )
            items[taskId] = updated

            var nextTask: TaskItem? = null
            if (newCompleted && existing.repeatInterval != RepeatInterval.NONE && existing.reminderTimeMillis != null) {
                val nextTime = TaskLogic.computeNextReminderMillis(
                    existing.reminderTimeMillis,
                    existing.repeatInterval,
                    nowMillis
                )
                if (nextTime != null) {
                    nextTask = addTask(
                        existing.copy(
                            id = 0L,
                            reminderTimeMillis = nextTime,
                            isCompleted = false,
                            createdAtMillis = nowMillis,
                            completedAtMillis = null
                        )
                    )
                }
            }
            reload()
            return CompletionResult(updated, nextTask)
        }

        override fun snoozeTask(taskId: Long, snoozeMillis: Long, nowMillis: Long): TaskItem? {
            val existing = items[taskId] ?: return null
            val updated = existing.copy(
                reminderTimeMillis = nowMillis + snoozeMillis,
                isCompleted = false,
                completedAtMillis = null
            )
            items[taskId] = updated
            reload()
            return updated
        }
    }

    private class FakeReminderScheduler : ReminderScheduler {
        val scheduledIds = mutableListOf<Long>()
        val canceledIds = mutableListOf<Long>()

        override fun schedule(task: TaskItem) {
            scheduledIds.add(task.id)
        }

        override fun cancel(taskId: Long) {
            canceledIds.add(taskId)
        }

        override fun rescheduleAll(tasks: List<TaskItem>) {
            tasks.forEach { schedule(it) }
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `adding, snoozing, completing recurring task, and deleting updates storage and scheduler`() = runTest {
        val storage = FakeTaskStorage()
        val scheduler = FakeReminderScheduler()
        val viewModel = MainViewModel(storage, scheduler) { fakeNow }

        viewModel.saveTask(
            title = "شرب الدواء",
            notes = "بعد الفطور",
            reminderTimeMillis = fakeNow + 60_000L,
            priority = TaskPriority.HIGH,
            category = TaskCategory.HEALTH,
            repeatInterval = RepeatInterval.DAILY
        )
        advanceUntilIdle()

        val saved = storage.getAllTasks().single()
        assertEquals("شرب الدواء", saved.title)
        assertTrue(scheduler.scheduledIds.contains(saved.id))

        viewModel.snooze15Minutes(saved)
        advanceUntilIdle()
        val snoozed = storage.getTaskById(saved.id)!!
        assertEquals(fakeNow + 15 * 60 * 1000L, snoozed.reminderTimeMillis)

        viewModel.toggleTaskCompletion(snoozed)
        advanceUntilIdle()

        assertTrue(scheduler.canceledIds.contains(saved.id))
        val allAfterComplete = storage.getAllTasks()
        assertEquals(2, allAfterComplete.size)
        val nextOccurrence = allAfterComplete.first { !it.isCompleted }
        assertTrue(scheduler.scheduledIds.contains(nextOccurrence.id))

        viewModel.selectFilter(TaskFilter.COMPLETED)
        val state = viewModel.uiState.first { it.selectedFilter == TaskFilter.COMPLETED && it.visibleTasks.isNotEmpty() }
        assertEquals(1, state.visibleTasks.size)

        viewModel.clearCompletedTasks()
        advanceUntilIdle()
        assertEquals(1, storage.getAllTasks().size)
    }
}
