package com.tazkir.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tazkir.app.model.TaskItem

interface ReminderScheduler {
    fun schedule(task: TaskItem)
    fun cancel(taskId: Long)
    fun rescheduleAll(tasks: List<TaskItem>)
}

class AndroidReminderScheduler(private val context: Context) : ReminderScheduler {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun schedule(task: TaskItem) {
        val triggerAt = task.reminderTimeMillis
        if (task.id <= 0L || task.isCompleted || triggerAt == null) {
            if (task.id > 0L) cancel(task.id)
            return
        }

        val now = System.currentTimeMillis()
        if (triggerAt <= now) {
            // Do not schedule past timestamps automatically on edit/boot
            cancel(task.id)
            return
        }

        val manager = alarmManager ?: return
        val pendingIntent = buildPendingIntent(task.id)

        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canUseExact) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } catch (_: SecurityException) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    override fun cancel(taskId: Long) {
        if (taskId <= 0L) return
        val manager = alarmManager ?: return
        val pendingIntent = buildPendingIntent(taskId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    override fun rescheduleAll(tasks: List<TaskItem>) {
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            val reminder = task.reminderTimeMillis
            if (!task.isCompleted && reminder != null && reminder > now) {
                schedule(task)
            }
        }
    }

    private fun buildPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SHOW_REMINDER
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
