package com.clearpay.app.data.repo

import android.content.Context
import com.clearpay.app.data.backup.BackupSerializer
import com.clearpay.app.data.backup.ClearPayBackupPayload
import com.clearpay.app.data.db.CategoryBudgetEntity
import com.clearpay.app.data.db.ClearPayDatabase
import com.clearpay.app.data.db.GoalContributionEntity
import com.clearpay.app.data.db.PayPeriodEntity
import com.clearpay.app.data.db.PayPeriodStatus
import com.clearpay.app.data.db.RecurringExpenseEntity
import com.clearpay.app.data.db.SavingsGoalEntity
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.prefs.UserPreferencesRepository
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import com.clearpay.app.domain.payroll.CanadianProvince
import com.clearpay.app.domain.payroll.DeductionMode
import com.clearpay.app.domain.payroll.PayFrequency
import com.clearpay.app.domain.payroll.PaychequeCalculation
import com.clearpay.app.domain.payroll.ShiftHoursInput
import com.clearpay.app.domain.schedule.ParsedScheduleShift
import com.clearpay.app.domain.statement.BankStatementParser
import com.clearpay.app.domain.statement.ParsedStatementEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class GoalProjection(
    val goalId: Long,
    val remaining: Double,
    val regularMonthlyPace: Double,
    val regularMonthsLeft: Int,
    val regularEstimatedDate: LocalDate,
    val projectedMonthlyPace: Double,
    val projectedBoostFromUpcoming: Double,
    val projectedMonthsLeft: Int,
    val projectedEstimatedDate: LocalDate,
    val recentMonthlyIncome: Double,
    val recentMonthlyExpenses: Double,
    val savedThisMonth: Double
)

data class YtdTaxSummary(
    val taxYear: Int,
    val ytdGross: Double,
    val ytdFederalTaxPaid: Double,
    val ytdProvincialTaxPaid: Double,
    val ytdEiPaid: Double,
    val ytdCppPaid: Double,
    val federalBpaRemaining: Double,
    val provincialBpaRemaining: Double,
    val estimatedTaxRefund: Double
)

data class FinancialSummary(
    val availableBalance: Double, // Unified single bank/wallet balance
    val totalSavings: Double,     // Total earmarked across savings goals
    val netWorth: Double,         // Unallocated safe-to-spend cash (availableBalance - totalSavings)
    val safeToSpendPerDay: Double = 0.0,
    val currentPayPeriod: PayPeriodEntity?,
    val nextPayday: LocalDate?,
    val daysUntilPayday: Long,
    val expectedNetPay: Double,
    val currentPeriodHours: Double,
    val hoursThisWeek: Double,
    val monthlyIncome: Double,
    val monthlyExpenses: Double,
    val awaitingPaymentPeriod: PayPeriodEntity?,
    val reviewReadyPeriod: PayPeriodEntity?,
    val avgWeeklyEarnings: Double,
    val avgWeeklyHours: Double,
    val monthlySavingsRatePct: Double,
    val avgMonthlyExpenses: Double,
    val upcomingShiftsCount: Int,
    val upcomingShiftsHours: Double,
    val upcomingShiftsGross: Double,
    val upcomingShiftsEstimatedNet: Double,
    val allOpenAndUpcomingEstimatedNet: Double,
    val allOpenAndUpcomingHours: Double = 0.0,
    val projectedBalanceAfterUpcoming: Double,
    val goalProjections: Map<Long, GoalProjection> = emptyMap(),
    val totalCompletedIncome: Double = 0.0,
    val totalCompletedNetExpenses: Double = 0.0,
    val weekStartIso: String = "",
    val weekEndIso: String = "",
    val ytdTaxSummary: YtdTaxSummary = YtdTaxSummary(
        taxYear = 2026,
        ytdGross = 0.0,
        ytdFederalTaxPaid = 0.0,
        ytdProvincialTaxPaid = 0.0,
        ytdEiPaid = 0.0,
        ytdCppPaid = 0.0,
        federalBpaRemaining = CanadianPayrollEngine.rules2026.federalBpaMax,
        provincialBpaRemaining = 22_769.0,
        estimatedTaxRefund = 0.0
    )
)

data class AppSnapshot(
    val settings: UserSettings,
    val shifts: List<ShiftEntity>,
    val payPeriods: List<PayPeriodEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<SavingsGoalEntity>,
    val contributions: List<GoalContributionEntity>,
    val budgets: List<CategoryBudgetEntity>,
    val recurringExpenses: List<RecurringExpenseEntity>,
    val summary: FinancialSummary
)

