package com.workhub.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.workhub.android.R
import com.workhub.android.data.LocalRepository
import com.workhub.android.sync.SyncEngine
import com.workhub.android.ui.MainActivity

class WorkHubWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WorkHubWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val repo = LocalRepository(context)
            val ws = repo.readWorkspace()
            val today = SyncEngine.todayIsoDate()
            val pending = ws.tasks.filter {
                !it.deleted && it.status != "done" && (it.scheduledDate == null || it.scheduledDate <= today)
            }
            val lines = if (pending.isEmpty()) {
                "✓ Đã hoàn thành toàn bộ việc hôm nay!"
            } else {
                pending.take(4).joinToString("\n") { t ->
                    val timePrefix = if (!t.timeBlockStart.isNullOrBlank()) "[${t.timeBlockStart}] " else "• "
                    "$timePrefix${t.title}"
                } + if (pending.size > 4) "\n... và ${pending.size - 4} việc khác" else ""
            }

            val views = RemoteViews(context.packageName, R.layout.widget_workhub)
            views.setTextViewText(R.id.widget_header, "WorkHub • Hôm nay (${pending.size} việc)")
            views.setTextViewText(R.id.widget_body, lines)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_TAB, "tasks")
            }
            val pi = PendingIntent.getActivity(
                context,
                7701,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
