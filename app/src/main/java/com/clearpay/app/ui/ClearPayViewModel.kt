package com.clearpay.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clearpay.app.ClearPayApplication
import com.clearpay.app.data.db.CategoryBudgetEntity
import com.clearpay.app.data.db.PayPeriodEntity
import com.clearpay.app.data.db.RecurringExpenseEntity
import com.clearpay.app.data.db.SavingsGoalEntity
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.domain.payroll.CanadianProvince
import com.clearpay.app.domain.payroll.DeductionMode
import com.clearpay.app.domain.payroll.PayFrequency
import com.clearpay.app.notifications.NotificationDispatcher
import com.clearpay.app.notifications.NotificationRoutes
import com.clearpay.app.notifications.NotificationScheduler
import com.clearpay.app.ui.theme.AppThemeId
import com.clearpay.app.ui.theme.AppearanceMode
import com.clearpay.app.widget.ClearPayWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class MainTab(val title: String) {
    HOME("Home"),
    SHIFTS("Shifts"),
    ACTIVITY("Activity"),
    BUDGETS("Budgets"),
    GOALS("Goals")
}

sealed interface AppOverlayRoute {
    data object Settings : AppOverlayRoute
    data object ThemeSelector : AppOverlayRoute
    data object EmploymentSettings : AppOverlayRoute
    data object NotificationSettings : AppOverlayRoute
    data object GeneralSettings : AppOverlayRoute
    data object FinancialPreferences : AppOverlayRoute
    data object DataPrivacy : AppOverlayRoute
    data object AboutSupport : AppOverlayRoute
    data object GlobalSearch : AppOverlayRoute
    data object WeeklyReport : AppOverlayRoute
    data class PaychequeReview(val periodId: Long) : AppOverlayRoute
    data class PaydayConfirm(val periodId: Long) : AppOverlayRoute
    data object OnboardingReplay : AppOverlayRoute
}

class ClearPayViewModel(application: Application) : AndroidViewModel(application) {
    val repo = (application as ClearPayApplication).repository

    val snapshot: StateFlow<AppSnapshot?> = repo.snapshotFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _overlayStack = MutableStateFlow<List<AppOverlayRoute>>(emptyList())
    val overlayStack: StateFlow<List<AppOverlayRoute>> = _overlayStack.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun pushOverlay(route: AppOverlayRoute) {
        _overlayStack.value = _overlayStack.value + route
    }

    fun popOverlay(): Boolean {
        val current = _overlayStack.value
        if (current.isEmpty()) return false
        _overlayStack.value = current.dropLast(1)
        return true
    }

