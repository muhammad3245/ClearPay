package com.clearpay.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.clearpay.app.domain.payroll.CanadianProvince
import com.clearpay.app.domain.payroll.DeductionMode
import com.clearpay.app.domain.payroll.OvertimeRulePreset
import com.clearpay.app.domain.payroll.PayFrequency
import com.clearpay.app.domain.payroll.PayrollProfile
import com.clearpay.app.ui.theme.AppThemeId
import com.clearpay.app.ui.theme.AppearanceMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "clearpay_prefs")

enum class DateFormatOption(val label: String, val pattern: String) {
    MMM_D_YYYY("Dec 12, 2026", "MMM d, yyyy"),
    YYYY_MM_DD("2026-12-12", "yyyy-MM-dd"),
    DD_MM_YYYY("12/12/2026", "dd/MM/yyyy")
}

enum class DashboardWidgetId(val title: String) {
    BALANCE_SUMMARY("Balance & Savings"),
    NEXT_PAYCHEQUE("Next Paycheque"),
    UPCOMING_PROJECTION("After Upcoming Shifts"),
    WEEKLY_HOURS("This Week & Period"),
    CHARTS("Financial Charts"),
    SAVINGS_GOALS("Savings Goals"),
    BUDGET_SNAPSHOT("Budget Snapshot"),
    SMART_INSIGHTS("Smart Insights"),
    TAX_SUMMARY("YTD T4 & Tax Refund")
}

@Serializable
data class ShiftPreset(
    val id: String,
    val label: String,
    val clockInMinutes: Int,
    val clockOutMinutes: Int,
    val breakMinutes: Int
)

@Serializable
data class GoalSplitRule(
    val goalId: Long,
    val percent: Double
)

