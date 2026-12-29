package com.workhub.android.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.workhub.android.data.LocalRepository

class DailyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        DailyReminderScheduler.showDailyReviewNotificationNow(context)
        val settings = LocalRepository(context).readWorkspace().settings
        DailyReminderScheduler.scheduleDaily(
            context = context,
            timeHHmm = settings.dailyReviewTime,
            enabled = settings.dailyReviewEnabled
        )
    }
}
