package com.clearpay.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.clearpay.app.MainActivity
import com.clearpay.app.R
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.data.repo.ClearPayRepository
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

object NotificationRoutes {
    const val EXTRA_NAV_TARGET = "clearpay_nav_target"
    const val EXTRA_PERIOD_ID = "clearpay_period_id"
    const val TARGET_WEEKLY_REPORT = "weekly_report"
    const val TARGET_PAYCHEQUE_REVIEW = "paycheque_review"
    const val TARGET_PAYDAY_CONFIRM = "payday_confirm"
    const val TARGET_BUDGETS = "budgets"
    const val TARGET_GOALS = "goals"

    const val ACTION_PAYDAY_NOT_YET = "com.clearpay.app.ACTION_PAYDAY_NOT_YET"
    const val ACTION_PAYDAY_YES = "com.clearpay.app.ACTION_PAYDAY_YES"

    const val CHANNEL_PAYDAY = "clearpay_payday"
    const val CHANNEL_WEEKLY = "clearpay_weekly"
    const val CHANNEL_INSIGHTS = "clearpay_insights"

    const val ID_WEEKLY_REVIEW = 1001
    const val ID_PAYDAY_REVIEW = 1002
    const val ID_PAYDAY_CONFIRM = 1003
    const val ID_SMART_ALERT = 1004
}

