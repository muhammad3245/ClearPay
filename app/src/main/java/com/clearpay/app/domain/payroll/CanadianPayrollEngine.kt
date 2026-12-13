package com.clearpay.app.domain.payroll

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class PayFrequency(
    val displayName: String,
    val periodsPerYear: Double
) {
    WEEKLY("Weekly", 52.0),
    BIWEEKLY("Every two weeks", 26.0),
    SEMI_MONTHLY("Twice a month", 24.0),
    MONTHLY("Monthly", 12.0),
    CUSTOM("Custom schedule", 26.0)
}

enum class CanadianProvince(
    val code: String,
    val displayName: String
) {
    AB("AB", "Alberta"),
    BC("BC", "British Columbia"),
    MB("MB", "Manitoba"),
    NB("NB", "New Brunswick"),
    NL("NL", "Newfoundland & Labrador"),
    NS("NS", "Nova Scotia"),
    NT("NT", "Northwest Territories"),
    NU("NU", "Nunavut"),
    ON("ON", "Ontario"),
    PE("PE", "Prince Edward Island"),
    QC("QC", "Québec"),
    SK("SK", "Saskatchewan"),
    YT("YT", "Yukon")
}

enum class DeductionMode {
    ESTIMATED_CRA,
    CUSTOM_BREAKDOWN,
    MANUAL_PERCENTAGE,
    MANUAL_FIXED_PER_PERIOD
}

enum class OvertimeRulePreset(
    val displayName: String,
    val dailyThresholdHours: Double,
    val weeklyThresholdHours: Double
) {
    NONE("No automatic overtime", 0.0, 0.0),
    DAILY_8_WEEKLY_44("8h daily / 44h weekly (AB)", 8.0, 44.0),
    DAILY_8_WEEKLY_40("8h daily / 40h weekly", 8.0, 40.0),
    WEEKLY_40("40h weekly (US / Standard)", 0.0, 40.0),
    CUSTOM("Custom thresholds", 8.0, 40.0)
}

data class TaxBracket(
    val upTo: Double, // Double.POSITIVE_INFINITY for top bracket
    val rate: Double
)

data class TaxYearRules(
    val taxYear: Int,
    val effectiveDate: LocalDate,
    val federalBrackets: List<TaxBracket>,
    val federalBpaMax: Double,
    val federalBpaMin: Double,
    val federalBpaPhaseOutStart: Double,
    val federalBpaPhaseOutEnd: Double,
    val federalCanadaEmploymentMax: Double,
    val federalLowestRate: Double,
    val cppBasicExemptionAnnual: Double,
    val cppYmpe: Double,
    val cppYampe: Double,
    val cppBaseRate: Double,
    val cppFirstEnhancedRate: Double,
    val cpp2Rate: Double,
    val cppMaxAnnualContribution: Double,
    val cpp2MaxAnnualContribution: Double,
    val eiMIE: Double,
    val eiRate: Double,
    val eiRateQuebec: Double,
    val eiMaxAnnualEmployee: Double,
    val eiMaxAnnualQuebec: Double
)

data class ProvincialTaxRules(
    val province: CanadianProvince,
    val taxYear: Int,
    val bpa: Double,
    val lowestRate: Double,
    val brackets: List<TaxBracket>
)

data class PayrollProfile(
    val age: Int = 25,
    val province: CanadianProvince = CanadianProvince.AB,
    val hourlyWage: Double = 17.50,
    val payFrequency: PayFrequency = PayFrequency.BIWEEKLY,
    val customPayPeriodDays: Int = 14,
    val paydayLagDays: Int = 0,
    val includeVacationPay4Pct: Boolean = false,
    val vacationPayPercent: Double = 4.0,
    val extraPeriodDeduction: Double = 0.0,
    val deductionMode: DeductionMode = DeductionMode.ESTIMATED_CRA,
    val manualDeductionPercent: Double = 0.0,
    val manualDeductionFixed: Double = 0.0,
    val customIncomeTaxPercent: Double = 12.0,
    val customPensionPercent: Double = 5.0,
    val customInsurancePercent: Double = 1.5,
    val applyAlbertaOvertime844: Boolean = true,
    val overtimeEnabled: Boolean = true,
    val dailyOvertimeThresholdHours: Double = 8.0,
    val weeklyOvertimeThresholdHours: Double = 44.0,
    val overtimeMultiplier: Double = 1.5,
    val statHolidayMultiplier: Double = 1.5,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.SUNDAY,
    val ytdGrossEarnings: Double = 0.0,
    val ytdCppPaid: Double = 0.0,
    val ytdCpp2Paid: Double = 0.0,
    val ytdEiPaid: Double = 0.0,
    val taxYear: Int = 2026
)

