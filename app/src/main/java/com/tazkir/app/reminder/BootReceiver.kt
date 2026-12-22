package com.tazkir.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tazkir.app.data.SqliteTaskRepository

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val repository = SqliteTaskRepository.getInstance(context)
        val scheduler = AndroidReminderScheduler(context)
        scheduler.rescheduleAll(repository.getAllTasks())
    }
}