class ClearPayRepository(
    context: Context,
    val db: ClearPayDatabase = ClearPayDatabase.getInstance(context),
    val prefs: UserPreferencesRepository = UserPreferencesRepository(context)
) {
    private val shiftDao = db.shiftDao()
    private val payPeriodDao = db.payPeriodDao()
    private val txDao = db.transactionDao()
    private val goalDao = db.savingsGoalDao()
    private val contribDao = db.goalContributionDao()
    private val budgetDao = db.categoryBudgetDao()
    private val recurringDao = db.recurringExpenseDao()

    val snapshotFlow: Flow<AppSnapshot> = combine(
        prefs.settingsFlow,
        shiftDao.observeAll(),
        payPeriodDao.observeAll(),
        txDao.observeAll(),
        goalDao.observeAll(),
        contribDao.observeAll(),
        budgetDao.observeAll(),
        recurringDao.observeAll()
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[0] as UserSettings
        @Suppress("UNCHECKED_CAST")
        val shifts = values[1] as List<ShiftEntity>
        @Suppress("UNCHECKED_CAST")
        val periods = values[2] as List<PayPeriodEntity>
        @Suppress("UNCHECKED_CAST")
        val txs = values[3] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val goals = values[4] as List<SavingsGoalEntity>
        @Suppress("UNCHECKED_CAST")
        val contribs = values[5] as List<GoalContributionEntity>
        @Suppress("UNCHECKED_CAST")
        val budgets = values[6] as List<CategoryBudgetEntity>
        @Suppress("UNCHECKED_CAST")
        val recurring = values[7] as List<RecurringExpenseEntity>

        val summary = computeSummary(settings, shifts, periods, txs, goals, contribs)
        AppSnapshot(
            settings = settings,
            shifts = shifts,
            payPeriods = periods,
            transactions = txs,
            goals = goals,
            contributions = contribs,
            budgets = budgets,
            recurringExpenses = recurring,
            summary = summary
        )
    }

    private fun TransactionEntity.netOutOfPocket(): Double =
        if (type == TransactionType.EXPENSE) max(0.0, amount - reimbursedAmount) else amount

    private fun computeSummary(
        settings: UserSettings,
        shifts: List<ShiftEntity>,
        periods: List<PayPeriodEntity>,
        txs: List<TransactionEntity>,
        goals: List<SavingsGoalEntity>,
        contribs: List<GoalContributionEntity>
    ): FinancialSummary {
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val today = LocalDate.now(zone)

        // Unified single-account balance model:
        // Total Bank/Wallet Balance = startingBalance + completed INCOME - completed net EXPENSE (after friend splits).
        // Savings goal allocations (SAVINGS_TRANSFER / SAVINGS_WITHDRAWAL) earmark part of this balance
        // toward goals without subtracting from or double-counting your bank balance.
        var available = settings.startingAvailableBalance
        var totalCompletedIncome = 0.0
        var totalCompletedNetExpenses = 0.0
        for (tx in txs) {
            if (tx.status != TransactionStatus.COMPLETED) continue
            when (tx.type) {
                TransactionType.INCOME -> {
                    available += tx.amount
                    totalCompletedIncome += tx.amount
                }
                TransactionType.EXPENSE -> {
                    val netExp = tx.netOutOfPocket()
                    available -= netExp
                    totalCompletedNetExpenses += netExp
                }
                TransactionType.SAVINGS_TRANSFER,
                TransactionType.SAVINGS_WITHDRAWAL -> Unit
            }
        }
        available = CanadianPayrollEngine.round2(available)
        val totalSavings = CanadianPayrollEngine.round2(goals.sumOf { it.currentAmount })
        val safeToSpend = CanadianPayrollEngine.round2(max(0.0, available - totalSavings))

        // Current & overdue pay periods (accounting for payroll processing lag)
        val anchor = runCatching { LocalDate.parse(settings.lastPaydayIso) }.getOrElse { today.minusDays(7) }
        val activeWindow = CanadianPayrollEngine.payPeriodContaining(
            targetDate = today,
            anchorPayday = anchor,
            frequency = settings.payFrequency,
            customDays = settings.customPayPeriodDays,
            paydayLagDays = settings.paydayLagDays
        )

        val currentPeriod = periods
            .filter {
                it.status != PayPeriodStatus.PAID &&
                    runCatching { LocalDate.parse(it.paydayIso) }.getOrNull()?.let { pd ->
                        !pd.isBefore(today)
                    } == true
            }
            .minByOrNull { it.paydayIso }
            ?: periods.firstOrNull {
                it.startDateIso == activeWindow.startDate.toString() &&
                    it.endDateIso == activeWindow.endDate.toString()
            }
            ?: periods.firstOrNull { it.status != PayPeriodStatus.PAID }

        val awaitingPayment = periods
            .filter {
                it.status != PayPeriodStatus.PAID &&
                    runCatching { LocalDate.parse(it.paydayIso) }.getOrNull()?.let { pd ->
                        !pd.isAfter(today)
                    } == true
            }
            .minByOrNull { it.paydayIso }

        val reviewReady = periods
            .filter {
                it.status == PayPeriodStatus.OPEN &&
                    runCatching { LocalDate.parse(it.paydayIso) }.getOrNull()?.let { pd ->
                        val days = ChronoUnit.DAYS.between(today, pd)
                        days in 0L..settings.paydayReviewDaysBefore.toLong()
                    } == true
            }
            .minByOrNull { it.paydayIso }

        val nextPayday = currentPeriod?.let { runCatching { LocalDate.parse(it.paydayIso) }.getOrNull() }
            ?: activeWindow.payday
        val daysUntil = ChronoUnit.DAYS.between(today, nextPayday)

        val firstDow = DayOfWeek.of(settings.firstDayOfWeek.coerceIn(1, 7))
        val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDow))
        val weekEnd = weekStart.plusDays(6)
        val hoursThisWeek = shifts
            .filter {
                it.status != ShiftStatus.CANCELLED &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(weekStart) && !d.isAfter(weekEnd)
                    } == true
            }
            .sumOf { it.totalHours }

        val monthStart = today.withDayOfMonth(1)
        val monthlyIncome = txs
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.INCOME &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(monthStart) && !d.isAfter(today)
                    } == true
            }
            .sumOf { it.amount }

        val monthlyExpenses = txs
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.EXPENSE &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(monthStart) && !d.isAfter(today)
                    } == true
            }
            .sumOf { it.netOutOfPocket() }

        val monthlySaved = txs
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.SAVINGS_TRANSFER &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(monthStart) && !d.isAfter(today)
                    } == true
            }
            .sumOf { it.amount }

        // Smart insights over recent 4 weeks
        val fourWeeksAgo = today.minusWeeks(4)
        val recentShifts = shifts.filter {
            it.status == ShiftStatus.COMPLETED &&
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.isAfter(fourWeeksAgo) == true
        }
        val avgWeeklyHours = CanadianPayrollEngine.round2(recentShifts.sumOf { it.totalHours } / 4.0)
        val avgWeeklyEarnings = CanadianPayrollEngine.round2(
            recentShifts.sumOf { it.totalHours * it.hourlyWage } / 4.0
        )
        val savingsRate = if (monthlyIncome > 0.0) {
            ((monthlySaved / monthlyIncome) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0

        val ninetyDaysAgo = today.minusDays(90)
        val recentExpensesTotal = txs
            .filter {
                it.status == TransactionStatus.COMPLETED &&
                    it.type == TransactionType.EXPENSE &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.isAfter(ninetyDaysAgo) == true
            }
            .sumOf { it.netOutOfPocket() }
        val avgMonthlyExpenses = CanadianPayrollEngine.round2(recentExpensesTotal / 3.0)

        // Projection: What the user will earn after all upcoming shifts + all open unpaid periods
        val profile = settings.toPayrollProfile()
        val upcomingShifts = shifts.filter { it.status == ShiftStatus.UPCOMING }
        val upcomingHours = CanadianPayrollEngine.round2(upcomingShifts.sumOf { it.totalHours })
        val upcomingByPeriod = upcomingShifts.groupBy { sh ->
            val d = runCatching { LocalDate.parse(sh.dateIso) }.getOrElse { today }
            CanadianPayrollEngine.payPeriodContaining(
                d, anchor, settings.payFrequency, settings.customPayPeriodDays, settings.paydayLagDays
            )
        }
        var upcomingGrossTotal = 0.0
        var upcomingNetTotal = 0.0
        for ((_, pShifts) in upcomingByPeriod) {
            val calc = CanadianPayrollEngine.calculatePaychequeForShifts(
                shifts = pShifts.map {
                    ShiftHoursInput(
                        date = runCatching { LocalDate.parse(it.dateIso) }.getOrElse { today },
                        totalHours = it.totalHours,
                        hourlyWageOverride = it.hourlyWage,
                        isStatHoliday = it.isStatHoliday
                    )
                },
                profile = profile
            )
            upcomingGrossTotal += calc.grossEarnings
            upcomingNetTotal += calc.netPay
        }
        upcomingGrossTotal = CanadianPayrollEngine.round2(upcomingGrossTotal)
        upcomingNetTotal = CanadianPayrollEngine.round2(upcomingNetTotal)

        // All unpaid non-cancelled shifts across open/future pay periods
        val paidPeriodIds = periods.filter { it.status == PayPeriodStatus.PAID }.map { it.id }.toSet()
        val unpaidShifts = shifts.filter {
            it.status != ShiftStatus.CANCELLED && (it.payPeriodId == null || it.payPeriodId !in paidPeriodIds)
        }
        val unpaidByPeriod = unpaidShifts.groupBy { sh ->
            val d = runCatching { LocalDate.parse(sh.dateIso) }.getOrElse { today }
            CanadianPayrollEngine.payPeriodContaining(
                d, anchor, settings.payFrequency, settings.customPayPeriodDays, settings.paydayLagDays
            )
        }
        var allOpenAndUpcomingNet = 0.0
        var allOpenAndUpcomingHours = 0.0
        for ((window, pShifts) in unpaidByPeriod) {
            val hasAwaitingPeriod = periods.any {
                it.status != PayPeriodStatus.PAID &&
                    it.startDateIso == window.startDate.toString() &&
                    it.endDateIso == window.endDate.toString()
            }
            if (!window.payday.isAfter(anchor) && !hasAwaitingPeriod) continue
            val matchingPaid = periods.firstOrNull {
                it.status == PayPeriodStatus.PAID &&
                    it.startDateIso == window.startDate.toString() &&
                    it.endDateIso == window.endDate.toString()
            }
            if (matchingPaid == null) {
                val calc = CanadianPayrollEngine.calculatePaychequeForShifts(
                    shifts = pShifts.map {
                        ShiftHoursInput(
                            date = runCatching { LocalDate.parse(it.dateIso) }.getOrElse { today },
                            totalHours = it.totalHours,
                            hourlyWageOverride = it.hourlyWage,
                            isStatHoliday = it.isStatHoliday
                        )
                    },
                    profile = profile
                )
                allOpenAndUpcomingNet += calc.netPay
                allOpenAndUpcomingHours += calc.totalHours
            }
        }
        allOpenAndUpcomingNet = CanadianPayrollEngine.round2(allOpenAndUpcomingNet)
        allOpenAndUpcomingHours = CanadianPayrollEngine.round2(allOpenAndUpcomingHours)
        val projectedBalance = CanadianPayrollEngine.round2(available + allOpenAndUpcomingNet)

        // Goal completion projections: Regular Est. Month + Projected Month (based on Projected Balance, recent income/paycheques & saving habits)
        val sixtyDaysAgo = today.minusDays(60)
        val recentIncome60 = txs.filter {
            it.status == TransactionStatus.COMPLETED && it.type == TransactionType.INCOME &&
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.isAfter(sixtyDaysAgo) == true
        }.sumOf { it.amount }
        val recentPaidCheques60 = periods.filter {
            it.status == PayPeriodStatus.PAID &&
                runCatching { LocalDate.parse(it.paydayIso) }.getOrNull()?.isAfter(sixtyDaysAgo) == true
        }.sumOf { it.actualPaidAmount ?: it.estimatedNet }
        val effectiveIncome60 = max(recentIncome60, recentPaidCheques60)
        val recentMonthlyIncome = CanadianPayrollEngine.round2(
            if (effectiveIncome60 > 0.0) effectiveIncome60 / 2.0
            else max(avgWeeklyEarnings * 4.33, (currentPeriod?.estimatedNet ?: 0.0) * (CanadianPayrollEngine.periodsPerYear(profile) / 12.0))
        )
        val recentExpenses60 = txs.filter {
            it.status == TransactionStatus.COMPLETED && it.type == TransactionType.EXPENSE &&
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.isAfter(sixtyDaysAgo) == true
        }.sumOf { it.netOutOfPocket() }
        val recentMonthlyExpenses = CanadianPayrollEngine.round2(recentExpenses60 / 2.0)
        val recentMonthlySurplus = max(0.0, recentMonthlyIncome - recentMonthlyExpenses)

        val nonInitialContribs60 = contribs.filter {
            !it.sourceLabel.contains("Initial", ignoreCase = true) &&
                runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.isAfter(sixtyDaysAgo) == true
        }.sumOf { it.amount }
        val recentMonthlySavedActual = max(0.0, nonInitialContribs60 / 2.0)
        val habitSaveShare = if (recentMonthlyIncome > 0.0 && recentMonthlySavedActual > 0.0) {
            (recentMonthlySavedActual / recentMonthlyIncome).coerceIn(0.15, 0.85)
        } else {
            0.50
        }

        val periodsPerMonth = CanadianPayrollEngine.periodsPerYear(profile) / 12.0
        val defaultMonthlyAlloc = max(1.0, settings.defaultSavingsAllocationAmount * periodsPerMonth)

        val goalProjections = goals.associate { goal ->
            val remaining = CanadianPayrollEngine.round2(max(0.0, goal.targetAmount - goal.currentAmount))
            val goalSavedThisMonth = contribs.filter {
                it.goalId == goal.id &&
                    !it.sourceLabel.contains("Initial", ignoreCase = true) &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(monthStart)
                    } == true
            }.sumOf { it.amount }

            val goalContribs60 = contribs.filter {
                it.goalId == goal.id &&
                    !it.sourceLabel.contains("Initial", ignoreCase = true) &&
                    runCatching { LocalDate.parse(it.dateIso) }.getOrNull()?.isAfter(sixtyDaysAgo) == true
            }.sumOf { it.amount }
            val goalMonthlyActual = max(0.0, goalContribs60 / 2.0)

            val regularPace = CanadianPayrollEngine.round2(max(defaultMonthlyAlloc, goalMonthlyActual))
            val regularMonths = if (remaining <= 0.0) 0 else ceil(remaining / max(1.0, regularPace)).toInt()
            val regularDate = today.plusMonths(regularMonths.toLong())

            val projectedPace = CanadianPayrollEngine.round2(
                max(regularPace, max(recentMonthlySavedActual, recentMonthlySurplus * habitSaveShare))
            )
            // Share of upcoming/unpaid net earnings likely directed to this goal (primary gets full habit share; secondary splits)
            val goalCount = max(1, goals.count { it.targetAmount > it.currentAmount })
            val weight = if (goal.isPrimary || goalCount == 1) 1.0 else (1.0 / goalCount)
            val upcomingBoost = CanadianPayrollEngine.round2(allOpenAndUpcomingNet * habitSaveShare * weight)
            val remainingAfterBoost = max(0.0, remaining - upcomingBoost)
            val projectedMonths = if (remainingAfterBoost <= 0.0) 0 else ceil(remainingAfterBoost / max(1.0, projectedPace)).toInt()
            val projectedDate = today.plusMonths(projectedMonths.toLong())

            goal.id to GoalProjection(
                goalId = goal.id,
                remaining = remaining,
                regularMonthlyPace = regularPace,
                regularMonthsLeft = regularMonths,
                regularEstimatedDate = regularDate,
                projectedMonthlyPace = projectedPace,
                projectedBoostFromUpcoming = upcomingBoost,
                projectedMonthsLeft = projectedMonths,
                projectedEstimatedDate = projectedDate,
                recentMonthlyIncome = recentMonthlyIncome,
                recentMonthlyExpenses = recentMonthlyExpenses,
                savedThisMonth = CanadianPayrollEngine.round2(goalSavedThisMonth)
            )
        }

        val safeToSpendPerDay = CanadianPayrollEngine.round2(
            safeToSpend / max(1L, daysUntil).toDouble()
        )

        val paidThisTaxYear = periods.filter {
            it.status == PayPeriodStatus.PAID &&
                runCatching { LocalDate.parse(it.paydayIso).year }.getOrNull() == settings.taxYear
        }
        val ytdGross = if (settings.ytdGrossEarnings > 0.0) {
            settings.ytdGrossEarnings
        } else {
            paidThisTaxYear.sumOf { it.estimatedGross }
        }
        val ytdFed = if (settings.ytdFederalTaxPaid > 0.0) {
            settings.ytdFederalTaxPaid
        } else {
            paidThisTaxYear.sumOf { it.estimatedFederalTax }
        }
        val ytdProv = if (settings.ytdProvincialTaxPaid > 0.0) {
            settings.ytdProvincialTaxPaid
        } else {
            paidThisTaxYear.sumOf { it.estimatedProvincialTax }
        }
        val ytdEi = if (settings.ytdEiPaid > 0.0) {
            settings.ytdEiPaid
        } else {
            paidThisTaxYear.sumOf { it.estimatedEi }
        }
        val ytdCpp = if (settings.ytdCppPaid > 0.0) {
            settings.ytdCppPaid
        } else {
            paidThisTaxYear.sumOf { it.estimatedCpp }
        }
        val (fedOwed, provOwed) = CanadianPayrollEngine.estimateAnnualIncomeTaxOwed(
            ytdGross = ytdGross,
            province = profile.province,
            ytdCppPaid = ytdCpp,
            ytdEiPaid = ytdEi
        )
        val ytdSummary = YtdTaxSummary(
            taxYear = settings.taxYear,
            ytdGross = CanadianPayrollEngine.round2(ytdGross),
            ytdFederalTaxPaid = CanadianPayrollEngine.round2(ytdFed),
            ytdProvincialTaxPaid = CanadianPayrollEngine.round2(ytdProv),
            ytdEiPaid = CanadianPayrollEngine.round2(ytdEi),
            ytdCppPaid = CanadianPayrollEngine.round2(ytdCpp),
            federalBpaRemaining = CanadianPayrollEngine.round2(max(0.0, CanadianPayrollEngine.rules2026.federalBpaMax - ytdGross)),
            provincialBpaRemaining = CanadianPayrollEngine.round2(max(0.0, CanadianPayrollEngine.provincialBpa(profile.province) - ytdGross)),
            estimatedTaxRefund = CanadianPayrollEngine.round2(max(0.0, (ytdFed + ytdProv) - (fedOwed + provOwed)))
        )

        return FinancialSummary(
            availableBalance = available,
            totalSavings = totalSavings,
            netWorth = safeToSpend,
            safeToSpendPerDay = safeToSpendPerDay,
            currentPayPeriod = currentPeriod,
            nextPayday = nextPayday,
            daysUntilPayday = daysUntil,
            expectedNetPay = currentPeriod?.estimatedNet ?: 0.0,
            currentPeriodHours = currentPeriod?.estimatedHours ?: 0.0,
            hoursThisWeek = CanadianPayrollEngine.round2(hoursThisWeek),
            monthlyIncome = CanadianPayrollEngine.round2(monthlyIncome),
            monthlyExpenses = CanadianPayrollEngine.round2(monthlyExpenses),
            awaitingPaymentPeriod = awaitingPayment,
            reviewReadyPeriod = reviewReady,
            avgWeeklyEarnings = avgWeeklyEarnings,
            avgWeeklyHours = avgWeeklyHours,
            monthlySavingsRatePct = CanadianPayrollEngine.round2(savingsRate),
            avgMonthlyExpenses = avgMonthlyExpenses,
            upcomingShiftsCount = upcomingShifts.size,
            upcomingShiftsHours = upcomingHours,
            upcomingShiftsGross = upcomingGrossTotal,
            upcomingShiftsEstimatedNet = upcomingNetTotal,
            allOpenAndUpcomingEstimatedNet = allOpenAndUpcomingNet,
            allOpenAndUpcomingHours = allOpenAndUpcomingHours,
            projectedBalanceAfterUpcoming = projectedBalance,
            goalProjections = goalProjections,
            totalCompletedIncome = CanadianPayrollEngine.round2(totalCompletedIncome),
            totalCompletedNetExpenses = CanadianPayrollEngine.round2(totalCompletedNetExpenses),
            weekStartIso = weekStart.toString(),
            weekEndIso = weekEnd.toString(),
            ytdTaxSummary = ytdSummary
        )
    }

    suspend fun completeOnboarding(
        employer: String,
        hourlyWage: Double,
        currency: String,
        province: CanadianProvince,
        payFrequency: PayFrequency,
        customDays: Int,
        lastPayday: LocalDate,
        lastPaychequeAmount: Double,
        lastPayPeriodHours: Double,
        deductionMode: DeductionMode,
        manualDeductionPct: Double,
        availableMoney: Double,
        currentSavings: Double,
        goalName: String,
        goalTarget: Double,
        seedDemoData: Boolean,
        countryRegion: String = "Canada",
        age: Int = 25,
        paydayLagDays: Int = 0,
        customIncomeTaxPct: Double = 12.0,
        customPensionPct: Double = 5.0,
        customInsurancePct: Double = 1.5
    ) {
        val safeEmployer = employer.ifBlank { "My Workplace" }
        val isCanada = countryRegion.equals("Canada", ignoreCase = true)
        val otPreset = if (isCanada && province == CanadianProvince.AB) {
            com.clearpay.app.domain.payroll.OvertimeRulePreset.DAILY_8_WEEKLY_44
        } else {
            com.clearpay.app.domain.payroll.OvertimeRulePreset.WEEKLY_40
        }
        prefs.update {
            it.copy(
                onboardingCompleted = true,
                employerName = safeEmployer,
                hourlyWage = hourlyWage.coerceAtLeast(0.0),
                currency = currency.ifBlank { "CAD" },
                countryRegion = countryRegion.ifBlank { "Canada" },
                provinceCode = province.code,
                age = age.coerceIn(12, 100),
                payFrequency = payFrequency,
                customPayPeriodDays = customDays.coerceAtLeast(1),
                paydayLagDays = paydayLagDays.coerceIn(0, 14),
                lastPaydayIso = lastPayday.toString(),
                lastPaychequeAmount = lastPaychequeAmount,
                lastPayPeriodHours = lastPayPeriodHours,
                deductionMode = deductionMode,
                manualDeductionPercent = manualDeductionPct,
                customIncomeTaxPercent = customIncomeTaxPct,
                customPensionPercent = customPensionPct,
                customInsurancePercent = customInsurancePct,
                overtimeRulePreset = otPreset,
                dailyOvertimeThresholdHours = otPreset.dailyThresholdHours,
                weeklyOvertimeThresholdHours = otPreset.weeklyThresholdHours,
                startingAvailableBalance = availableMoney.coerceAtLeast(0.0),
                demoDataSeeded = seedDemoData,
                demoDataActive = seedDemoData
            )
        }

        // Create primary savings goal from onboarding if specified
        if (goalName.isNotBlank() && goalTarget > 0.0) {
            val goalId = goalDao.insert(
                SavingsGoalEntity(
                    name = goalName.trim(),
                    targetAmount = CanadianPayrollEngine.round2(goalTarget),
                    currentAmount = CanadianPayrollEngine.round2(max(0.0, currentSavings)),
                    targetDateIso = LocalDate.now().plusMonths(6).toString(),
                    isPrimary = true,
                    isDemo = false
                )
            )
            if (currentSavings > 0.0) {
                contribDao.insert(
                    GoalContributionEntity(
                        goalId = goalId,
                        amount = CanadianPayrollEngine.round2(currentSavings),
                        dateIso = LocalDate.now().toString(),
                        sourceLabel = "Initial savings balance",
                        isDemo = false
                    )
                )
            }
        } else if (currentSavings > 0.0) {
            val goalId = goalDao.insert(
                SavingsGoalEntity(
                    name = "General Savings",
                    targetAmount = max(1000.0, CanadianPayrollEngine.round2(currentSavings * 2)),
                    currentAmount = CanadianPayrollEngine.round2(currentSavings),
                    isPrimary = true,
                    isDemo = false
                )
            )
            contribDao.insert(
                GoalContributionEntity(
                    goalId = goalId,
                    amount = CanadianPayrollEngine.round2(currentSavings),
                    dateIso = LocalDate.now().toString(),
                    sourceLabel = "Initial savings balance",
                    isDemo = false
                )
            )
        }

        // Default category budgets if none exist
        if (budgetDao.getAll().isEmpty()) {
            seedDefaultBudgets(isDemo = false)
        }

        if (seedDemoData) {
            seedDemoRecords(
                employer = safeEmployer,
                wage = if (hourlyWage > 0.0) hourlyWage else 17.50,
                lastPayday = lastPayday,
                lastAmount = lastPaychequeAmount,
                lastHours = lastPayPeriodHours
            )
        }

        ensureAndRecalculatePayPeriods()
    }

    private suspend fun seedDefaultBudgets(isDemo: Boolean) {
        val defaults = listOf(
            CategoryBudgetEntity(category = "Food", monthlyLimit = 90.0, isDemo = isDemo),
            CategoryBudgetEntity(category = "Transportation", monthlyLimit = 45.0, isDemo = isDemo),
            CategoryBudgetEntity(category = "Shopping", monthlyLimit = 60.0, isDemo = isDemo),
            CategoryBudgetEntity(category = "Entertainment", monthlyLimit = 40.0, isDemo = isDemo),
            CategoryBudgetEntity(category = "Subscriptions", monthlyLimit = 25.0, isDemo = isDemo),
            CategoryBudgetEntity(category = "Personal", monthlyLimit = 35.0, isDemo = isDemo),
            CategoryBudgetEntity(category = "Other", monthlyLimit = 30.0, isDemo = isDemo)
        )
        budgetDao.insertAll(defaults)
    }

    suspend fun seedDemoRecords(
        employer: String,
        wage: Double,
        lastPayday: LocalDate,
        lastAmount: Double,
        lastHours: Double
    ) {
        val settings = prefs.getSettings()
        val today = LocalDate.now()
        val prevWindow = CanadianPayrollEngine.payPeriodContaining(
            targetDate = lastPayday,
            anchorPayday = lastPayday,
            frequency = settings.payFrequency,
            customDays = settings.customPayPeriodDays,
            paydayLagDays = settings.paydayLagDays
        )
        val currentWindow = CanadianPayrollEngine.nextPayPeriodAfter(
            current = prevWindow,
            anchorPayday = lastPayday,
            frequency = settings.payFrequency,
            customDays = settings.customPayPeriodDays,
            paydayLagDays = settings.paydayLagDays
        )

        // Past paid paycheque
        val pastPeriodId = payPeriodDao.insert(
            PayPeriodEntity(
                startDateIso = prevWindow.startDate.toString(),
                endDateIso = prevWindow.endDate.toString(),
                paydayIso = prevWindow.payday.toString(),
                status = PayPeriodStatus.PAID,
                reviewedAtMillis = System.currentTimeMillis() - 86_400_000L * 8,
                paidAtMillis = System.currentTimeMillis() - 86_400_000L * 7,
                estimatedHours = if (lastHours > 0) lastHours else 19.5,
                estimatedGross = CanadianPayrollEngine.round2((if (lastHours > 0) lastHours else 19.5) * wage),
                estimatedEi = CanadianPayrollEngine.round2((if (lastHours > 0) lastHours else 19.5) * wage * 0.0163),
                estimatedNet = if (lastAmount > 0) lastAmount else CanadianPayrollEngine.round2(19.5 * wage * 0.9837),
                actualPaidAmount = if (lastAmount > 0) lastAmount else CanadianPayrollEngine.round2(19.5 * wage * 0.9837),
                snapshotHourlyWage = wage,
                snapshotAge = settings.age,
                snapshotProvinceCode = settings.provinceCode,
                snapshotTaxYear = settings.taxYear,
                notes = "Sample prior paycheque (Demo)",
                isDemo = true
            )
        )

        // Sample shifts in current period + upcoming shift
        val sampleShifts = listOf(
            ShiftEntity(
                dateIso = currentWindow.startDate.plusDays(1).coerceAtMost(today).toString(),
                clockInMinutes = 16 * 60,
                clockOutMinutes = 20 * 60 + 30,
                breakMinutes = 0,
                totalHours = 4.5,
                hourlyWage = wage,
                employer = employer,
                status = ShiftStatus.COMPLETED,
                notes = "Evening shift (Demo)",
                isDemo = true
            ),
            ShiftEntity(
                dateIso = currentWindow.startDate.plusDays(3).coerceAtMost(today).toString(),
                clockInMinutes = 12 * 60,
                clockOutMinutes = 17 * 60,
                breakMinutes = 30,
                totalHours = 4.5,
                hourlyWage = wage,
                employer = employer,
                status = ShiftStatus.COMPLETED,
                notes = "Weekend afternoon shift (Demo)",
                isDemo = true
            ),
            ShiftEntity(
                dateIso = currentWindow.startDate.plusDays(6).coerceAtMost(today).toString(),
                clockInMinutes = 16 * 60 + 30,
                clockOutMinutes = 21 * 60,
                breakMinutes = 0,
                totalHours = 4.5,
                hourlyWage = wage,
                employer = employer,
                status = ShiftStatus.COMPLETED,
                notes = "Regular shift (Demo)",
                isDemo = true
            ),
            ShiftEntity(
                dateIso = today.plusDays(2).toString(),
                clockInMinutes = 12 * 60,
                clockOutMinutes = 16 * 60 + 30,
                breakMinutes = 0,
                totalHours = 4.5,
                hourlyWage = wage,
                employer = employer,
                status = ShiftStatus.UPCOMING,
                notes = "Scheduled upcoming shift (Demo)",
                isDemo = true
            )
        )
        shiftDao.insertAll(sampleShifts)

        // Sample transactions (notice startingAvailableBalance is independent, we add balanced recent expenses)
        val demoTxs = listOf(
            TransactionEntity(
                title = "$employer Paycheque (Sample)",
                amount = if (lastAmount > 0) lastAmount else 285.00,
                type = TransactionType.INCOME,
                category = "Paycheque",
                paymentMethod = "Bank transfer",
                dateIso = prevWindow.payday.toString(),
                status = TransactionStatus.COMPLETED,
                linkedPayPeriodId = pastPeriodId,
                notes = "Sample direct deposit",
                isDemo = true
            ),
            TransactionEntity(
                title = "Transit Pass Top-Up",
                amount = 18.50,
                type = TransactionType.EXPENSE,
                category = "Transportation",
                paymentMethod = "Debit card",
                dateIso = today.minusDays(4).toString(),
                status = TransactionStatus.COMPLETED,
                notes = "Commute (Demo)",
                isDemo = true
            ),
            TransactionEntity(
                title = "Coffee & Lunch",
                amount = 14.25,
                type = TransactionType.EXPENSE,
                category = "Food",
                paymentMethod = "Debit card",
                dateIso = today.minusDays(2).toString(),
                status = TransactionStatus.COMPLETED,
                notes = "Cafe (Demo)",
                isDemo = true
            ),
            TransactionEntity(
                title = "Music Streaming",
                amount = 10.99,
                type = TransactionType.EXPENSE,
                category = "Subscriptions",
                paymentMethod = "Debit card",
                dateIso = today.minusDays(1).toString(),
                status = TransactionStatus.COMPLETED,
                notes = "Monthly plan (Demo)",
                isDemo = true
            )
        )
        txDao.insertAll(demoTxs)

        if (recurringDao.getAll().isEmpty()) {
            recurringDao.insertAll(
                listOf(
                    RecurringExpenseEntity(
                        title = "Music Streaming",
                        amount = 10.99,
                        category = "Subscriptions",
                        paymentMethod = "Debit card",
                        dayOfMonth = 15,
                        isDemo = true
                    ),
                    RecurringExpenseEntity(
                        title = "Transit Reload",
                        amount = 20.00,
                        category = "Transportation",
                        paymentMethod = "Debit card",
                        dayOfMonth = 1,
                        isDemo = true
                    )
                )
            )
        }

        // Secondary sample goal if user only has 1
        if (goalDao.getAll().size < 2) {
            goalDao.insert(
                SavingsGoalEntity(
                    name = "Emergency Buffer",
                    targetAmount = 500.0,
                    currentAmount = 120.0,
                    targetDateIso = today.plusMonths(4).toString(),
                    isPrimary = false,
                    isDemo = true
                )
            )
        }
    }

    /**
     * Populates a standalone Beta sandbox dataset on first launch so testers can inspect
     * all Apple HIG / Liquid Glass screens immediately without altering production data.
     */
    suspend fun seedBetaPreviewIfFresh() {
        val existing = prefs.getSettings()
        if (existing.onboardingCompleted) return
        val today = LocalDate.now()
        completeOnboarding(
            employer = "Cupertino Goods",
            hourlyWage = 21.50,
            currency = "CAD",
            province = CanadianProvince.AB,
            payFrequency = PayFrequency.BIWEEKLY,
            customDays = 14,
            lastPayday = today.minusDays(8),
            lastPaychequeAmount = 486.40,
            lastPayPeriodHours = 24.0,
            deductionMode = DeductionMode.ESTIMATED_CRA,
            manualDeductionPct = 0.0,
            availableMoney = 842.60,
            currentSavings = 520.00,
            goalName = "MacBook Air M4",
            goalTarget = 1499.00,
            seedDemoData = true,
            countryRegion = "Canada",
            age = 21,
            paydayLagDays = 0
        )
        prefs.update {
            it.copy(
                themeId = com.clearpay.app.ui.theme.AppThemeId.CUPERTINO,
                dashboardSubtitleStyle = "EMPLOYER_WAGE",
                lastSeenVersionCode = 8
            )
        }
        val extraShifts = listOf(
            ShiftEntity(
                dateIso = today.plusDays(4).toString(),
                clockInMinutes = 13 * 60,
                clockOutMinutes = 19 * 60,
                breakMinutes = 30,
                totalHours = 5.5,
                hourlyWage = 21.50,
                employer = "Cupertino Goods",
                status = ShiftStatus.UPCOMING,
                notes = "Afternoon floor shift (Beta Preview)",
                isDemo = true
            )
        )
        shiftDao.insertAll(extraShifts)
        val extraTxs = listOf(
            TransactionEntity(
                title = "Blue Bottle Coffee",
                amount = 6.75,
                type = TransactionType.EXPENSE,
                category = "Food",
                paymentMethod = "Apple Pay",
                dateIso = today.minusDays(6).toString(),
                status = TransactionStatus.COMPLETED,
                notes = "Beta sample",
                isDemo = true
            ),
            TransactionEntity(
                title = "Grocery Run",
                amount = 48.20,
                type = TransactionType.EXPENSE,
                category = "Food",
                paymentMethod = "Debit card",
                dateIso = today.minusDays(3).toString(),
                status = TransactionStatus.COMPLETED,
                notes = "Beta sample",
                isDemo = true
            )
        )
        txDao.insertAll(extraTxs)
        ensureAndRecalculatePayPeriods()
    }

    /**
     * Automatically transitions UPCOMING shifts to COMPLETED once their date/clock-out time has passed.
     */
    suspend fun autoCompletePastUpcomingShifts(settingsInput: UserSettings? = null) {
        val settings = settingsInput ?: runCatching { prefs.getSettings() }.getOrDefault(UserSettings())
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val now = ZonedDateTime.now(zone)
        val today = now.toLocalDate()
        val nowMinutes = now.hour * 60 + now.minute

        for (shift in shiftDao.getAll()) {
            if (shift.status != ShiftStatus.UPCOMING) continue
            val shiftDate = runCatching { LocalDate.parse(shift.dateIso) }.getOrNull() ?: continue
            val shouldComplete = when {
                shiftDate.isBefore(today) -> true
                shiftDate == today && shift.clockOutMinutes != null -> {
                    val inMins = shift.clockInMinutes ?: 0
                    // Same-day shift whose end time has passed (midnight-crossing ends next day)
                    shift.clockOutMinutes > inMins && nowMinutes >= shift.clockOutMinutes
                }
                else -> false
            }
            if (shouldComplete) {
                shiftDao.update(shift.copy(status = ShiftStatus.COMPLETED))
            }
        }
    }

    suspend fun clockInNow() {
        prefs.update {
            if (it.activeShiftStartMillis == null) {
                it.copy(activeShiftStartMillis = System.currentTimeMillis(), activeShiftBreakMinutes = 0)
            } else it
        }
    }

    suspend fun addActiveBreakMinutes(minutes: Int) {
        prefs.update {
            it.copy(activeShiftBreakMinutes = max(0, it.activeShiftBreakMinutes + minutes))
        }
    }

    suspend fun discardActiveShift() {
        prefs.update { it.copy(activeShiftStartMillis = null, activeShiftBreakMinutes = 0) }
    }

    suspend fun clockOutAndSaveShift(notes: String = "", isStatHoliday: Boolean = false): ShiftEntity? {
        val settings = prefs.getSettings()
        val startMs = settings.activeShiftStartMillis ?: return null
        val endMs = System.currentTimeMillis()
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val startZdt = Instant.ofEpochMilli(startMs).atZone(zone)
        val endZdt = Instant.ofEpochMilli(endMs).atZone(zone)

        val elapsedMins = max(1, ((endMs - startMs) / 60_000L).toInt())
        val netMins = max(1, elapsedMins - settings.activeShiftBreakMinutes)
        val hours = CanadianPayrollEngine.round2(netMins / 60.0)

        val entity = ShiftEntity(
            dateIso = startZdt.toLocalDate().toString(),
            clockInMinutes = startZdt.hour * 60 + startZdt.minute,
            clockOutMinutes = endZdt.hour * 60 + endZdt.minute,
            breakMinutes = settings.activeShiftBreakMinutes,
            totalHours = hours,
            hourlyWage = settings.hourlyWage,
            employer = settings.employerName,
            status = ShiftStatus.COMPLETED,
            notes = notes.ifBlank { "Live clock-in shift" },
            isStatHoliday = isStatHoliday
        )
        prefs.update { it.copy(activeShiftStartMillis = null, activeShiftBreakMinutes = 0) }
        saveShift(entity)
        return entity
    }

    /**
     * Ensures the current pay period (and upcoming period) exist and recalculates
     * all OPEN / REVIEWED / AWAITING_PAYMENT periods when shifts or settings change.
     * Historical PAID periods remain locked to preserve confirmed snapshots.
     */
    suspend fun ensureAndRecalculatePayPeriods() {
        val settings = prefs.getSettings()
        autoCompletePastUpcomingShifts(settings)
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val today = LocalDate.now(zone)
        val anchor = runCatching { LocalDate.parse(settings.lastPaydayIso) }.getOrElse { today.minusDays(7) }
        val profile = settings.toPayrollProfile()

        val currentWindow = CanadianPayrollEngine.payPeriodContaining(
            targetDate = today,
            anchorPayday = anchor,
            frequency = settings.payFrequency,
            customDays = settings.customPayPeriodDays,
            paydayLagDays = settings.paydayLagDays
        )
        val nextWindow = CanadianPayrollEngine.nextPayPeriodAfter(
            current = currentWindow,
            anchorPayday = anchor,
            frequency = settings.payFrequency,
            customDays = settings.customPayPeriodDays,
            paydayLagDays = settings.paydayLagDays
        )

        val existingPeriods = payPeriodDao.getAll()
        val allShifts = shiftDao.getAll()

        // Purge stale non-PAID periods that do not match the current payday schedule or already passed anchor
        val seenOpenWindows = mutableSetOf<String>()
        val survivingPeriods = mutableListOf<PayPeriodEntity>()
        for (p in existingPeriods) {
            if (p.status == PayPeriodStatus.PAID) {
                survivingPeriods.add(p)
                continue
            }
            val pEnd = runCatching { LocalDate.parse(p.endDateIso) }.getOrNull()
            val pPayday = runCatching { LocalDate.parse(p.paydayIso) }.getOrNull()
            val expected = pEnd?.let {
                CanadianPayrollEngine.payPeriodContaining(
                    targetDate = it,
                    anchorPayday = anchor,
                    frequency = settings.payFrequency,
                    customDays = settings.customPayPeriodDays,
                    paydayLagDays = settings.paydayLagDays
                )
            }
            val key = "${p.startDateIso}|${p.endDateIso}"
            val matchesSchedule = expected != null &&
                p.startDateIso == expected.startDate.toString() &&
                p.endDateIso == expected.endDate.toString() &&
                p.paydayIso == expected.payday.toString() &&
                pPayday != null &&
                pPayday.isAfter(anchor) &&
                seenOpenWindows.add(key)

            if (matchesSchedule) {
                survivingPeriods.add(p)
            } else {
                // Detach shifts first before deleting stale schedule row; loop below re-links them cleanly
                for (s in allShifts) {
                    if (s.payPeriodId == p.id) {
                        shiftDao.update(s.copy(payPeriodId = null))
                    }
                }
                payPeriodDao.delete(p)
            }
        }
        val latestShifts = shiftDao.getAll()

        // Ensure current and next window rows exist cleanly
        for (w in listOf(currentWindow, nextWindow)) {
            val exactMatch = survivingPeriods.firstOrNull {
                it.startDateIso == w.startDate.toString() && it.endDateIso == w.endDate.toString()
            }
            if (exactMatch == null) {
                payPeriodDao.insert(
                    PayPeriodEntity(
                        startDateIso = w.startDate.toString(),
                        endDateIso = w.endDate.toString(),
                        paydayIso = w.payday.toString(),
                        status = PayPeriodStatus.OPEN,
                        snapshotHourlyWage = settings.hourlyWage,
                        snapshotAge = settings.age,
                        snapshotProvinceCode = settings.provinceCode,
                        snapshotTaxYear = settings.taxYear
                    )
                )
            }
        }

        // Recalculate all non-PAID periods
        val refreshedPeriods = payPeriodDao.getAll()
        for (period in refreshedPeriods) {
            if (period.status == PayPeriodStatus.PAID) continue
            val start = LocalDate.parse(period.startDateIso)
            val end = LocalDate.parse(period.endDateIso)
            val payday = LocalDate.parse(period.paydayIso)

            val periodShifts = latestShifts.filter { shift ->
                shift.status != ShiftStatus.CANCELLED &&
                    runCatching { LocalDate.parse(shift.dateIso) }.getOrNull()?.let { d ->
                        !d.isBefore(start) && !d.isAfter(end)
                    } == true
            }

            // Link shifts to this pay period
            for (s in periodShifts) {
                if (s.payPeriodId != period.id) {
                    shiftDao.update(s.copy(payPeriodId = period.id))
                }
            }

            val calc = CanadianPayrollEngine.calculatePaychequeForShifts(
                shifts = periodShifts.map {
                    ShiftHoursInput(
                        date = LocalDate.parse(it.dateIso),
                        totalHours = it.totalHours,
                        hourlyWageOverride = it.hourlyWage,
                        isStatHoliday = it.isStatHoliday
                    )
                },
                profile = profile
            )

            val newStatus = if (period.status == PayPeriodStatus.OPEN && !payday.isAfter(today)) {
                PayPeriodStatus.AWAITING_PAYMENT
            } else {
                period.status
            }

            payPeriodDao.update(
                period.copy(
                    status = newStatus,
                    estimatedHours = calc.totalHours,
                    estimatedGross = calc.grossEarnings,
                    estimatedFederalTax = calc.federalTax,
                    estimatedProvincialTax = calc.provincialTax,
                    estimatedCpp = calc.cppDeduction + calc.cpp2Deduction,
                    estimatedEi = calc.eiDeduction,
                    estimatedNet = calc.netPay,
                    snapshotHourlyWage = settings.hourlyWage,
                    snapshotAge = settings.age,
                    snapshotProvinceCode = settings.provinceCode,
                    snapshotTaxYear = settings.taxYear
                )
            )
        }
    }

    suspend fun importScheduleShifts(
        parsedShifts: List<ParsedScheduleShift>,
        employerOverride: String? = null
    ): Int {
        val settings = prefs.getSettings()
        val zone = runCatching { ZoneId.of(settings.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val today = LocalDate.now(zone)
        val employer = employerOverride?.takeIf { it.isNotBlank() } ?: settings.employerName

        val existingKeys = shiftDao.getAll()
            .filter { it.status != ShiftStatus.CANCELLED }
            .map { "${it.dateIso}|${it.clockInMinutes}|${it.clockOutMinutes}" }
            .toMutableSet()

        var inserted = 0
        for (item in parsedShifts.filter { it.selected }) {
            val key = "${item.date}|${item.clockInMinutes}|${item.clockOutMinutes}"
            if (key in existingKeys) continue
            existingKeys.add(key)
            val status = if (item.date.isAfter(today)) ShiftStatus.UPCOMING else ShiftStatus.COMPLETED
            shiftDao.insert(
                ShiftEntity(
                    dateIso = item.date.toString(),
                    clockInMinutes = item.clockInMinutes,
                    clockOutMinutes = item.clockOutMinutes,
                    breakMinutes = item.breakMinutes,
                    totalHours = item.totalHours,
                    hourlyWage = settings.hourlyWage,
                    employer = employer,
                    status = status,
                    notes = item.notes,
                    isStatHoliday = item.isStatHoliday
                )
            )
            inserted++
        }
        if (inserted > 0) {
            ensureAndRecalculatePayPeriods()
        }
        return inserted
    }

    suspend fun saveShift(shift: ShiftEntity): Long {
        val id = shiftDao.insert(shift)
        ensureAndRecalculatePayPeriods()
        return id
    }

    suspend fun deleteShift(shift: ShiftEntity) {
        shiftDao.delete(shift)
        ensureAndRecalculatePayPeriods()
    }

    suspend fun updateWageAndRecalculateOpenShifts(newWage: Double) {
        val settings = prefs.getSettings()
        prefs.update { it.copy(hourlyWage = newWage) }
        val openPeriodIds = payPeriodDao.getAll()
            .filter { it.status != PayPeriodStatus.PAID }
            .map { it.id }
            .toSet()
        for (s in shiftDao.getAll()) {
            if (s.payPeriodId == null || s.payPeriodId in openPeriodIds) {
                if (s.hourlyWage == settings.hourlyWage || s.status == ShiftStatus.UPCOMING) {
                    shiftDao.update(s.copy(hourlyWage = newWage))
                }
            }
        }
        ensureAndRecalculatePayPeriods()
    }

    suspend fun markPeriodReviewed(periodId: Long) {
        val period = payPeriodDao.getById(periodId) ?: return
        ensureAndRecalculatePayPeriods()
        val updated = payPeriodDao.getById(periodId) ?: period
        val payday = LocalDate.parse(updated.paydayIso)
        val status = if (!payday.isAfter(LocalDate.now())) {
            PayPeriodStatus.AWAITING_PAYMENT
        } else {
            PayPeriodStatus.REVIEWED
        }
        payPeriodDao.update(
            updated.copy(
                status = status,
                reviewedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun confirmPaychequeReceived(
        periodId: Long,
        actualAmount: Double,
        paymentMethod: String,
        allocateGoalId: Long?,
        allocateAmount: Double
    ) {
        val allocs = if (allocateGoalId != null && allocateAmount > 0.0) {
            listOf(allocateGoalId to allocateAmount)
        } else {
            emptyList()
        }
        confirmPaychequeWithSplits(periodId, actualAmount, paymentMethod, allocs)
    }

    suspend fun confirmPaychequeWithSplits(
        periodId: Long,
        actualAmount: Double,
        paymentMethod: String,
        allocations: List<Pair<Long, Double>>
    ) {
        val period = payPeriodDao.getById(periodId) ?: return
        val settings = prefs.getSettings()
        val today = LocalDate.now()
        val cleanActual = CanadianPayrollEngine.round2(max(0.0, actualAmount))

        payPeriodDao.update(
            period.copy(
                status = PayPeriodStatus.PAID,
                paidAtMillis = System.currentTimeMillis(),
                actualPaidAmount = cleanActual
            )
        )

        // Update YTD totals cleanly
        prefs.update {
            it.copy(
                lastPaydayIso = period.paydayIso,
                lastPaychequeAmount = cleanActual,
                lastPayPeriodHours = period.estimatedHours,
                ytdGrossEarnings = CanadianPayrollEngine.round2(it.ytdGrossEarnings + period.estimatedGross),
                ytdFederalTaxPaid = CanadianPayrollEngine.round2(it.ytdFederalTaxPaid + period.estimatedFederalTax),
                ytdProvincialTaxPaid = CanadianPayrollEngine.round2(it.ytdProvincialTaxPaid + period.estimatedProvincialTax),
                ytdCppPaid = CanadianPayrollEngine.round2(it.ytdCppPaid + period.estimatedCpp),
                ytdEiPaid = CanadianPayrollEngine.round2(it.ytdEiPaid + period.estimatedEi)
            )
        }

        // Record actual income transaction linked to this paycheque
        txDao.insert(
            TransactionEntity(
                title = "${settings.employerName} Paycheque",
                amount = cleanActual,
                type = TransactionType.INCOME,
                category = "Paycheque",
                paymentMethod = paymentMethod,
                dateIso = today.toString(),
                status = TransactionStatus.COMPLETED,
                linkedPayPeriodId = period.id,
                notes = "Estimated ${String.format("%.2f", period.estimatedNet)} vs Actual ${String.format("%.2f", cleanActual)}"
            )
        )

        // Multi-goal paycheque allocations (up to 100% of cleanActual, earmarked in unified balance)
        var remainingBudget = cleanActual
        for ((goalId, rawAmt) in allocations) {
            if (remainingBudget <= 0.0) break
            val cleanAlloc = CanadianPayrollEngine.round2(min(remainingBudget, max(0.0, rawAmt)))
            if (cleanAlloc > 0.0) {
                contributeToGoal(
                    goalId = goalId,
                    amount = cleanAlloc,
                    sourceLabel = "Paycheque split",
                    linkedPayPeriodId = period.id
                )
                remainingBudget = CanadianPayrollEngine.round2(remainingBudget - cleanAlloc)
            }
        }

        ensureAndRecalculatePayPeriods()
    }

    suspend fun markPaydayNotYet(periodId: Long) {
        val period = payPeriodDao.getById(periodId) ?: return
        if (period.status != PayPeriodStatus.PAID) {
            payPeriodDao.update(period.copy(status = PayPeriodStatus.AWAITING_PAYMENT))
        }
    }

    suspend fun syncRealBankBalance(targetBankBalance: Double) {
        val cleanTarget = CanadianPayrollEngine.round2(max(0.0, targetBankBalance))
        val txs = txDao.getAll()
        var income = 0.0
        var netExpenses = 0.0
        for (tx in txs) {
            if (tx.status != TransactionStatus.COMPLETED) continue
            when (tx.type) {
                TransactionType.INCOME -> income += tx.amount
                TransactionType.EXPENSE -> netExpenses += tx.netOutOfPocket()
                TransactionType.SAVINGS_TRANSFER,
                TransactionType.SAVINGS_WITHDRAWAL -> Unit
            }
        }
        val neededStart = CanadianPayrollEngine.round2(cleanTarget - income + netExpenses)
        prefs.update { it.copy(startingAvailableBalance = neededStart) }
    }

    suspend fun contributeToGoal(
        goalId: Long,
        amount: Double,
        sourceLabel: String = "Savings contribution",
        linkedPayPeriodId: Long? = null,
        alsoAddToBankBalance: Boolean = false
    ) {
        val goal = goalDao.getById(goalId) ?: return
        val clean = CanadianPayrollEngine.round2(max(0.0, amount))
        if (clean <= 0.0) return

        if (alsoAddToBankBalance) {
            txDao.insert(
                TransactionEntity(
                    title = "Deposit for ${goal.name}",
                    amount = clean,
                    type = TransactionType.INCOME,
                    category = "Other",
                    paymentMethod = "Bank transfer",
                    dateIso = LocalDate.now().toString(),
                    status = TransactionStatus.COMPLETED,
                    linkedGoalId = goalId,
                    notes = sourceLabel
                )
            )
        }

        goalDao.update(goal.copy(currentAmount = CanadianPayrollEngine.round2(goal.currentAmount + clean)))
        contribDao.insert(
            GoalContributionEntity(
                goalId = goalId,
                amount = clean,
                dateIso = LocalDate.now().toString(),
                sourceLabel = sourceLabel,
                linkedPayPeriodId = linkedPayPeriodId
            )
        )
        // Earmark record (unified single-balance model does not subtract from bank balance)
        txDao.insert(
            TransactionEntity(
                title = "Earmarked for ${goal.name}",
                amount = clean,
                type = TransactionType.SAVINGS_TRANSFER,
                category = "Savings",
                paymentMethod = "Internal earmark",
                dateIso = LocalDate.now().toString(),
                status = TransactionStatus.COMPLETED,
                linkedGoalId = goalId,
                linkedPayPeriodId = linkedPayPeriodId,
                notes = sourceLabel
            )
        )
    }

    suspend fun withdrawFromGoal(goalId: Long, amount: Double, reason: String = "Goal withdrawal") {
        val goal = goalDao.getById(goalId) ?: return
        val clean = CanadianPayrollEngine.round2(min(goal.currentAmount, max(0.0, amount)))
        if (clean <= 0.0) return

        goalDao.update(goal.copy(currentAmount = CanadianPayrollEngine.round2(goal.currentAmount - clean)))
        contribDao.insert(
            GoalContributionEntity(
                goalId = goalId,
                amount = -clean,
                dateIso = LocalDate.now().toString(),
                sourceLabel = reason
            )
        )
        txDao.insert(
            TransactionEntity(
                title = "Withdrawal from ${goal.name}",
                amount = clean,
                type = TransactionType.SAVINGS_WITHDRAWAL,
                category = "Savings",
                paymentMethod = "Internal transfer",
                dateIso = LocalDate.now().toString(),
                status = TransactionStatus.COMPLETED,
                linkedGoalId = goalId,
                notes = reason
            )
        )
    }

    suspend fun saveGoal(goal: SavingsGoalEntity): Long = goalDao.insert(goal)

    suspend fun deleteGoal(goal: SavingsGoalEntity) {
        contribDao.deleteForGoal(goal.id)
        goalDao.delete(goal)
    }

    suspend fun saveTransaction(tx: TransactionEntity): Long = txDao.insert(tx)

    suspend fun importStatementEntries(entries: List<ParsedStatementEntry>): Int {
        val selected = entries.filter { it.selected }
        if (selected.isEmpty()) return 0
        val existing = txDao.getAll()
        val existingHashes = existing.mapNotNull { it.importHash }.toMutableSet()
        existing.forEach {
            existingHashes.add(BankStatementParser.computeFingerprint(it.dateIso, it.amount, it.type, it.title))
        }

        val toInsert = mutableListOf<TransactionEntity>()
        for (entry in selected) {
            if (entry.importHash in existingHashes) continue
            existingHashes.add(entry.importHash)
            toInsert.add(BankStatementParser.toTransactionEntity(entry))
        }
        if (toInsert.isNotEmpty()) {
            txDao.insertAll(toInsert)
        }
        return toInsert.size
    }

    suspend fun deleteTransaction(tx: TransactionEntity) = txDao.delete(tx)

    suspend fun saveBudget(budget: CategoryBudgetEntity): Long = budgetDao.insert(budget)

    suspend fun deleteBudget(budget: CategoryBudgetEntity) = budgetDao.delete(budget)

    suspend fun saveRecurring(item: RecurringExpenseEntity): Long = recurringDao.insert(item)

    suspend fun deleteRecurring(item: RecurringExpenseEntity) = recurringDao.delete(item)

    suspend fun deleteDemoData() {
        shiftDao.deleteDemo()
        payPeriodDao.deleteDemo()
        txDao.deleteDemo()
        goalDao.deleteDemo()
        contribDao.deleteDemo()
        budgetDao.deleteDemo()
        recurringDao.deleteDemo()
        prefs.update { it.copy(demoDataActive = false) }
        ensureAndRecalculatePayPeriods()
    }

    suspend fun clearTransactionHistory() {
        txDao.deleteAll()
    }

    suspend fun resetAllApplicationData() {
        shiftDao.deleteAll()
        payPeriodDao.deleteAll()
        txDao.deleteAll()
        goalDao.deleteAll()
        contribDao.deleteAll()
        budgetDao.deleteAll()
        recurringDao.deleteAll()
        prefs.replace(UserSettings())
    }

    suspend fun buildBackupJson(): String {
        val payload = ClearPayBackupPayload(
            exportedAtIso = java.time.ZonedDateTime.now().toString(),
            settings = prefs.getSettings(),
            shifts = shiftDao.getAll(),
            payPeriods = payPeriodDao.getAll(),
            transactions = txDao.getAll(),
            savingsGoals = goalDao.getAll(),
            goalContributions = contribDao.getAll(),
            categoryBudgets = budgetDao.getAll(),
            recurringExpenses = recurringDao.getAll()
        )
        return BackupSerializer.encodeBackup(payload)
    }

    suspend fun buildCsvExport(): String {
        val settings = prefs.getSettings()
        return BackupSerializer.exportTransactionsCsv(
            transactions = txDao.getAll(),
            shifts = shiftDao.getAll(),
            currency = settings.currency
        )
    }

    suspend fun restoreFromBackupJson(rawJson: String): Result<Unit> {
        val decoded = BackupSerializer.decodeBackup(rawJson)
        if (decoded.isFailure) return Result.failure(decoded.exceptionOrNull()!!)
        val p = decoded.getOrThrow()
        shiftDao.deleteAll()
        payPeriodDao.deleteAll()
        txDao.deleteAll()
        goalDao.deleteAll()
        contribDao.deleteAll()
        budgetDao.deleteAll()
        recurringDao.deleteAll()

        prefs.replace(p.settings)
        shiftDao.insertAll(p.shifts)
        payPeriodDao.insertAll(p.payPeriods)
        txDao.insertAll(p.transactions)
        goalDao.insertAll(p.savingsGoals)
        contribDao.insertAll(p.goalContributions)
        budgetDao.insertAll(p.categoryBudgets)
        recurringDao.insertAll(p.recurringExpenses)
        return Result.success(Unit)
    }

    fun previewCalculation(
        hours: Double,
        wage: Double,
        settings: UserSettings
    ): PaychequeCalculation {
        val profile = settings.toPayrollProfile().copy(hourlyWage = wage)
        return CanadianPayrollEngine.calculatePaychequeFromGross(
            grossEarnings = hours * wage,
            regularHours = hours,
            overtimeHours = 0.0,
            profile = profile
        )
    }
}