data class ShiftHoursInput(
    val date: LocalDate,
    val totalHours: Double,
    val hourlyWageOverride: Double? = null,
    val isStatHoliday: Boolean = false
)

data class OvertimeBreakdown(
    val regularHours: Double,
    val overtimeHours: Double,
    val regularEarnings: Double,
    val overtimeEarnings: Double,
    val vacationPay: Double,
    val totalGross: Double
)

data class PaychequeCalculation(
    val grossEarnings: Double,
    val vacationPay: Double = 0.0,
    val regularHours: Double,
    val overtimeHours: Double,
    val totalHours: Double,
    val federalTax: Double,
    val provincialTax: Double,
    val cppDeduction: Double,
    val cpp2Deduction: Double,
    val eiDeduction: Double,
    val extraDeduction: Double = 0.0,
    val totalDeductions: Double,
    val netPay: Double,
    val isCppExemptByAge: Boolean,
    val deductionModeUsed: DeductionMode,
    val effectiveTaxYear: Int,
    val annualizedTaxableIncome: Double,
    val notes: String
)

data class PayPeriodWindow(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val payday: LocalDate
)

/**
 * Maintainable Canadian Payroll Deduction Engine aligned with CRA T4127 (2026) and
 * Alberta Employment Standards (8/44 overtime rule).
 */
object CanadianPayrollEngine {

    val rules2026 = TaxYearRules(
        taxYear = 2026,
        effectiveDate = LocalDate.of(2026, 1, 1),
        federalBrackets = listOf(
            TaxBracket(58_523.0, 0.14),
            TaxBracket(117_045.0, 0.205),
            TaxBracket(181_440.0, 0.26),
            TaxBracket(258_482.0, 0.29),
            TaxBracket(Double.POSITIVE_INFINITY, 0.33)
        ),
        federalBpaMax = 16_452.0,
        federalBpaMin = 14_829.0,
        federalBpaPhaseOutStart = 181_440.0,
        federalBpaPhaseOutEnd = 258_482.0,
        federalCanadaEmploymentMax = 1_501.0,
        federalLowestRate = 0.14,
        cppBasicExemptionAnnual = 3_500.0,
        cppYmpe = 74_600.0,
        cppYampe = 85_000.0,
        cppBaseRate = 0.0495,
        cppFirstEnhancedRate = 0.0100, // total first tier = 5.95%
        cpp2Rate = 0.04,
        cppMaxAnnualContribution = 4_230.45,
        cpp2MaxAnnualContribution = 416.00,
        eiMIE = 68_900.0,
        eiRate = 0.0163,
        eiRateQuebec = 0.0130,
        eiMaxAnnualEmployee = 1_123.07,
        eiMaxAnnualQuebec = 895.70
    )

