package com.workhub.android.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.workhub.android.data.LocalRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            val settings = LocalRepository(context).readWorkspace().settings
            DailyReminderScheduler.scheduleDaily(
                context = context,
                timeHHmm = settings.dailyReviewTime,
                enabled = settings.dailyReviewEnabled
            )
        }
    }
}
