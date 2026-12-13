package com.clearpay.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.data.repo.ClearPayRepository
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val forceType = inputData.getString("force_type")
        NotificationDispatcher.evaluateAndSendDueNotifications(applicationContext, forceType)
        NotificationScheduler.rescheduleAll(applicationContext)
        return Result.success()
    }
}

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult: PendingResult? = goAsync()
        val triggerType = intent.getStringExtra("trigger_type")
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationDispatcher.evaluateAndSendDueNotifications(context, triggerType)
                NotificationScheduler.rescheduleAll(context)
            } finally {
                pendingResult?.finish()
            }
        }
    }
}

class BootAndTimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NotificationDispatcher.ensureChannels(context)
                NotificationScheduler.rescheduleAll(context)
            } finally {
                pendingResult?.finish()
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult: PendingResult? = goAsync()
        val periodId = intent.getLongExtra(NotificationRoutes.EXTRA_PERIOD_ID, -1L)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == NotificationRoutes.ACTION_PAYDAY_NOT_YET && periodId > 0) {
                    ClearPayRepository(context).markPaydayNotYet(periodId)
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                    nm.cancel(NotificationRoutes.ID_PAYDAY_CONFIRM)
                }
            } finally {
                pendingResult?.finish()
            }
        }
    }
}

object NotificationScheduler {
    private const val PERIODIC_SWEEP_NAME = "clearpay_periodic_reminder_sweep"
    private const val REQ_WEEKLY = 3001
    private const val REQ_PAYDAY_REVIEW = 3002
    private const val REQ_PAYDAY_CONFIRM = 3003

    suspend fun rescheduleAll(context: Context) {
        NotificationDispatcher.ensureChannels(context)
        val repo = ClearPayRepository(context)
        val snap = repo.snapshotFlow.first()
        val settings = snap.settings

        // Reliable periodic WorkManager safety sweep every 6 hours
        val workReq = PeriodicWorkRequestBuilder<ReminderWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_SWEEP_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            workReq
        )

        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.of("America/Edmonton") }

        // 1. Next Weekly Review Alarm (DST-aware via ZonedDateTime)
        if (settings.weeklyReviewEnabled) {
            val nextWeekly = computeNextWeeklyTrigger(settings, zone)
            scheduleAlarm(context, am, REQ_WEEKLY, nextWeekly.toInstant().toEpochMilli(), "weekly_review")
        } else {
            cancelAlarm(context, am, REQ_WEEKLY)
        }

        // 2. Next Payday Review & Payday Confirm Alarms
        val nextPayday = snap.summary.nextPayday ?: run {
            val today = LocalDate.now(zone)
            val anchor = runCatching { LocalDate.parse(settings.lastPaydayIso) }.getOrElse { today }
            CanadianPayrollEngine.payPeriodContaining(
                today, anchor, settings.payFrequency, settings.customPayPeriodDays
            ).payday
        }

        if (settings.paydayReviewEnabled) {
            val reviewDate = nextPayday.minusDays(settings.paydayReviewDaysBefore.toLong())
            val reviewZdt = reviewDate.atTime(settings.paydayReviewHour, 0).atZone(zone)
            if (reviewZdt.isAfter(ZonedDateTime.now(zone))) {
                scheduleAlarm(context, am, REQ_PAYDAY_REVIEW, reviewZdt.toInstant().toEpochMilli(), "payday_review")
            }
        } else {
            cancelAlarm(context, am, REQ_PAYDAY_REVIEW)
        }

        if (settings.paydayConfirmEnabled) {
            val confirmZdt = nextPayday.atTime(settings.paydayConfirmHour, 0).atZone(zone)
            if (confirmZdt.isAfter(ZonedDateTime.now(zone))) {
                scheduleAlarm(context, am, REQ_PAYDAY_CONFIRM, confirmZdt.toInstant().toEpochMilli(), "payday_confirm")
            }
        } else {
            cancelAlarm(context, am, REQ_PAYDAY_CONFIRM)
        }
    }

    fun computeNextWeeklyTrigger(settings: UserSettings, zone: ZoneId = ZoneId.of(settings.timeZoneId)): ZonedDateTime {
        val now = ZonedDateTime.now(zone)
        val targetDow = DayOfWeek.of(settings.weeklyReviewDayOfWeek.coerceIn(1, 7))
        var candidate = now.toLocalDate()
            .with(TemporalAdjusters.nextOrSame(targetDow))
            .atTime(settings.weeklyReviewHour, settings.weeklyReviewMinute)
            .atZone(zone)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusWeeks(1)
        }
        return candidate
    }

    private fun scheduleAlarm(
        context: Context,
        am: AlarmManager,
        requestCode: Int,
        triggerAtMillis: Long,
        triggerType: String
    ) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra("trigger_type", triggerType)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true

        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun cancelAlarm(context: Context, am: AlarmManager, requestCode: Int) {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }
}
