package com.tazkir.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tazkir.app.data.SqliteTaskRepository

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return

        val repository = SqliteTaskRepository.getInstance(context)
        val scheduler = AndroidReminderScheduler(context)

        when (action) {
            ACTION_SHOW_REMINDER -> {
                val task = repository.getTaskById(taskId) ?: return
                if (!task.isCompleted) {
                    NotificationHelper.showTaskReminder(context, task)
                }
            }

            ACTION_COMPLETE -> {
                NotificationHelper.cancelNotification(context, taskId)
                scheduler.cancel(taskId)
                val task = repository.getTaskById(taskId) ?: return
                if (!task.isCompleted) {
                    val result = repository.toggleTaskCompletion(taskId)
                    result?.nextRecurringTask?.let { nextTask ->
                        scheduler.schedule(nextTask)
                    }
                }
            }

            ACTION_SNOOZE -> {
                NotificationHelper.cancelNotification(context, taskId)
                val snoozed = repository.snoozeTask(taskId, SNOOZE_15_MINUTES_MS)
                if (snoozed != null) {
                    scheduler.schedule(snoozed)
                }
            }
        }
    }

    companion object {
        const val ACTION_SHOW_REMINDER = "com.tazkir.app.ACTION_SHOW_REMINDER"
        const val ACTION_COMPLETE = "com.tazkir.app.ACTION_COMPLETE"
        const val ACTION_SNOOZE = "com.tazkir.app.ACTION_SNOOZE"
        const val EXTRA_TASK_ID = "extra_task_id"
        private const val SNOOZE_15_MINUTES_MS = 15 * 60 * 1000L
    }
}
