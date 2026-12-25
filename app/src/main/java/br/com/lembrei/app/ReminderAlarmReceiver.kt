package br.com.lembrei.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("task_title") ?: "Você tem uma tarefa agendada."
        val id = intent.getLongExtra("task_id", System.currentTimeMillis())
        NotificationHelper.showReminder(context, title, (id % Int.MAX_VALUE).toInt())
    }
}
