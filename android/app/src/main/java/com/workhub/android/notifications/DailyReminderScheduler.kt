package com.workhub.android.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.workhub.android.data.LocalRepository
import com.workhub.android.sync.SyncEngine
import com.workhub.android.ui.MainActivity
import java.util.Calendar

object DailyReminderScheduler {
    const val CHANNEL_ID = "workhub_daily_review"
    private const val NOTIFICATION_ID = 2026
    private const val ALARM_REQUEST_CODE = 9001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Nhắc chốt ngày & Nhật ký WorkHub",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Thông báo tức thời cuối ngày để cập nhật thực trạng, dời lịch và ghi nhật ký."
                enableVibration(true)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    fun scheduleDaily(context: Context, timeHHmm: String, enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, DailyReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val parts = timeHHmm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 17
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 30

        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerCal.timeInMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerCal.timeInMillis,
                pendingIntent
            )
        }
    }

    fun showDailyReviewNotificationNow(context: Context) {
        ensureChannel(context)
        val repo = LocalRepository(context)
        val ws = repo.readWorkspace()
        val today = SyncEngine.todayIsoDate()
        val pendingCount = ws.tasks.count {
            !it.deleted && it.status != "done" && it.scheduledDate != null && it.scheduledDate <= today
        }

        val body = if (pendingCount > 0) {
            "Bạn còn $pendingCount đầu việc cần cập nhật thực trạng hoặc dời lịch. Chạm để chốt ngày & ghi nhật ký."
        } else {
            "Bạn đã hoàn thành toàn bộ việc hôm nay! Chạm để ghi nhật ký công việc."
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, "review")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            9002,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("WorkHub — Đến giờ chốt ngày & ghi nhật ký")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    fun scheduleTaskReminders(context: Context, tasks: List<com.workhub.android.model.TaskItem>) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        val nowMs = System.currentTimeMillis()
        for (task in tasks) {
            if (task.deleted || task.status == "done" || task.reminderAt.isNullOrBlank()) continue
            val triggerMs = runCatching {
                val ldt = java.time.LocalDateTime.parse(task.reminderAt)
                ldt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull() ?: continue
            if (triggerMs <= nowMs) continue

            val reqCode = (task.id.hashCode() and 0x7FFFFFFF) % 50000 + 10000
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                putExtra("task_title", task.title)
                putExtra("task_notes", task.notes)
                putExtra("notif_id", reqCode)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        }
    }
}
