package br.com.lembrei.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object NotificationHelper {
    const val CHANNEL_ID = "lembrei_alertas"
    const val TEST_NOTIFICATION_ID = 90001

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Lembretes e locais próximos", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alertas de tarefas e oportunidades próximas"
                enableVibration(true)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun showTest(context: Context) {
        createChannel(context)
        val openApp = PendingIntent.getActivity(context, TEST_NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Lembrei: teste concluído")
            .setContentText("As notificações do aplicativo estão autorizadas.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Esta é uma notificação de teste. Se você recebeu este aviso, o Android permitiu que o Lembrei publicasse notificações."))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
    }

    fun showReminder(context: Context, title: String, notificationId: Int) {
        createChannel(context)
        val openApp = PendingIntent.getActivity(context, notificationId,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Lembrete")
            .setContentText(title)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun showNearby(context: Context, place: String, task: String, notificationId: Int) {
        val openApp = PendingIntent.getActivity(context, notificationId,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Você está próximo de $place")
            .setContentText("Quer aproveitar para: $task?")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Você está próximo de $place. Quer aproveitar para: $task?"))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        try { NotificationManagerCompat.from(context).notify(notificationId, notification) } catch (_: SecurityException) { }
    }

    fun syncReminders(context: Context, tasks: List<ReminderTask>) {
        val alarm = context.getSystemService(AlarmManager::class.java)
        tasks.forEach { task ->
            val requestCode = (task.id % Int.MAX_VALUE).toInt()
            val intent = Intent(context, ReminderAlarmReceiver::class.java).putExtra("task_id", task.id).putExtra("task_title", task.title)
            val pending = PendingIntent.getBroadcast(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (task.done || task.dueAt == null || task.dueAt <= System.currentTimeMillis()) {
                alarm.cancel(pending)
            } else {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarm.canScheduleExactAlarms()) {
                        alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.dueAt, pending)
                    } else {
                        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.dueAt, pending)
                    }
                } catch (_: SecurityException) {
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.dueAt, pending)
                }
            }
        }
    }
}
