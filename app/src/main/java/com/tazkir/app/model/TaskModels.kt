package com.tazkir.app.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TaskPriority(val labelAr: String, val sortWeight: Int) {
    HIGH("عالية", 3),
    MEDIUM("متوسطة", 2),
    LOW("منخفضة", 1);

    companion object {
        fun fromName(name: String?): TaskPriority =
            entries.firstOrNull { it.name == name } ?: MEDIUM
    }
}

enum class TaskCategory(val labelAr: String) {
    PERSONAL("شخصي"),
    WORK("عمل"),
    SHOPPING("تسوق"),
    HEALTH("صحة"),
    OTHER("أخرى");

    companion object {
        fun fromName(name: String?): TaskCategory =
            entries.firstOrNull { it.name == name } ?: PERSONAL
    }
}

enum class RepeatInterval(val labelAr: String) {
    NONE("مرة واحدة"),
    DAILY("يومياً"),
    WEEKLY("أسبوعياً"),
    MONTHLY("شهرياً");

    companion object {
        fun fromName(name: String?): RepeatInterval =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class TaskFilter(val labelAr: String) {
    ALL("الكل"),
    TODAY("اليوم"),
    UPCOMING("القادمة"),
    OVERDUE("المتأخرة"),
    COMPLETED("المكتملة")
}

data class TaskItem(
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val reminderTimeMillis: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val category: TaskCategory = TaskCategory.PERSONAL,
    val repeatInterval: RepeatInterval = RepeatInterval.NONE,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)

data class TaskStats(
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val todayCount: Int = 0,
    val overdueCount: Int = 0,
    val completedCount: Int = 0
)

object TaskLogic {

    fun isOverdue(task: TaskItem, nowMillis: Long): Boolean {
        val reminder = task.reminderTimeMillis ?: return false
        return !task.isCompleted && reminder < nowMillis
    }

    fun isScheduledForToday(
        task: TaskItem,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val reminder = task.reminderTimeMillis ?: return false
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val taskDate = Instant.ofEpochMilli(reminder).atZone(zoneId).toLocalDate()
        return taskDate == today
    }

    fun isUpcoming(
        task: TaskItem,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val reminder = task.reminderTimeMillis ?: return false
        if (task.isCompleted) return false
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val taskDate = Instant.ofEpochMilli(reminder).atZone(zoneId).toLocalDate()
        return taskDate.isAfter(today) || (taskDate == today && reminder >= nowMillis)
    }

    fun computeNextReminderMillis(
        currentReminderMillis: Long,
        repeatInterval: RepeatInterval,
        nowMillis: Long = currentReminderMillis,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (repeatInterval == RepeatInterval.NONE) return null
        var nextZoned = Instant.ofEpochMilli(currentReminderMillis).atZone(zoneId)
        do {
            nextZoned = when (repeatInterval) {
                RepeatInterval.DAILY -> nextZoned.plusDays(1)
                RepeatInterval.WEEKLY -> nextZoned.plusWeeks(1)
                RepeatInterval.MONTHLY -> nextZoned.plusMonths(1)
                RepeatInterval.NONE -> return null
            }
        } while (nextZoned.toInstant().toEpochMilli() <= nowMillis)
        return nextZoned.toInstant().toEpochMilli()
    }

    fun filterAndSortTasks(
        tasks: List<TaskItem>,
        filter: TaskFilter,
        categoryFilter: TaskCategory?,
        query: String,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<TaskItem> {
        val normalizedQuery = query.trim().lowercase()
        return tasks
            .asSequence()
            .filter { task ->
                when (filter) {
                    TaskFilter.ALL -> !task.isCompleted
                    TaskFilter.TODAY -> !task.isCompleted && isScheduledForToday(task, nowMillis, zoneId)
                    TaskFilter.UPCOMING -> isUpcoming(task, nowMillis, zoneId)
                    TaskFilter.OVERDUE -> isOverdue(task, nowMillis)
                    TaskFilter.COMPLETED -> task.isCompleted
                }
            }
            .filter { task ->
                categoryFilter == null || task.category == categoryFilter
            }
            .filter { task ->
                if (normalizedQuery.isEmpty()) {
                    true
                } else {
                    task.title.lowercase().contains(normalizedQuery) ||
                        task.notes.lowercase().contains(normalizedQuery) ||
                        task.category.labelAr.contains(normalizedQuery)
                }
            }
            .sortedWith(
                compareBy<TaskItem>(
                    { it.isCompleted },
                    { it.reminderTimeMillis == null },
                    { it.reminderTimeMillis ?: Long.MAX_VALUE },
                    { -it.priority.sortWeight },
                    { -it.createdAtMillis }
                )
            )
            .toList()
    }

    fun computeStats(
        tasks: List<TaskItem>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TaskStats {
        val today: LocalDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        var active = 0
        var todayCount = 0
        var overdue = 0
        var completed = 0

        for (task in tasks) {
            if (task.isCompleted) {
                completed++
            } else {
                active++
                val reminder = task.reminderTimeMillis
                if (reminder != null) {
                    val taskDate = Instant.ofEpochMilli(reminder).atZone(zoneId).toLocalDate()
                    if (taskDate == today) todayCount++
                    if (reminder < nowMillis) overdue++
                }
            }
        }

        return TaskStats(
            totalCount = tasks.size,
            activeCount = active,
            todayCount = todayCount,
            overdueCount = overdue,
            completedCount = completed
        )
    }
}