    private val provincialRules2026: Map<CanadianProvince, ProvincialTaxRules> = mapOf(
        CanadianProvince.AB to ProvincialTaxRules(
            province = CanadianProvince.AB,
            taxYear = 2026,
            bpa = 22_769.0,
            lowestRate = 0.08,
            brackets = listOf(
                TaxBracket(61_200.0, 0.08),
                TaxBracket(154_259.0, 0.10),
                TaxBracket(185_111.0, 0.12),
                TaxBracket(246_813.0, 0.13),
                TaxBracket(370_220.0, 0.14),
                TaxBracket(Double.POSITIVE_INFINITY, 0.15)
            )
        ),
        CanadianProvince.ON to ProvincialTaxRules(
            province = CanadianProvince.ON,
            taxYear = 2026,
            bpa = 12_989.0,
            lowestRate = 0.0505,
            brackets = listOf(
                TaxBracket(53_891.0, 0.0505),
                TaxBracket(107_785.0, 0.0915),
                TaxBracket(150_000.0, 0.1116),
                TaxBracket(220_000.0, 0.1216),
                TaxBracket(Double.POSITIVE_INFINITY, 0.1316)
            )
        ),
        CanadianProvince.BC to ProvincialTaxRules(
            province = CanadianProvince.BC,
            taxYear = 2026,
            bpa = 13_216.0,
            lowestRate = 0.056,
            brackets = listOf(
                TaxBracket(50_363.0, 0.056),
                TaxBracket(100_728.0, 0.077),
                TaxBracket(115_648.0, 0.105),
                TaxBracket(140_430.0, 0.1229),
                TaxBracket(190_405.0, 0.147),
                TaxBracket(265_545.0, 0.168),
                TaxBracket(Double.POSITIVE_INFINITY, 0.205)
            )
        ),
        CanadianProvince.SK to ProvincialTaxRules(
            province = CanadianProvince.SK,
            taxYear = 2026,
            bpa = 20_381.0,
            lowestRate = 0.105,
            brackets = listOf(
                TaxBracket(54_532.0, 0.105),
                TaxBracket(155_805.0, 0.125),
                TaxBracket(Double.POSITIVE_INFINITY, 0.145)
            )
        ),
        CanadianProvince.MB to ProvincialTaxRules(
            province = CanadianProvince.MB,
            taxYear = 2026,
            bpa = 16_140.0,
            lowestRate = 0.108,
            brackets = listOf(
                TaxBracket(47_000.0, 0.108),
                TaxBracket(100_000.0, 0.1275),
                TaxBracket(Double.POSITIVE_INFINITY, 0.174)
            )
        ),
        CanadianProvince.QC to ProvincialTaxRules(
            province = CanadianProvince.QC,
            taxYear = 2026,
            bpa = 18_952.0,
            lowestRate = 0.14,
            brackets = listOf(
                TaxBracket(54_345.0, 0.14),
                TaxBracket(108_680.0, 0.19),
                TaxBracket(132_245.0, 0.24),
                TaxBracket(Double.POSITIVE_INFINITY, 0.2575)
            )
        ),
        CanadianProvince.NB to ProvincialTaxRules(
            province = CanadianProvince.NB,
            taxYear = 2026,
            bpa = 13_664.0,
            lowestRate = 0.094,
            brackets = listOf(
                TaxBracket(51_306.0, 0.094),
                TaxBracket(102_614.0, 0.14),
                TaxBracket(190_060.0, 0.16),
                TaxBracket(Double.POSITIVE_INFINITY, 0.195)
            )
        ),
        CanadianProvince.NS to ProvincialTaxRules(
            province = CanadianProvince.NS,
            taxYear = 2026,
            bpa = 11_744.0,
            lowestRate = 0.0879,
            brackets = listOf(
                TaxBracket(30_507.0, 0.0879),
                TaxBracket(61_015.0, 0.1495),
                TaxBracket(95_883.0, 0.1667),
                TaxBracket(154_650.0, 0.175),
                TaxBracket(Double.POSITIVE_INFINITY, 0.21)
            )
        ),
        CanadianProvince.PE to ProvincialTaxRules(
            province = CanadianProvince.PE,
            taxYear = 2026,
            bpa = 14_650.0,
            lowestRate = 0.095,
            brackets = listOf(
                TaxBracket(33_328.0, 0.095),
                TaxBracket(64_656.0, 0.1347),
                TaxBracket(105_000.0, 0.166),
                TaxBracket(140_000.0, 0.1762),
                TaxBracket(Double.POSITIVE_INFINITY, 0.19)
            )
        ),
        CanadianProvince.NL to ProvincialTaxRules(
            province = CanadianProvince.NL,
            taxYear = 2026,
            bpa = 11_067.0,
            lowestRate = 0.087,
            brackets = listOf(
                TaxBracket(44_192.0, 0.087),
                TaxBracket(88_382.0, 0.145),
                TaxBracket(157_792.0, 0.158),
                TaxBracket(220_910.0, 0.178),
                TaxBracket(282_214.0, 0.198),
                TaxBracket(564_429.0, 0.208),
                TaxBracket(1_128_858.0, 0.213),
                TaxBracket(Double.POSITIVE_INFINITY, 0.218)
            )
        ),
        CanadianProvince.YT to ProvincialTaxRules(
            province = CanadianProvince.YT,
            taxYear = 2026,
            bpa = 16_452.0,
            lowestRate = 0.064,
            brackets = listOf(
                TaxBracket(58_523.0, 0.064),
                TaxBracket(117_045.0, 0.09),
                TaxBracket(181_440.0, 0.109),
                TaxBracket(500_000.0, 0.128),
                TaxBracket(Double.POSITIVE_INFINITY, 0.15)
            )
        ),
        CanadianProvince.NT to ProvincialTaxRules(
            province = CanadianProvince.NT,
            taxYear = 2026,
            bpa = 17_842.0,
            lowestRate = 0.059,
            brackets = listOf(
                TaxBracket(51_964.0, 0.059),
                TaxBracket(103_930.0, 0.086),
                TaxBracket(168_967.0, 0.122),
                TaxBracket(Double.POSITIVE_INFINITY, 0.1405)
            )
        ),
        CanadianProvince.NU to ProvincialTaxRules(
            province = CanadianProvince.NU,
            taxYear = 2026,
            bpa = 19_659.0,
            lowestRate = 0.04,
            brackets = listOf(
                TaxBracket(54_707.0, 0.04),
                TaxBracket(109_413.0, 0.07),
                TaxBracket(177_881.0, 0.09),
                TaxBracket(Double.POSITIVE_INFINITY, 0.115)
            )
        )
    )

