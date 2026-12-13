package com.clearpay.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.clearpay.app.MainActivity
import com.clearpay.app.R
import com.clearpay.app.data.repo.ClearPayRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

class ClearPayWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun refreshNow(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, ClearPayWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    updateAllWidgets(context, mgr, ids)
                }
            }
        }

        private suspend fun updateAllWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val snap = ClearPayRepository(context).snapshotFlow.first()
            val summary = snap.summary
            val paydayText = summary.nextPayday?.format(DateTimeFormatter.ofPattern("MMM d")) ?: "Not set"
            val expectedText = "$${String.format("%.2f", summary.expectedNetPay)} ${snap.settings.currency}"
            val goal = snap.goals.firstOrNull()
            val goalText = if (goal != null && goal.targetAmount > 0) {
                val pct = ((goal.currentAmount / goal.targetAmount) * 100.0).toInt().coerceIn(0, 100)
                "${goal.name} · $pct%"
            } else {
                "Saved $${String.format("%.2f", summary.totalSavings)}"
            }

            val openIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (id in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_clearpay).apply {
                    setTextViewText(R.id.widget_payday, "Next Payday: $paydayText")
                    setTextViewText(R.id.widget_amount, expectedText)
                    setTextViewText(R.id.widget_goal, goalText)
                    setOnClickPendingIntent(R.id.widget_root, pi)
                }
                appWidgetManager.updateAppWidget(id, views)
            }
        }
    }
}