    fun clearOverlays() {
        _overlayStack.value = emptyList()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun handleNotificationRoute(target: String?, periodId: Long) {
        if (target.isNullOrBlank()) return
        viewModelScope.launch {
            val snap = snapshot.value
            val resolvedPeriodId = if (periodId > 0) periodId else {
                snap?.summary?.reviewReadyPeriod?.id
                    ?: snap?.summary?.awaitingPaymentPeriod?.id
                    ?: snap?.summary?.currentPayPeriod?.id
                    ?: -1L
            }
            when (target) {
                NotificationRoutes.TARGET_WEEKLY_REPORT -> pushOverlay(AppOverlayRoute.WeeklyReport)
                NotificationRoutes.TARGET_PAYCHEQUE_REVIEW -> if (resolvedPeriodId > 0) pushOverlay(AppOverlayRoute.PaychequeReview(resolvedPeriodId))
                NotificationRoutes.TARGET_PAYDAY_CONFIRM -> if (resolvedPeriodId > 0) pushOverlay(AppOverlayRoute.PaydayConfirm(resolvedPeriodId))
                NotificationRoutes.TARGET_BUDGETS -> _selectedTab.value = MainTab.BUDGETS
                NotificationRoutes.TARGET_GOALS -> _selectedTab.value = MainTab.GOALS
            }
        }
    }

    private fun refreshBackgroundHooks() {
        viewModelScope.launch {
            NotificationScheduler.rescheduleAll(getApplication())
            ClearPayWidgetProvider.refreshNow(getApplication())
        }
    }

    fun completeOnboarding(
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
        viewModelScope.launch {
            repo.completeOnboarding(
                employer, hourlyWage, currency, province, payFrequency, customDays,
                lastPayday, lastPaychequeAmount, lastPayPeriodHours, deductionMode,
                manualDeductionPct, availableMoney, currentSavings, goalName, goalTarget, seedDemoData,
                countryRegion, age, paydayLagDays, customIncomeTaxPct, customPensionPct, customInsurancePct
            )
            refreshBackgroundHooks()
        }
    }

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            repo.prefs.update(transform)
            repo.ensureAndRecalculatePayPeriods()
            refreshBackgroundHooks()
        }
    }

    fun setTheme(themeId: AppThemeId) {
        updateSettings { it.copy(themeId = themeId) }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        updateSettings { it.copy(appearanceMode = mode) }
    }

    fun setIosFeelEnabled(enabled: Boolean) {
        updateSettings { it.copy(iosFeelEnabled = enabled) }
    }

    fun updateHourlyWage(newWage: Double) {
        viewModelScope.launch {
            repo.updateWageAndRecalculateOpenShifts(newWage)
            refreshBackgroundHooks()
            showBanner("Hourly wage updated to $${String.format("%.2f", newWage)} and open pay periods recalculated.")
        }
    }

    fun saveShift(shift: ShiftEntity) {
        viewModelScope.launch {
            repo.saveShift(shift)
            refreshBackgroundHooks()
        }
    }

    fun onAppForegrounded() {
        viewModelScope.launch {
            repo.ensureAndRecalculatePayPeriods()
            refreshBackgroundHooks()
        }
    }

    fun clockInNow() {
        viewModelScope.launch {
            repo.clockInNow()
            showBanner("Clocked in! Timer is running.")
        }
    }

    fun addActiveBreakMinutes(minutes: Int) {
        viewModelScope.launch {
            repo.addActiveBreakMinutes(minutes)
        }
    }

    fun discardActiveShift() {
        viewModelScope.launch {
            repo.discardActiveShift()
            showBanner("Discarded active clock-in timer.")
        }
    }

    fun clockOutAndSaveShift(notes: String = "", isStatHoliday: Boolean = false) {
        viewModelScope.launch {
            val saved = repo.clockOutAndSaveShift(notes, isStatHoliday)
            refreshBackgroundHooks()
            if (saved != null) {
                showBanner("Clocked out & saved ${String.format("%.2f", saved.totalHours)}h shift.")
            }
        }
    }

    fun deleteShift(shift: ShiftEntity) {
        viewModelScope.launch {
            repo.deleteShift(shift)
            refreshBackgroundHooks()
        }
    }

    fun toggleShiftCancelled(shift: ShiftEntity) {
        val nextStatus = if (shift.status == ShiftStatus.CANCELLED) {
            if (LocalDate.parse(shift.dateIso).isAfter(LocalDate.now())) ShiftStatus.UPCOMING else ShiftStatus.COMPLETED
        } else {
            ShiftStatus.CANCELLED
        }
        saveShift(shift.copy(status = nextStatus))
    }

    fun markPeriodReviewed(periodId: Long) {
        viewModelScope.launch {
            repo.markPeriodReviewed(periodId)
            refreshBackgroundHooks()
            popOverlay()
            showBanner("Paycheque review saved. Next paycheque estimate updated.")
        }
    }

    fun importScheduleShifts(parsedShifts: List<com.clearpay.app.domain.schedule.ParsedScheduleShift>) {
        viewModelScope.launch {
            val count = repo.importScheduleShifts(parsedShifts)
            refreshBackgroundHooks()
            if (count > 0) {
                showBanner("Imported $count work shift${if (count == 1) "" else "s"} from schedule.")
            } else {
                showBanner("No new shifts imported (already scheduled or none selected).")
            }
        }
    }

    fun confirmPaychequeReceived(
        periodId: Long,
        actualAmount: Double,
        paymentMethod: String,
        allocateGoalId: Long?,
        allocateAmount: Double
    ) {
        viewModelScope.launch {
            repo.confirmPaychequeReceived(periodId, actualAmount, paymentMethod, allocateGoalId, allocateAmount)
            refreshBackgroundHooks()
            popOverlay()
            showBanner("Paycheque recorded! Available balance and next pay period updated.")
        }
    }

    fun confirmPaychequeWithSplits(
        periodId: Long,
        actualAmount: Double,
        paymentMethod: String,
        allocations: List<Pair<Long, Double>>
    ) {
        viewModelScope.launch {
            repo.confirmPaychequeWithSplits(periodId, actualAmount, paymentMethod, allocations)
            refreshBackgroundHooks()
            popOverlay()
            showBanner("Paycheque recorded & goal splits applied!")
        }
    }

    fun markPaydayNotYet(periodId: Long) {
        viewModelScope.launch {
            repo.markPaydayNotYet(periodId)
            refreshBackgroundHooks()
            popOverlay()
            showBanner("Marked awaiting payment. You can confirm anytime.")
        }
    }

    fun saveTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.saveTransaction(tx)
            refreshBackgroundHooks()
        }
    }

    fun importStatementEntries(entries: List<com.clearpay.app.domain.statement.ParsedStatementEntry>) {
        viewModelScope.launch {
            val count = repo.importStatementEntries(entries)
            refreshBackgroundHooks()
            if (count > 0) {
                showBanner("Imported $count transaction${if (count == 1) "" else "s"} from bank statement.")
            } else {
                showBanner("No new transactions imported (all selected items were already logged).")
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.deleteTransaction(tx)
            refreshBackgroundHooks()
        }
    }

    fun saveGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repo.saveGoal(goal)
            refreshBackgroundHooks()
        }
    }

    fun deleteGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repo.deleteGoal(goal)
            refreshBackgroundHooks()
        }
    }

    fun syncRealBankBalance(targetBankBalance: Double) {
        viewModelScope.launch {
            repo.syncRealBankBalance(targetBankBalance)
            refreshBackgroundHooks()
            showBanner("Bank balance synced to $${String.format("%.2f", targetBankBalance)}.")
        }
    }

    fun contributeToGoal(
        goalId: Long,
        amount: Double,
        note: String,
        alsoAddToBankBalance: Boolean = false
    ) {
        viewModelScope.launch {
            repo.contributeToGoal(
                goalId = goalId,
                amount = amount,
                sourceLabel = note.ifBlank { "Manual contribution" },
                alsoAddToBankBalance = alsoAddToBankBalance
            )
            refreshBackgroundHooks()
        }
    }

    fun withdrawFromGoal(goalId: Long, amount: Double, note: String) {
        viewModelScope.launch {
            repo.withdrawFromGoal(goalId, amount, note.ifBlank { "Manual withdrawal" })
            refreshBackgroundHooks()
        }
    }

    fun saveBudget(budget: CategoryBudgetEntity) {
        viewModelScope.launch { repo.saveBudget(budget) }
    }

    fun deleteBudget(budget: CategoryBudgetEntity) {
        viewModelScope.launch { repo.deleteBudget(budget) }
    }

    fun saveRecurring(item: RecurringExpenseEntity) {
        viewModelScope.launch { repo.saveRecurring(item) }
    }

    fun deleteRecurring(item: RecurringExpenseEntity) {
        viewModelScope.launch { repo.deleteRecurring(item) }
    }

    fun sendTestNotification(type: String = "weekly") {
        val ctx = getApplication<ClearPayApplication>()
        viewModelScope.launch {
            val snap = snapshot.value
            val periodId = snap?.summary?.currentPayPeriod?.id ?: -1L
            when (type) {
                "payday_review" -> NotificationDispatcher.sendPaydayReviewNotification(
                    ctx, periodId, snap?.summary?.currentPeriodHours ?: 18.0,
                    snap?.summary?.expectedNetPay ?: 230.0, snap?.settings?.currency ?: "CAD"
                )
                "payday_confirm" -> NotificationDispatcher.sendPaydayConfirmNotification(
                    ctx, periodId, snap?.summary?.expectedNetPay ?: 230.0,
                    snap?.settings?.currency ?: "CAD"
                )
                else -> NotificationDispatcher.sendTestNotification(
                    ctx,
                    "Your weekly financial review is ready.",
                    "Tap to view weekly hours, take-home pay, expenses & next week's shifts.",
                    NotificationRoutes.TARGET_WEEKLY_REPORT
                )
            }
            showBanner("Test notification sent.")
        }
    }

    fun deleteDemoData() {
        viewModelScope.launch {
            repo.deleteDemoData()
            refreshBackgroundHooks()
            showBanner("Demo data removed.")
        }
    }

    fun clearTransactionHistory() {
        viewModelScope.launch {
            repo.clearTransactionHistory()
            refreshBackgroundHooks()
            showBanner("Transaction history cleared.")
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repo.resetAllApplicationData()
            clearOverlays()
            refreshBackgroundHooks()
        }
    }
}