@Serializable
data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val lastSeenVersionCode: Int = 1,
    val demoDataSeeded: Boolean = false,
    val demoDataActive: Boolean = false,

    // Employment & Payroll (Generalized & customizable defaults)
    val employerName: String = "My Workplace",
    val hourlyWage: Double = 17.50,
    val currency: String = "CAD",
    val countryRegion: String = "Canada",
    val provinceCode: String = "AB",
    val age: Int = 25,
    val payFrequency: PayFrequency = PayFrequency.BIWEEKLY,
    val customPayPeriodDays: Int = 14,
    val paydayLagDays: Int = 0,
    val includeVacationPay4Pct: Boolean = false,
    val vacationPayPercent: Double = 4.0,
    val extraPeriodDeduction: Double = 0.0,
    val lastPaydayIso: String = LocalDate.now().minusDays(7).toString(),
    val lastPaychequeAmount: Double = 0.0,
    val lastPayPeriodHours: Double = 0.0,
    val typicalShiftHours: Double = 6.0,
    val employmentStartDateIso: String = LocalDate.now().minusMonths(1).toString(),
    val deductionMode: DeductionMode = DeductionMode.ESTIMATED_CRA,
    val manualDeductionPercent: Double = 15.0,
    val manualDeductionFixed: Double = 0.0,
    val customIncomeTaxPercent: Double = 12.0,
    val customPensionPercent: Double = 5.0,
    val customInsurancePercent: Double = 1.5,
    val applyAlbertaOvertime844: Boolean = true,
    val overtimeRulePreset: OvertimeRulePreset = OvertimeRulePreset.DAILY_8_WEEKLY_44,
    val dailyOvertimeThresholdHours: Double = 8.0,
    val weeklyOvertimeThresholdHours: Double = 44.0,
    val overtimeMultiplier: Double = 1.5,
    val statHolidayMultiplier: Double = 1.5,
    val autoBreakThresholdHours: Double = 5.0,
    val autoBreakMinutes: Int = 30,
    val taxYear: Int = 2026,
    val ytdGrossEarnings: Double = 0.0,
    val ytdFederalTaxPaid: Double = 0.0,
    val ytdProvincialTaxPaid: Double = 0.0,
    val ytdCppPaid: Double = 0.0,
    val ytdEiPaid: Double = 0.0,

    // Balances & Goals allocation
    val startingAvailableBalance: Double = 0.00,
    val defaultSavingsAllocationAmount: Double = 50.0,
    val paydaySplitPercentEnabled: Boolean = true,
    val defaultPaydaySplitPercent: Double = 50.0,
    val paydayAutoSplitRules: List<GoalSplitRule> = emptyList(),
    val monthlyBudgetLimit: Double = 300.0,

    // Appearance & Theme
    val themeId: AppThemeId = AppThemeId.CUPERTINO,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val iosFeelEnabled: Boolean = true,
    val fontScale: Float = 1.0f,
    val customFontName: String? = null,
    val customFontPath: String? = null,

    // General Settings
    val dateFormat: DateFormatOption = DateFormatOption.MMM_D_YYYY,
    val use24HourClock: Boolean = false,
    val firstDayOfWeek: Int = DayOfWeek.MONDAY.value,
    val language: String = "English",
    val dashboardSubtitleStyle: String = "EMPLOYER_REGION", // EMPLOYER_REGION, EMPLOYER_WAGE, EMPLOYER_AGE, CUSTOM
    val customSubtitleTag: String = "",
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = false,
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val hideBalances: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val compactDashboardLayout: Boolean = false,

    // Notifications
    val weeklyReviewEnabled: Boolean = true,
    val weeklyReviewDayOfWeek: Int = DayOfWeek.SUNDAY.value,
    val weeklyReviewHour: Int = 18,
    val weeklyReviewMinute: Int = 0,
    val paydayReviewEnabled: Boolean = true,
    val paydayReviewDaysBefore: Int = 1,
    val paydayReviewHour: Int = 17,
    val paydayConfirmEnabled: Boolean = true,
    val paydayConfirmHour: Int = 9,
    val savingsNotificationsEnabled: Boolean = true,
    val budgetWarningsEnabled: Boolean = true,
    val monthlyReportEnabled: Boolean = true,
    val missingShiftReminderEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStartHour: Int = 22,
    val quietHoursEndHour: Int = 7,
    val notificationSoundEnabled: Boolean = true,
    val timeZoneId: String = ZoneId.systemDefault().id,
    val lastWeeklyNotificationSentDate: String = "",
    val lastPaydayReviewSentPayday: String = "",
    val lastPaydayConfirmSentPayday: String = "",

    // Customization lists
    val customPaymentMethods: List<String> = listOf(
        "Cash", "Debit card", "Bank transfer", "Interac e-Transfer"
    ),
    val customIncomeCategories: List<String> = listOf(
        "Paycheque", "Bonus", "Tips", "Gift", "Refund", "Other"
    ),
    val customExpenseCategories: List<String> = listOf(
        "Food", "Transportation", "Shopping", "Entertainment", "Subscriptions", "Personal", "Other"
    ),
    val widgetOrder: List<DashboardWidgetId> = DashboardWidgetId.entries,
    val hiddenWidgets: Set<DashboardWidgetId> = emptySet(),

    // Quality of Life: Live Clock-In Timer & Quick Shift Presets
    val activeShiftStartMillis: Long? = null,
    val activeShiftBreakMinutes: Int = 0,
    val shiftPresets: List<ShiftPreset> = listOf(
        ShiftPreset("morning", "Morning (8:00 AM–4:00 PM)", 8 * 60, 16 * 60, 30),
        ShiftPreset("afternoon", "Afternoon (12:00–5:00 PM)", 12 * 60, 17 * 60, 30),
        ShiftPreset("evening", "Evening (4:00–8:30 PM)", 16 * 60, 20 * 60 + 30, 0)
    )
) {
    fun toPayrollProfile(): PayrollProfile {
        val otEnabled = overtimeRulePreset != OvertimeRulePreset.NONE && applyAlbertaOvertime844
        val dailyThreshold = when (overtimeRulePreset) {
            OvertimeRulePreset.CUSTOM -> dailyOvertimeThresholdHours
            else -> overtimeRulePreset.dailyThresholdHours
        }
        val weeklyThreshold = when (overtimeRulePreset) {
            OvertimeRulePreset.CUSTOM -> weeklyOvertimeThresholdHours
            else -> overtimeRulePreset.weeklyThresholdHours
        }
        val startDow = DayOfWeek.of(firstDayOfWeek.coerceIn(1, 7))
        return PayrollProfile(
            age = age,
            province = CanadianProvince.entries.firstOrNull { it.code == provinceCode } ?: CanadianProvince.AB,
            hourlyWage = hourlyWage,
            payFrequency = payFrequency,
            customPayPeriodDays = customPayPeriodDays,
            paydayLagDays = paydayLagDays,
            includeVacationPay4Pct = includeVacationPay4Pct,
            vacationPayPercent = vacationPayPercent,
            extraPeriodDeduction = extraPeriodDeduction,
            deductionMode = deductionMode,
            manualDeductionPercent = manualDeductionPercent,
            manualDeductionFixed = manualDeductionFixed,
            customIncomeTaxPercent = customIncomeTaxPercent,
            customPensionPercent = customPensionPercent,
            customInsurancePercent = customInsurancePercent,
            applyAlbertaOvertime844 = otEnabled,
            overtimeEnabled = otEnabled,
            dailyOvertimeThresholdHours = dailyThreshold,
            weeklyOvertimeThresholdHours = weeklyThreshold,
            overtimeMultiplier = overtimeMultiplier,
            statHolidayMultiplier = statHolidayMultiplier,
            firstDayOfWeek = startDow,
            ytdGrossEarnings = ytdGrossEarnings,
            ytdCppPaid = ytdCppPaid,
            ytdEiPaid = ytdEiPaid,
            taxYear = taxYear
        )
    }
}

class UserPreferencesRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val SETTINGS_JSON = stringPreferencesKey("settings_json_v1")
    }

    private fun decodeSettings(raw: String?): UserSettings {
        if (raw.isNullOrBlank()) return UserSettings()
        return runCatching {
            val decoded = json.decodeFromString<UserSettings>(raw)
            val missing = DashboardWidgetId.entries.filter { it !in decoded.widgetOrder }
            if (missing.isEmpty()) decoded else decoded.copy(widgetOrder = decoded.widgetOrder + missing)
        }.getOrElse { UserSettings() }
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        decodeSettings(prefs[Keys.SETTINGS_JSON])
    }

    suspend fun getSettings(): UserSettings = settingsFlow.first()

    suspend fun update(transform: (UserSettings) -> UserSettings) {
        context.dataStore.edit { prefs ->
            val current = decodeSettings(prefs[Keys.SETTINGS_JSON])
            val updated = transform(current)
            prefs[Keys.SETTINGS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun replace(settings: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SETTINGS_JSON] = json.encodeToString(settings)
        }
    }
}