    fun getRulesForYear(year: Int): TaxYearRules = rules2026 // Structured for future tax-year tables

    fun getProvincialRules(province: CanadianProvince): ProvincialTaxRules =
        provincialRules2026[province] ?: provincialRules2026.getValue(CanadianProvince.AB)

    fun periodsPerYear(profile: PayrollProfile): Double {
        return when (profile.payFrequency) {
            PayFrequency.WEEKLY -> 52.0
            PayFrequency.BIWEEKLY -> 26.0
            PayFrequency.SEMI_MONTHLY -> 24.0
            PayFrequency.MONTHLY -> 12.0
            PayFrequency.CUSTOM -> {
                val days = max(1, profile.customPayPeriodDays)
                365.0 / days.toDouble()
            }
        }
    }

    /**
     * Computes configurable daily/weekly overtime breakdown without double counting.
     * Supports Alberta 8/44 defaults as well as custom thresholds (e.g. 40h/wk US/CA/UK or disabled).
     */
    fun calculateOvertimeBreakdown(
        shifts: List<ShiftHoursInput>,
        defaultHourlyWage: Double,
        applyAlberta844: Boolean,
        includeVacationPay4Pct: Boolean = false,
        dailyThresholdHours: Double = 8.0,
        weeklyThresholdHours: Double = 44.0,
        overtimeMultiplier: Double = 1.5,
        statHolidayMultiplier: Double = 1.5,
        vacationPayPercent: Double = 4.0,
        firstDayOfWeek: DayOfWeek = DayOfWeek.SUNDAY
    ): OvertimeBreakdown {
        if (shifts.isEmpty()) {
            return OvertimeBreakdown(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val otMult = max(1.0, overtimeMultiplier)
        val statMult = max(1.0, statHolidayMultiplier)
        val statShifts = shifts.filter { it.isStatHoliday }
        val nonStatShifts = shifts.filter { !it.isStatHoliday }

        var regularHoursTotal = 0.0
        var overtimeHoursTotal = 0.0
        var regularEarningsTotal = 0.0
        var overtimeEarningsTotal = 0.0

        for (s in statShifts) {
            val h = max(0.0, s.totalHours)
            val w = max(0.0, s.hourlyWageOverride ?: defaultHourlyWage)
            overtimeHoursTotal += h
            overtimeEarningsTotal += h * w * statMult
        }

        val hasAnyThreshold = applyAlberta844 && (dailyThresholdHours > 0.0 || weeklyThresholdHours > 0.0)
        if (!hasAnyThreshold) {
            for (s in nonStatShifts) {
                val h = max(0.0, s.totalHours)
                val w = max(0.0, s.hourlyWageOverride ?: defaultHourlyWage)
                regularHoursTotal += h
                regularEarningsTotal += h * w
            }
        } else {
            val byWeek = nonStatShifts.groupBy { shift ->
                shift.date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
            }

            for ((_, weekShifts) in byWeek) {
                val dailyGrouped = weekShifts.groupBy { it.date }
                var dailyOtHours = 0.0
                var weekTotalHours = 0.0
                var weightedWageSum = 0.0

                for ((_, dayShifts) in dailyGrouped) {
                    val dayHours = dayShifts.sumOf { max(0.0, it.totalHours) }
                    weekTotalHours += dayHours
                    if (dailyThresholdHours > 0.0 && dayHours > dailyThresholdHours) {
                        dailyOtHours += (dayHours - dailyThresholdHours)
                    }
                    for (s in dayShifts) {
                        val h = max(0.0, s.totalHours)
                        val w = max(0.0, s.hourlyWageOverride ?: defaultHourlyWage)
                        weightedWageSum += h * w
                    }
                }
                val avgWage = if (weekTotalHours > 0.0) weightedWageSum / weekTotalHours else defaultHourlyWage
                val weeklyOtHours = if (weeklyThresholdHours > 0.0) max(0.0, weekTotalHours - weeklyThresholdHours) else 0.0
                val otHours = max(dailyOtHours, weeklyOtHours)
                val regHours = max(0.0, weekTotalHours - otHours)

                regularHoursTotal += regHours
                overtimeHoursTotal += otHours
                regularEarningsTotal += regHours * avgWage
                overtimeEarningsTotal += otHours * avgWage * otMult
            }
        }

        val regE = round2(regularEarningsTotal)
        val otE = round2(overtimeEarningsTotal)
        val baseGross = regE + otE
        val vacRate = vacationPayPercent.coerceIn(0.0, 25.0) / 100.0
        val vacPay = if (includeVacationPay4Pct) round2(baseGross * vacRate) else 0.0
        return OvertimeBreakdown(
            regularHours = round2(regularHoursTotal),
            overtimeHours = round2(overtimeHoursTotal),
            regularEarnings = regE,
            overtimeEarnings = otE,
            vacationPay = vacPay,
            totalGross = round2(baseGross + vacPay)
        )
    }

    /**
     * Calculates paycheque deductions for a list of shifts in a pay period.
     */
    fun calculatePaychequeForShifts(
        shifts: List<ShiftHoursInput>,
        profile: PayrollProfile
    ): PaychequeCalculation {
        val useOvertime = profile.overtimeEnabled && profile.applyAlbertaOvertime844
        val ot = calculateOvertimeBreakdown(
            shifts = shifts,
            defaultHourlyWage = profile.hourlyWage,
            applyAlberta844 = useOvertime,
            includeVacationPay4Pct = profile.includeVacationPay4Pct,
            dailyThresholdHours = profile.dailyOvertimeThresholdHours,
            weeklyThresholdHours = profile.weeklyOvertimeThresholdHours,
            overtimeMultiplier = profile.overtimeMultiplier,
            statHolidayMultiplier = profile.statHolidayMultiplier,
            vacationPayPercent = profile.vacationPayPercent,
            firstDayOfWeek = profile.firstDayOfWeek
        )
        return calculatePaychequeFromGross(
            grossEarnings = ot.totalGross,
            regularHours = ot.regularHours,
            overtimeHours = ot.overtimeHours,
            vacationPay = ot.vacationPay,
            profile = profile
        )
    }

    /**
     * Calculates CRA T4127 (2026) Federal tax, Provincial tax, CPP, CPP2, and EI for a given gross pay period amount.
     */
    fun calculatePaychequeFromGross(
        grossEarnings: Double,
        regularHours: Double = 0.0,
        overtimeHours: Double = 0.0,
        vacationPay: Double = 0.0,
        profile: PayrollProfile
    ): PaychequeCalculation {
        val gross = round2(max(0.0, grossEarnings))
        val totalHours = round2(max(0.0, regularHours + overtimeHours))
        val rules = getRulesForYear(profile.taxYear)
        val provRules = getProvincialRules(profile.province)
        val isCppExempt = profile.age < 18 || profile.age >= 70

        if (gross <= 0.0) {
            return PaychequeCalculation(
                grossEarnings = 0.0,
                regularHours = round2(regularHours),
                overtimeHours = round2(overtimeHours),
                totalHours = totalHours,
                federalTax = 0.0,
                provincialTax = 0.0,
                cppDeduction = 0.0,
                cpp2Deduction = 0.0,
                eiDeduction = 0.0,
                totalDeductions = 0.0,
                netPay = 0.0,
                isCppExemptByAge = isCppExempt,
                deductionModeUsed = profile.deductionMode,
                effectiveTaxYear = rules.taxYear,
                annualizedTaxableIncome = 0.0,
                notes = "No earnings in period."
            )
        }

        if (profile.deductionMode == DeductionMode.CUSTOM_BREAKDOWN) {
            val taxPct = profile.customIncomeTaxPercent.coerceIn(0.0, 60.0) / 100.0
            val pensionPct = profile.customPensionPercent.coerceIn(0.0, 30.0) / 100.0
            val insPct = profile.customInsurancePercent.coerceIn(0.0, 30.0) / 100.0
            val taxAmt = round2(gross * taxPct)
            val pensionAmt = round2(gross * pensionPct)
            val insAmt = round2(gross * insPct)
            val extraDed = round2(max(0.0, profile.extraPeriodDeduction))
            val totalDed = round2(min(gross, taxAmt + pensionAmt + insAmt + extraDed))
            val net = round2(max(0.0, gross - totalDed))
            return PaychequeCalculation(
                grossEarnings = gross,
                vacationPay = round2(vacationPay),
                regularHours = round2(regularHours),
                overtimeHours = round2(overtimeHours),
                totalHours = totalHours,
                federalTax = taxAmt,
                provincialTax = 0.0,
                cppDeduction = pensionAmt,
                cpp2Deduction = 0.0,
                eiDeduction = insAmt,
                extraDeduction = extraDed,
                totalDeductions = totalDed,
                netPay = net,
                isCppExemptByAge = false,
                deductionModeUsed = DeductionMode.CUSTOM_BREAKDOWN,
                effectiveTaxYear = rules.taxYear,
                annualizedTaxableIncome = 0.0,
                notes = "Custom tax breakdown (${round2(profile.customIncomeTaxPercent)}% tax, ${round2(profile.customPensionPercent)}% pension, ${round2(profile.customInsurancePercent)}% ins.)"
            )
        }

        if (profile.deductionMode == DeductionMode.MANUAL_PERCENTAGE) {
            val pct = profile.manualDeductionPercent.coerceIn(0.0, 80.0) / 100.0
            val extraDed = round2(max(0.0, profile.extraPeriodDeduction))
            val totalDed = round2(min(gross, gross * pct + extraDed))
            val net = round2(max(0.0, gross - totalDed))
            return PaychequeCalculation(
                grossEarnings = gross,
                vacationPay = round2(vacationPay),
                regularHours = round2(regularHours),
                overtimeHours = round2(overtimeHours),
                totalHours = totalHours,
                federalTax = 0.0,
                provincialTax = 0.0,
                cppDeduction = 0.0,
                cpp2Deduction = 0.0,
                eiDeduction = 0.0,
                extraDeduction = extraDed,
                totalDeductions = totalDed,
                netPay = net,
                isCppExemptByAge = isCppExempt,
                deductionModeUsed = DeductionMode.MANUAL_PERCENTAGE,
                effectiveTaxYear = rules.taxYear,
                annualizedTaxableIncome = 0.0,
                notes = "Manual ${round2(profile.manualDeductionPercent)}% deduction estimate."
            )
        }

        if (profile.deductionMode == DeductionMode.MANUAL_FIXED_PER_PERIOD) {
            val extraDed = round2(max(0.0, profile.extraPeriodDeduction))
            val totalDed = round2(min(gross, max(0.0, profile.manualDeductionFixed) + extraDed))
            val net = round2(max(0.0, gross - totalDed))
            return PaychequeCalculation(
                grossEarnings = gross,
                vacationPay = round2(vacationPay),
                regularHours = round2(regularHours),
                overtimeHours = round2(overtimeHours),
                totalHours = totalHours,
                federalTax = 0.0,
                provincialTax = 0.0,
                cppDeduction = 0.0,
                cpp2Deduction = 0.0,
                eiDeduction = 0.0,
                extraDeduction = extraDed,
                totalDeductions = totalDed,
                netPay = net,
                isCppExemptByAge = isCppExempt,
                deductionModeUsed = DeductionMode.MANUAL_FIXED_PER_PERIOD,
                effectiveTaxYear = rules.taxYear,
                annualizedTaxableIncome = 0.0,
                notes = "Manual fixed per-period deduction."
            )
        }

        val p = periodsPerYear(profile)

        // 1. CPP & CPP2 (Exempt if age < 18 or >= 70)
        var cppBasePeriod = 0.0
        var cppFirstEnhancedPeriod = 0.0
        var cppTotalPeriod = 0.0
        var cpp2Period = 0.0

        if (!isCppExempt) {
            val perPeriodExemption = rules.cppBasicExemptionAnnual / p
            val pensionableOverExemption = max(0.0, gross - perPeriodExemption)
            val totalCppRate = rules.cppBaseRate + rules.cppFirstEnhancedRate // 5.95%
            val rawCpp = pensionableOverExemption * totalCppRate
            val remainingCppMax = max(0.0, rules.cppMaxAnnualContribution - profile.ytdCppPaid)
            cppTotalPeriod = round2(min(rawCpp, remainingCppMax))

            if (cppTotalPeriod > 0.0) {
                cppBasePeriod = cppTotalPeriod * (rules.cppBaseRate / totalCppRate)
                cppFirstEnhancedPeriod = cppTotalPeriod - cppBasePeriod
            }

            // CPP2 applies when cumulative earnings exceed YMPE ($74,600) up to YAMPE ($85,000)
            val ytdBefore = profile.ytdGrossEarnings
            val ytdAfter = ytdBefore + gross
            if (ytdAfter > rules.cppYmpe) {
                val cpp2BaseStart = max(ytdBefore, rules.cppYmpe)
                val cpp2BaseEnd = min(ytdAfter, rules.cppYampe)
                val cpp2Pensionable = max(0.0, cpp2BaseEnd - cpp2BaseStart)
                val remainingCpp2Max = max(0.0, rules.cpp2MaxAnnualContribution - profile.ytdCpp2Paid)
                cpp2Period = round2(min(cpp2Pensionable * rules.cpp2Rate, remainingCpp2Max))
            }
        }

        // 2. EI (Applies regardless of age — including age 15!)
        val eiRate = if (profile.province == CanadianProvince.QC) rules.eiRateQuebec else rules.eiRate
        val eiMaxAnnual = if (profile.province == CanadianProvince.QC) rules.eiMaxAnnualQuebec else rules.eiMaxAnnualEmployee
        val remainingEiRoom = max(0.0, eiMaxAnnual - profile.ytdEiPaid)
        val remainingInsurable = max(0.0, rules.eiMIE - profile.ytdGrossEarnings)
        val insurableInPeriod = min(gross, remainingInsurable)
        val rawEi = insurableInPeriod * eiRate
        val eiPeriod = round2(min(rawEi, min(remainingEiRoom, eiMaxAnnual)))

        // 3. Annualized taxable income (A) per CRA T4127
        // Enhanced CPP (1.00% + CPP2 4.00%) is a deduction from taxable income
        val annualGross = p * gross
        val annualEnhancedCppDeduction = p * (cppFirstEnhancedPeriod + cpp2Period)
        val annualTaxableIncome = max(0.0, annualGross - annualEnhancedCppDeduction)

        // 4. Annual Federal Tax (T3)
        val fedGrossTax = calculateProgressiveTax(annualTaxableIncome, rules.federalBrackets)
        val fedBpa = calculateFederalBpa(annualTaxableIncome, rules)
        val fedEmploymentCreditBase = min(annualGross, rules.federalCanadaEmploymentMax)
        val annualBaseCppCreditBase = min(p * cppBasePeriod, rules.cppMaxAnnualContribution * (rules.cppBaseRate / (rules.cppBaseRate + rules.cppFirstEnhancedRate)))
        val annualEiCreditBase = min(p * eiPeriod, eiMaxAnnual)

        val fedCredits = rules.federalLowestRate * (
            fedBpa + fedEmploymentCreditBase + annualBaseCppCreditBase + annualEiCreditBase
        )
        val annualFedTax = max(0.0, fedGrossTax - fedCredits)
        val periodFedTax = round2(annualFedTax / p)

        // 5. Annual Provincial Tax (T4)
        val provGrossTax = calculateProgressiveTax(annualTaxableIncome, provRules.brackets)
        val provCredits = provRules.lowestRate * (
            provRules.bpa + annualBaseCppCreditBase + annualEiCreditBase
        )
        val annualProvTax = max(0.0, provGrossTax - provCredits)
        val periodProvTax = round2(annualProvTax / p)

        val extraDed = round2(max(0.0, profile.extraPeriodDeduction))
        val totalDeductions = round2(
            min(gross, periodFedTax + periodProvTax + cppTotalPeriod + cpp2Period + eiPeriod + extraDed)
        )
        val netPay = round2(max(0.0, gross - totalDeductions))

        val note = buildString {
            append("Estimate (${rules.taxYear} CRA T4127 · ${provRules.province.code})")
            if (isCppExempt) {
                append(" · CPP exempt under 18")
            }
        }

        return PaychequeCalculation(
            grossEarnings = gross,
            vacationPay = round2(vacationPay),
            regularHours = round2(regularHours),
            overtimeHours = round2(overtimeHours),
            totalHours = totalHours,
            federalTax = periodFedTax,
            provincialTax = periodProvTax,
            cppDeduction = cppTotalPeriod,
            cpp2Deduction = cpp2Period,
            eiDeduction = eiPeriod,
            extraDeduction = extraDed,
            totalDeductions = totalDeductions,
            netPay = netPay,
            isCppExemptByAge = isCppExempt,
            deductionModeUsed = DeductionMode.ESTIMATED_CRA,
            effectiveTaxYear = rules.taxYear,
            annualizedTaxableIncome = round2(annualTaxableIncome),
            notes = note
        )
    }

    private fun calculateFederalBpa(annualIncome: Double, rules: TaxYearRules): Double {
        if (annualIncome <= rules.federalBpaPhaseOutStart) return rules.federalBpaMax
        if (annualIncome >= rules.federalBpaPhaseOutEnd) return rules.federalBpaMin
        val fraction = (annualIncome - rules.federalBpaPhaseOutStart) /
            (rules.federalBpaPhaseOutEnd - rules.federalBpaPhaseOutStart)
        return rules.federalBpaMax - fraction * (rules.federalBpaMax - rules.federalBpaMin)
    }

    private fun calculateProgressiveTax(income: Double, brackets: List<TaxBracket>): Double {
        if (income <= 0.0) return 0.0
        var tax = 0.0
        var lowerBound = 0.0
        for (bracket in brackets) {
            if (income <= lowerBound) break
            val taxableInBracket = min(income, bracket.upTo) - lowerBound
            if (taxableInBracket > 0.0) {
                tax += taxableInBracket * bracket.rate
            }
            lowerBound = bracket.upTo
        }
        return tax
    }

    /**
     * Generates the pay period window containing [targetDate] anchored to [anchorPayday].
     * Assumes payday falls on the end-date (or consistent cycle offset) of the pay period,
     * with shifts grouped cleanly into non-overlapping startDate..endDate windows.
     */
    fun payPeriodContaining(
        targetDate: LocalDate,
        anchorPayday: LocalDate,
        frequency: PayFrequency,
        customDays: Int = 14,
        paydayLagDays: Int = 0
    ): PayPeriodWindow {
        val lag = paydayLagDays.coerceIn(0, 14).toLong()
        return when (frequency) {
            PayFrequency.WEEKLY -> fixedCycleWindow(targetDate, anchorPayday, 7L, lag)
            PayFrequency.BIWEEKLY -> fixedCycleWindow(targetDate, anchorPayday, 14L, lag)
            PayFrequency.CUSTOM -> fixedCycleWindow(targetDate, anchorPayday, max(1, customDays).toLong(), lag)
            PayFrequency.MONTHLY -> {
                val paydayDay = anchorPayday.dayOfMonth
                var candidatePayday = targetDate.withDayOfMonth(min(paydayDay, targetDate.lengthOfMonth()))
                if (targetDate.isAfter(candidatePayday.minusDays(lag))) {
                    val nextMonth = targetDate.plusMonths(1)
                    candidatePayday = nextMonth.withDayOfMonth(min(paydayDay, nextMonth.lengthOfMonth()))
                }
                val endDate = candidatePayday.minusDays(lag)
                val prevMonth = candidatePayday.minusMonths(1)
                val prevPayday = prevMonth.withDayOfMonth(min(paydayDay, prevMonth.lengthOfMonth()))
                val startDate = prevPayday.minusDays(lag).plusDays(1)
                PayPeriodWindow(
                    startDate = startDate,
                    endDate = endDate,
                    payday = candidatePayday
                )
            }
            PayFrequency.SEMI_MONTHLY -> {
                // Standard 1st–15th and 16th–end-of-month windows with optional payday lag
                val d = targetDate.dayOfMonth
                if (d <= 15) {
                    val start = targetDate.withDayOfMonth(1)
                    val end = targetDate.withDayOfMonth(15)
                    PayPeriodWindow(startDate = start, endDate = end, payday = end.plusDays(lag))
                } else {
                    val start = targetDate.withDayOfMonth(16)
                    val end = targetDate.withDayOfMonth(targetDate.lengthOfMonth())
                    PayPeriodWindow(startDate = start, endDate = end, payday = end.plusDays(lag))
                }
            }
        }
    }

    fun nextPayPeriodAfter(
        current: PayPeriodWindow,
        anchorPayday: LocalDate,
        frequency: PayFrequency,
        customDays: Int = 14,
        paydayLagDays: Int = 0
    ): PayPeriodWindow {
        return payPeriodContaining(current.endDate.plusDays(1), anchorPayday, frequency, customDays, paydayLagDays)
    }

    private fun fixedCycleWindow(
        targetDate: LocalDate,
        anchorPayday: LocalDate,
        cycleDays: Long,
        lagDays: Long
    ): PayPeriodWindow {
        val anchorEnd = anchorPayday.minusDays(lagDays)
        val diff = ChronoUnit.DAYS.between(anchorEnd, targetDate)
        val cycleIndex = if (diff <= 0) {
            -(((-diff) / cycleDays))
        } else {
            ((diff - 1) / cycleDays) + 1
        }
        val endDate = anchorEnd.plusDays(cycleIndex * cycleDays)
        val startDate = endDate.minusDays(cycleDays - 1)
        val payday = endDate.plusDays(lagDays)
        return PayPeriodWindow(
            startDate = startDate,
            endDate = endDate,
            payday = payday
        )
    }

    /**
     * Estimates actual annual Federal + Provincial income tax owed on [ytdGross] for YTD T4
     * refund estimation (accounting for Federal & Provincial Basic Personal Amounts and CEA).
     */
    fun estimateAnnualIncomeTaxOwed(
        ytdGross: Double,
        province: CanadianProvince,
        ytdCppPaid: Double = 0.0,
        ytdEiPaid: Double = 0.0
    ): Pair<Double, Double> {
        if (ytdGross <= 0.0) return 0.0 to 0.0
        val rules = rules2026
        val provRules = provincialRules2026[province] ?: provincialRules2026.getValue(CanadianProvince.AB)
        val rawFedTax = calculateProgressiveTax(ytdGross, rules.federalBrackets)
        val fedCredits = (rules.federalBpaMax + min(ytdGross, rules.federalCanadaEmploymentMax) + ytdCppPaid + ytdEiPaid) *
            rules.federalLowestRate
        val fedOwed = round2(max(0.0, rawFedTax - fedCredits))

        val rawProvTax = calculateProgressiveTax(ytdGross, provRules.brackets)
        val provCredits = (provRules.bpa + ytdCppPaid + ytdEiPaid) * provRules.lowestRate
        val provOwed = round2(max(0.0, rawProvTax - provCredits))
        return fedOwed to provOwed
    }

    fun provincialBpa(province: CanadianProvince): Double =
        (provincialRules2026[province] ?: provincialRules2026.getValue(CanadianProvince.AB)).bpa

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