object NotificationDispatcher {

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    NotificationRoutes.CHANNEL_PAYDAY,
                    "Payday & Shift Reviews",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Pre-payday shift reviews and payday confirmations."
                },
                NotificationChannel(
                    NotificationRoutes.CHANNEL_WEEKLY,
                    "Weekly Financial Review",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Combined Sunday financial and shift review summary."
                },
                NotificationChannel(
                    NotificationRoutes.CHANNEL_INSIGHTS,
                    "Savings & Budget Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Savings milestones, budget warnings, and recurring bills."
                }
            )
            channels.forEach { nm.createNotificationChannel(it) }
        }
    }

    fun isQuietHoursNow(settings: UserSettings): Boolean {
        if (!settings.quietHoursEnabled) return false
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val hour = ZonedDateTime.now(zone).hour
        val start = settings.quietHoursStartHour
        val end = settings.quietHoursEndHour
        return if (start < end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    suspend fun evaluateAndSendDueNotifications(context: Context, forceCheckType: String? = null) {
        ensureChannels(context)
        val repo = ClearPayRepository(context)
        val snap = repo.snapshotFlow.first()
        val settings = snap.settings
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.of("America/Edmonton") }
        val now = ZonedDateTime.now(zone)
        val today = now.toLocalDate()

        if (isQuietHoursNow(settings) && forceCheckType == null) return

        // 1. Pre-payday review (1 day before payday)
        val reviewPeriod = snap.summary.reviewReadyPeriod
        if (settings.paydayReviewEnabled &&
            reviewPeriod != null &&
            settings.lastPaydayReviewSentPayday != reviewPeriod.paydayIso &&
            (forceCheckType == "payday_review" || now.hour >= settings.paydayReviewHour)
        ) {
            sendPaydayReviewNotification(
                context = context,
                periodId = reviewPeriod.id,
                hours = reviewPeriod.estimatedHours,
                estimatedNet = reviewPeriod.estimatedNet,
                currency = settings.currency
            )
            repo.prefs.update { it.copy(lastPaydayReviewSentPayday = reviewPeriod.paydayIso) }
        }

        // 2. Payday confirmation (on or past payday while not paid)
        val paydayPeriod = snap.summary.awaitingPaymentPeriod
        if (settings.paydayConfirmEnabled &&
            paydayPeriod != null &&
            settings.lastPaydayConfirmSentPayday != paydayPeriod.paydayIso &&
            (forceCheckType == "payday_confirm" || now.hour >= settings.paydayConfirmHour)
        ) {
            sendPaydayConfirmNotification(
                context = context,
                periodId = paydayPeriod.id,
                estimatedNet = paydayPeriod.estimatedNet,
                currency = settings.currency
            )
            repo.prefs.update { it.copy(lastPaydayConfirmSentPayday = paydayPeriod.paydayIso) }
        }

        // 3. Combined Weekly Review (Sunday 6:00 PM default)
        val isTargetDay = now.dayOfWeek.value == settings.weeklyReviewDayOfWeek
        val pastTime = now.hour > settings.weeklyReviewHour ||
            (now.hour == settings.weeklyReviewHour && now.minute >= settings.weeklyReviewMinute)
        if (settings.weeklyReviewEnabled &&
            settings.lastWeeklyNotificationSentDate != today.toString() &&
            ((isTargetDay && pastTime) || forceCheckType == "weekly_review")
        ) {
            sendCombinedWeeklyReviewNotification(context, repo, settings, today)
            repo.prefs.update { it.copy(lastWeeklyNotificationSentDate = today.toString()) }
        }
    }

    suspend fun sendCombinedWeeklyReviewNotification(
        context: Context,
        repo: ClearPayRepository,
        settings: UserSettings,
        today: LocalDate
    ) {
        ensureChannels(context)
        val snap = repo.snapshotFlow.first()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val weekEnd = weekStart.plusDays(6)

        val weekShifts = snap.shifts.filter {
            it.status != ShiftStatus.CANCELLED &&
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                    !d.isBefore(weekStart) && !d.isAfter(weekEnd)
                } == true
        }
        val weekHours = weekShifts.sumOf { it.totalHours }
        val weekCalc = CanadianPayrollEngine.calculatePaychequeFromGross(
            grossEarnings = weekHours * settings.hourlyWage,
            regularHours = weekHours,
            profile = settings.toPayrollProfile()
        )
        val weekExpenses = snap.transactions
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.EXPENSE &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(weekStart) && !d.isAfter(weekEnd)
                    } == true
            }
            .sumOf { it.amount }

        val primaryGoal = snap.goals.firstOrNull()
        val goalText = if (primaryGoal != null && primaryGoal.targetAmount > 0) {
            val pct = ((primaryGoal.currentAmount / primaryGoal.targetAmount) * 100.0).toInt().coerceIn(0, 100)
            "${primaryGoal.name}: $pct%"
        } else {
            "Saved: $${String.format("%.2f", snap.summary.totalSavings)}"
        }

        val summaryLine = "${String.format("%.1f", weekHours)}h worked · Est. take-home $${String.format("%.2f", weekCalc.netPay)} · Spent $${String.format("%.2f", weekExpenses)}"
        val bigText = buildString {
            appendLine("Hours worked this week: ${String.format("%.2f", weekHours)}h")
            appendLine("Gross earnings: $${String.format("%.2f", weekCalc.grossEarnings)} · Est. take-home: $${String.format("%.2f", weekCalc.netPay)}")
            appendLine("Weekly expenses: $${String.format("%.2f", weekExpenses)}")
            appendLine("Total saved: $${String.format("%.2f", snap.summary.totalSavings)} ($goalText)")
            appendLine("Next payday (${snap.summary.nextPayday ?: "Soon"}): Est. $${String.format("%.2f", snap.summary.expectedNetPay)}")
            append("Tap to open your full report and review next week's shifts.")
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationRoutes.EXTRA_NAV_TARGET, NotificationRoutes.TARGET_WEEKLY_REPORT)
        }
        val pi = PendingIntent.getActivity(
            context,
            NotificationRoutes.ID_WEEKLY_REVIEW,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, NotificationRoutes.CHANNEL_WEEKLY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Your weekly financial review is ready.")
            .setContentText(summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setSilent(!settings.notificationSoundEnabled)
            .build()

        nm.notify(NotificationRoutes.ID_WEEKLY_REVIEW, notification)
    }

    fun sendPaydayReviewNotification(
        context: Context,
        periodId: Long,
        hours: Double,
        estimatedNet: Double,
        currency: String
    ) {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationRoutes.EXTRA_NAV_TARGET, NotificationRoutes.TARGET_PAYCHEQUE_REVIEW)
            putExtra(NotificationRoutes.EXTRA_PERIOD_ID, periodId)
        }
        val pi = PendingIntent.getActivity(
            context,
            NotificationRoutes.ID_PAYDAY_REVIEW,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, NotificationRoutes.CHANNEL_PAYDAY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Your payday is tomorrow! Let's review your earnings.")
            .setContentText("${String.format("%.2f", hours)}h logged · Est. take-home $${String.format("%.2f", estimatedNet)} $currency")
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(NotificationRoutes.ID_PAYDAY_REVIEW, notification)
    }

    fun sendPaydayConfirmNotification(
        context: Context,
        periodId: Long,
        estimatedNet: Double,
        currency: String
    ) {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationRoutes.EXTRA_NAV_TARGET, NotificationRoutes.TARGET_PAYDAY_CONFIRM)
            putExtra(NotificationRoutes.EXTRA_PERIOD_ID, periodId)
        }
        val pi = PendingIntent.getActivity(
            context,
            NotificationRoutes.ID_PAYDAY_CONFIRM,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val yesIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationRoutes.EXTRA_NAV_TARGET, NotificationRoutes.TARGET_PAYDAY_CONFIRM)
            putExtra(NotificationRoutes.EXTRA_PERIOD_ID, periodId)
        }
        val yesPi = PendingIntent.getActivity(
            context,
            NotificationRoutes.ID_PAYDAY_CONFIRM + 10,
            yesIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notYetIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationRoutes.ACTION_PAYDAY_NOT_YET
            putExtra(NotificationRoutes.EXTRA_PERIOD_ID, periodId)
        }
        val notYetPi = PendingIntent.getBroadcast(
            context,
            NotificationRoutes.ID_PAYDAY_CONFIRM + 11,
            notYetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, NotificationRoutes.CHANNEL_PAYDAY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("It's payday! Have you received your paycheque?")
            .setContentText("Estimated take-home: $${String.format("%.2f", estimatedNet)} $currency")
            .setContentIntent(pi)
            .addAction(0, "Yes, I've been paid", yesPi)
            .addAction(0, "Not yet", notYetPi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        nm.notify(NotificationRoutes.ID_PAYDAY_CONFIRM, notification)
    }

    fun sendTestNotification(context: Context, title: String, body: String, target: String = NotificationRoutes.TARGET_WEEKLY_REPORT) {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationRoutes.EXTRA_NAV_TARGET, target)
        }
        val pi = PendingIntent.getActivity(
            context,
            9999,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val n = NotificationCompat.Builder(context, NotificationRoutes.CHANNEL_WEEKLY)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(9999, n)
    }
}
