package com.clearpay.app.domain.payroll

import com.clearpay.app.domain.statement.BankStatementParser
import com.clearpay.app.domain.statement.OcrFragment
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class PaystubCalibrationResult(
    val fileName: String,
    val grossPay: Double?,
    val netPay: Double?,
    val federalTax: Double?,
    val provincialTax: Double?,
    val eiDeduction: Double?,
    val cppDeduction: Double?,
    val vacationPay: Double?,
    val hoursWorked: Double?,
    val hourlyRate: Double?,
    val periodEndDate: LocalDate?,
    val paydayDate: LocalDate?,
    val suggestedLagDays: Int?,
    val suggestedExtraDeduction: Double,
    val detectedVacationPay4Pct: Boolean,
    val warningMessage: String? = null
)

/**
 * On-device paystub OCR parser for Canadian paystubs (ADP, Dayforce/Ceridian, McDonald's,
 * Workday, QuickBooks, Wave) to auto-calibrate lag days, 4% vacation pay, and fixed deductions.
 */
object PaystubOcrParser {

    private val moneyRegex = Regex("""\$?\s*([\d,]+\.\d{2})""")

    fun parseOcrFragments(
        fileName: String,
        fragments: List<OcrFragment>,
        currentProfile: PayrollProfile
    ): PaystubCalibrationResult {
        val rows = BankStatementParser.reconstructOcrRows(fragments)
        val lines = rows.map { row -> row.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }

        var grossPay: Double? = null
        var netPay: Double? = null
        var federalTax: Double? = null
        var provincialTax: Double? = null
        var eiDeduction: Double? = null
        var cppDeduction: Double? = null
        var vacationPay: Double? = null
        var hoursWorked: Double? = null
        var hourlyRate: Double? = null
        var periodEnd: LocalDate? = null
        var payday: LocalDate? = null

        for (line in lines) {
            val lower = line.lowercase(Locale.ROOT)
            val amounts = extractPositiveAmounts(line)

            when {
                lower.contains("net pay") || lower.contains("take home") || lower.contains("net amount") || lower.contains("total net") -> {
                    if (netPay == null) netPay = amounts.firstOrNull()
                }
                lower.contains("gross pay") || lower.contains("gross earnings") || lower.contains("total gross") || lower.contains("current gross") -> {
                    if (grossPay == null) grossPay = amounts.firstOrNull()
                }
                lower.contains("federal tax") || lower.contains("fed tax") || Regex("""\bfit\b""").containsMatchIn(lower) -> {
                    if (federalTax == null) federalTax = amounts.firstOrNull()
                }
                lower.contains("provincial tax") || lower.contains("prov tax") || lower.contains("ab tax") || lower.contains("alberta tax") -> {
                    if (provincialTax == null) provincialTax = amounts.firstOrNull()
                }
                Regex("""\bei\b""").containsMatchIn(lower) || lower.contains("employment ins") -> {
                    if (eiDeduction == null) eiDeduction = amounts.firstOrNull()
                }
                Regex("""\bcpp\b""").containsMatchIn(lower) || lower.contains("canada pension") -> {
                    if (cppDeduction == null) cppDeduction = amounts.firstOrNull()
                }
                lower.contains("vacation") || lower.contains("vac pay") -> {
                    if (vacationPay == null) vacationPay = amounts.firstOrNull()
                }
                lower.contains("regular") && amounts.isNotEmpty() -> {
                    val nums = Regex("""\b(\d{1,3}\.\d{1,2})\b""").findAll(line)
                        .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                        .toList()
                    if (hoursWorked == null && nums.size >= 2) {
                        // Typically: Hours, Rate, Current Earnings
                        hoursWorked = nums[0]
                        if (nums[1] in 10.0..100.0) hourlyRate = nums[1]
                    }
                }
            }

            if (lower.contains("pay date") || lower.contains("payday") || lower.contains("cheque date")) {
                payday = BankStatementParser.findLeadingOrEmbeddedDate(line)?.first ?: payday
            } else if (lower.contains("period end") || lower.contains("end date")) {
                periodEnd = BankStatementParser.findLeadingOrEmbeddedDate(line)?.first ?: periodEnd
            } else if (lower.contains("pay period") || lower.contains("period:")) {
                val allDates = extractAllDates(line)
                if (allDates.size >= 2) {
                    periodEnd = allDates[1]
                }
            }
        }

        val suggestedLag = if (periodEnd != null && payday != null && !payday.isBefore(periodEnd)) {
            ChronoUnit.DAYS.between(periodEnd, payday).toInt().coerceIn(0, 14)
        } else null

        val vacDetected = (vacationPay ?: 0.0) > 0.0

        // Compute residual extra per-period deduction between paystub actual net and CRA engine estimate
        var extraDed = 0.0
        if (grossPay != null && netPay != null && grossPay >= netPay) {
            val profileCheck = currentProfile.copy(
                hourlyWage = hourlyRate ?: currentProfile.hourlyWage,
                includeVacationPay4Pct = vacDetected || currentProfile.includeVacationPay4Pct,
                extraPeriodDeduction = 0.0
            )
            val engineEst = CanadianPayrollEngine.calculatePaychequeFromGross(
                grossEarnings = grossPay,
                regularHours = hoursWorked ?: (grossPay / max(1.0, profileCheck.hourlyWage)),
                vacationPay = vacationPay ?: 0.0,
                profile = profileCheck
            )
            val stubTaxPlusEi = (federalTax ?: engineEst.federalTax) +
                (provincialTax ?: engineEst.provincialTax) +
                (eiDeduction ?: engineEst.eiDeduction) +
                (cppDeduction ?: engineEst.cppDeduction)
            val actualTotalDed = CanadianPayrollEngine.round2(grossPay - netPay)
            val delta = CanadianPayrollEngine.round2(actualTotalDed - stubTaxPlusEi)
            if (abs(delta) in 0.25..75.0 && delta > 0.0) {
                extraDed = delta
            }
        }

        val warning = if (grossPay == null && netPay == null && hoursWorked == null && hourlyRate == null) {
            "Could not detect Gross/Net pay figures in $fileName. Ensure labels like 'Gross Pay' and 'Net Pay' are visible."
        } else null

        return PaystubCalibrationResult(
            fileName = fileName,
            grossPay = grossPay,
            netPay = netPay,
            federalTax = federalTax,
            provincialTax = provincialTax,
            eiDeduction = eiDeduction,
            cppDeduction = cppDeduction,
            vacationPay = vacationPay,
            hoursWorked = hoursWorked,
            hourlyRate = hourlyRate,
            periodEndDate = periodEnd,
            paydayDate = payday,
            suggestedLagDays = suggestedLag,
            suggestedExtraDeduction = extraDed,
            detectedVacationPay4Pct = vacDetected,
            warningMessage = warning
        )
    }

    private fun extractPositiveAmounts(line: String): List<Double> {
        return moneyRegex.findAll(line).mapNotNull { m ->
            BankStatementParser.parseMoney(m.groupValues[1])?.takeIf { it >= 0.0 }
        }.toList()
    }

    private fun extractAllDates(line: String): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var remaining = line
        while (remaining.isNotBlank()) {
            val found = BankStatementParser.findLeadingOrEmbeddedDate(remaining) ?: break
            out.add(found.first)
            val nextIdx = found.second.last + 1
            remaining = if (nextIdx < remaining.length) remaining.substring(nextIdx) else ""
        }
        return out
    }
}
