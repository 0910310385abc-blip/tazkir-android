package com.tazkir.app

import com.tazkir.app.model.RepeatInterval
import com.tazkir.app.model.TaskCategory
import com.tazkir.app.model.TaskFilter
import com.tazkir.app.model.TaskItem
import com.tazkir.app.model.TaskLogic
import com.tazkir.app.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class TaskLogicTest {

    private val zone = ZoneId.of("Africa/Tripoli")
    private val now = ZonedDateTime.of(2026, 12, 22, 10, 0, 0, 0, zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun `computeNextReminderMillis handles none, daily, weekly, and monthly`() {
        assertNull(TaskLogic.computeNextReminderMillis(now, RepeatInterval.NONE, now, zone))

        val nextDay = TaskLogic.computeNextReminderMillis(now, RepeatInterval.DAILY, now, zone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 23, 10, 0, 0, 0, zone).toInstant().toEpochMilli(),
            nextDay
        )

        val nextWeek = TaskLogic.computeNextReminderMillis(now, RepeatInterval.WEEKLY, now, zone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, zone).toInstant().toEpochMilli(),
            nextWeek
        )

        val nextMonth = TaskLogic.computeNextReminderMillis(now, RepeatInterval.MONTHLY, now, zone)
        assertEquals(
            ZonedDateTime.of(2027, 1, 22, 10, 0, 0, 0, zone).toInstant().toEpochMilli(),
            nextMonth
        )
    }

    @Test
    fun `computeNextReminderMillis skips past occurrences until future`() {
        val threeDaysAgo = ZonedDateTime.of(2026, 12, 19, 10, 0, 0, 0, zone)
            .toInstant()
            .toEpochMilli()

        val nextFuture = TaskLogic.computeNextReminderMillis(
            currentReminderMillis = threeDaysAgo,
            repeatInterval = RepeatInterval.DAILY,
            nowMillis = now,
            zoneId = zone
        )

        assertEquals(
            ZonedDateTime.of(2026, 12, 23, 10, 0, 0, 0, zone).toInstant().toEpochMilli(),
            nextFuture
        )
    }

    @Test
    fun `filterAndSortTasks filters by status, category, and Arabic search query`() {
        val overdueTask = TaskItem(
            id = 1,
            title = "دفع فاتورة الكهرباء",
            reminderTimeMillis = now - 60_000L,
            priority = TaskPriority.HIGH,
            category = TaskCategory.PERSONAL
        )
        val todayFutureTask = TaskItem(
            id = 2,
            title = "اجتماع الفريق",
            notes = "مناقشة خطة العمل",
            reminderTimeMillis = now + 3_600_000L,
            priority = TaskPriority.MEDIUM,
            category = TaskCategory.WORK
        )
        val tomorrowTask = TaskItem(
            id = 3,
            title = "شراء خضار",
            reminderTimeMillis = now + 24 * 3_600_000L,
            priority = TaskPriority.LOW,
            category = TaskCategory.SHOPPING
        )
        val completedTask = TaskItem(
            id = 4,
            title = "قراءة كتاب",
            isCompleted = true,
            completedAtMillis = now - 5_000L,
            category = TaskCategory.PERSONAL
        )

        val allTasks = listOf(tomorrowTask, completedTask, todayFutureTask, overdueTask)

        val activeSorted = TaskLogic.filterAndSortTasks(allTasks, TaskFilter.ALL, null, "", now, zone)
        assertEquals(listOf(1L, 2L, 3L), activeSorted.map { it.id })

        val todayOnly = TaskLogic.filterAndSortTasks(allTasks, TaskFilter.TODAY, null, "", now, zone)
        assertEquals(listOf(1L, 2L), todayOnly.map { it.id })

        val overdueOnly = TaskLogic.filterAndSortTasks(allTasks, TaskFilter.OVERDUE, null, "", now, zone)
        assertEquals(listOf(1L), overdueOnly.map { it.id })

        val completedOnly = TaskLogic.filterAndSortTasks(allTasks, TaskFilter.COMPLETED, null, "", now, zone)
        assertEquals(listOf(4L), completedOnly.map { it.id })

        val searchWork = TaskLogic.filterAndSortTasks(allTasks, TaskFilter.ALL, TaskCategory.WORK, "خطة", now, zone)
        assertEquals(listOf(2L), searchWork.map { it.id })
    }

    @Test
    fun `computeStats calculates accurate active, today, overdue, and completed counts`() {
        val tasks = listOf(
            TaskItem(id = 1, title = "متأخرة", reminderTimeMillis = now - 1000L),
            TaskItem(id = 2, title = "اليوم", reminderTimeMillis = now + 1000L),
            TaskItem(id = 3, title = "غداً", reminderTimeMillis = now + 25 * 3_600_000L),
            TaskItem(id = 4, title = "مكتملة", isCompleted = true)
        )

        val stats = TaskLogic.computeStats(tasks, now, zone)
        assertEquals(4, stats.totalCount)
        assertEquals(3, stats.activeCount)
        assertEquals(2, stats.todayCount)
        assertEquals(1, stats.overdueCount)
        assertEquals(1, stats.completedCount)
        assertTrue(TaskLogic.isOverdue(tasks[0], now))
        assertFalse(TaskLogic.isOverdue(tasks[3], now))
    }
}
