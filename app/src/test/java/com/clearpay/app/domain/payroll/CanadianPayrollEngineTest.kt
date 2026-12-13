package com.clearpay.app.domain.payroll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CanadianPayrollEngineTest {

    private val defaultAge15Profile = PayrollProfile(
        age = 15,
        province = CanadianProvince.AB,
        hourlyWage = 13.00,
        payFrequency = PayFrequency.BIWEEKLY,
        deductionMode = DeductionMode.ESTIMATED_CRA
    )

    @Test
    fun `age 15 employee is exempt from CPP but still pays EI`() {
        val calc = CanadianPayrollEngine.calculatePaychequeFromGross(
            grossEarnings = 264.94, // 20.38h * $13
            regularHours = 20.38,
            profile = defaultAge15Profile
        )
        assertTrue(calc.isCppExemptByAge)
        assertEquals(0.0, calc.cppDeduction, 0.001)
        assertEquals(0.0, calc.cpp2Deduction, 0.001)
        // EI applies at 1.63% even at age 15: 264.94 * 0.0163 = 4.32
        assertEquals(4.32, calc.eiDeduction, 0.01)
        // Low annualized income ($6,888.44) < Federal & Alberta BPA => $0 income tax
        assertEquals(0.0, calc.federalTax, 0.01)
        assertEquals(0.0, calc.provincialTax, 0.01)
        assertEquals(260.62, calc.netPay, 0.01)
    }

    @Test
    fun `high earnings for age 15 triggers federal and Alberta income tax while remaining CPP exempt`() {
        // Suppose a 15-year-old works a massive summer paycheque: $2,500 biweekly -> $65,000 annualized
        val calc = CanadianPayrollEngine.calculatePaychequeFromGross(
            grossEarnings = 2500.0,
            regularHours = 80.0,
            profile = defaultAge15Profile
        )
        assertTrue(calc.isCppExemptByAge)
        assertEquals(0.0, calc.cppDeduction, 0.001)
        assertTrue(calc.eiDeduction > 0.0)
        // Must NOT assume under-18 means exempt from income tax!
        assertTrue("Expected federal tax > 0 at $65k annualized", calc.federalTax > 0.0)
        assertTrue("Expected Alberta tax > 0 at $65k annualized", calc.provincialTax > 0.0)
        assertTrue(calc.netPay < calc.grossEarnings)
    }

    @Test
    fun `crossing age 18 threshold enables CPP deductions`() {
        val under18 = defaultAge15Profile.copy(age = 17, hourlyWage = 18.0)
        val turns18 = defaultAge15Profile.copy(age = 18, hourlyWage = 18.0)

        val gross = 720.0 // 40h biweekly
        val calc17 = CanadianPayrollEngine.calculatePaychequeFromGross(gross, 40.0, profile = under18)
        val calc18 = CanadianPayrollEngine.calculatePaychequeFromGross(gross, 40.0, profile = turns18)

        assertTrue(calc17.isCppExemptByAge)
        assertEquals(0.0, calc17.cppDeduction, 0.001)

        assertFalse(calc18.isCppExemptByAge)
        // Per-period CPP exemption biweekly = 3500 / 26 = 134.615...
        // (720 - 134.615...) * 0.0595 = 34.83
        assertEquals(34.83, calc18.cppDeduction, 0.05)
        assertEquals(calc17.eiDeduction, calc18.eiDeduction, 0.01)
        assertTrue(calc18.netPay < calc17.netPay)
    }

    @Test
    fun `McDonald's example shift 4_5 hours at 13 dollars`() {
        val shifts = listOf(
            ShiftHoursInput(LocalDate.of(2026, 12, 12), totalHours = 4.5)
        )
        val calc = CanadianPayrollEngine.calculatePaychequeForShifts(shifts, defaultAge15Profile)
        assertEquals(4.5, calc.totalHours, 0.001)
        assertEquals(58.50, calc.grossEarnings, 0.001)
        assertEquals(0.0, calc.cppDeduction, 0.001)
        assertEquals(0.95, calc.eiDeduction, 0.01) // 58.50 * 0.0163 = 0.95355 -> 0.95
        assertEquals(57.55, calc.netPay, 0.01)
    }

    @Test
    fun `Alberta 8-44 overtime rule calculates greater of daily or weekly overtime without double counting`() {
        // Mon 10h (2h OT), Tue 10h (2h OT), Wed/Thu/Fri 8h each = 44h total (0h weekly OT) => 4h OT total
        val monday = LocalDate.of(2026, 12, 7)
        val shifts = listOf(
            ShiftHoursInput(monday, 10.0),
            ShiftHoursInput(monday.plusDays(1), 10.0),
            ShiftHoursInput(monday.plusDays(2), 8.0),
            ShiftHoursInput(monday.plusDays(3), 8.0),
            ShiftHoursInput(monday.plusDays(4), 8.0)
        )
        val ot = CanadianPayrollEngine.calculateOvertimeBreakdown(shifts, 15.0, applyAlberta844 = true)
        assertEquals(40.0, ot.regularHours, 0.01)
        assertEquals(4.0, ot.overtimeHours, 0.01)
        assertEquals(600.0, ot.regularEarnings, 0.01)
        assertEquals(90.0, ot.overtimeEarnings, 0.01)
        assertEquals(690.0, ot.totalGross, 0.01)
    }

    @Test
    fun `weekly overtime above 44 hours applies when daily shifts are 8h or less`() {
        val monday = LocalDate.of(2026, 12, 7)
        // 6 days x 8h = 48h total => 0 daily OT, 4h weekly OT => 4h OT
        val shifts = (0..5).map { ShiftHoursInput(monday.plusDays(it.toLong()), 8.0) }
        val ot = CanadianPayrollEngine.calculateOvertimeBreakdown(shifts, 15.0, applyAlberta844 = true)
        assertEquals(44.0, ot.regularHours, 0.01)
        assertEquals(4.0, ot.overtimeHours, 0.01)
        assertEquals(660.0 + 90.0, ot.totalGross, 0.01)
    }

    @Test
    fun `pay frequencies annualize consistently and produce valid pay period windows`() {
        val anchor = LocalDate.of(2026, 12, 17)
        val weekly = defaultAge15Profile.copy(payFrequency = PayFrequency.WEEKLY)
        val monthly = defaultAge15Profile.copy(payFrequency = PayFrequency.MONTHLY)

        val weeklyCalc = CanadianPayrollEngine.calculatePaychequeFromGross(900.0, 40.0, profile = weekly)
        val monthlyCalc = CanadianPayrollEngine.calculatePaychequeFromGross(900.0, 40.0, profile = monthly)

        // $900 weekly ($46,800/yr) has income tax; $900 monthly ($10,800/yr) has $0 income tax
        assertTrue(weeklyCalc.federalTax > 0.0)
        assertEquals(0.0, monthlyCalc.federalTax, 0.01)

        val window = CanadianPayrollEngine.payPeriodContaining(
            targetDate = LocalDate.of(2026, 12, 12),
            anchorPayday = anchor,
            frequency = PayFrequency.BIWEEKLY
        )
        assertEquals(LocalDate.of(2026, 12, 4), window.startDate)
        assertEquals(LocalDate.of(2026, 12, 17), window.endDate)
        assertEquals(anchor, window.payday)

        val next = CanadianPayrollEngine.nextPayPeriodAfter(window, anchor, PayFrequency.BIWEEKLY)
        assertEquals(LocalDate.of(2026, 12, 18), next.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), next.endDate)
    }

    @Test
    fun `changing hourly wage updates shift gross and net pay`() {
        val shifts = listOf(ShiftHoursInput(LocalDate.of(2026, 12, 10), 8.0))
        val calc13 = CanadianPayrollEngine.calculatePaychequeForShifts(shifts, defaultAge15Profile.copy(hourlyWage = 13.0))
        val calc15 = CanadianPayrollEngine.calculatePaychequeForShifts(shifts, defaultAge15Profile.copy(hourlyWage = 15.0))
        assertEquals(104.0, calc13.grossEarnings, 0.01)
        assertEquals(120.0, calc15.grossEarnings, 0.01)
        assertTrue(calc15.netPay > calc13.netPay)
    }

    @Test
    fun `manual deduction modes respect percentage and fixed amounts`() {
        val pctProfile = defaultAge15Profile.copy(
            deductionMode = DeductionMode.MANUAL_PERCENTAGE,
            manualDeductionPercent = 10.0
        )
        val pctCalc = CanadianPayrollEngine.calculatePaychequeFromGross(500.0, 30.0, profile = pctProfile)
        assertEquals(50.0, pctCalc.totalDeductions, 0.01)
        assertEquals(450.0, pctCalc.netPay, 0.01)

        val fixedProfile = defaultAge15Profile.copy(
            deductionMode = DeductionMode.MANUAL_FIXED_PER_PERIOD,
            manualDeductionFixed = 25.0
        )
        val fixedCalc = CanadianPayrollEngine.calculatePaychequeFromGross(500.0, 30.0, profile = fixedProfile)
        assertEquals(25.0, fixedCalc.totalDeductions, 0.01)
        assertEquals(475.0, fixedCalc.netPay, 0.01)
    }

    @Test
    fun paydayLagDaysAndStatHolidayAndVacationPayCalculateCorrectly() {
        val lastPayday = LocalDate.of(2026, 12, 4)
        val lagWindow = CanadianPayrollEngine.payPeriodContaining(
            targetDate = LocalDate.of(2026, 12, 10),
            anchorPayday = lastPayday,
            frequency = PayFrequency.BIWEEKLY,
            paydayLagDays = 5
        )
        assertEquals(LocalDate.of(2026, 12, 18), lagWindow.payday)
        assertEquals(LocalDate.of(2026, 11, 30), lagWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 13), lagWindow.endDate)

        val statAndVacProfile = defaultAge15Profile.copy(includeVacationPay4Pct = true)
        val calc = CanadianPayrollEngine.calculatePaychequeForShifts(
            shifts = listOf(
                ShiftHoursInput(
                    date = LocalDate.of(2026, 12, 12),
                    totalHours = 4.5,
                    hourlyWageOverride = 13.0,
                    isStatHoliday = true
                )
            ),
            profile = statAndVacProfile
        )
        // 4.5 * 13.0 * 1.5 = 87.75 base + 4% vacation pay (3.51) = 91.26
        assertEquals(3.51, calc.vacationPay, 0.02)
        assertEquals(91.26, calc.grossEarnings, 0.02)
        assertEquals(0.0, calc.cppDeduction, 0.001)

        // Nov 26 / Dec 10 biweekly paydays with 5d lag -> Dec 13 belongs to Dec 6..Dec 19 -> Payday Dec 24
        val decWindow = CanadianPayrollEngine.payPeriodContaining(
            targetDate = LocalDate.of(2026, 12, 13),
            anchorPayday = LocalDate.of(2026, 12, 10),
            frequency = PayFrequency.BIWEEKLY,
            paydayLagDays = 5
        )
        assertEquals(LocalDate.of(2026, 12, 6), decWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 19), decWindow.endDate)
        assertEquals(LocalDate.of(2026, 12, 24), decWindow.payday)

        // Mon-Sun 2-week payroll (4d Sun->Thu lag) includes final Sunday Dec 20 shift for Dec 24 payday
        val monSunWindow = CanadianPayrollEngine.payPeriodContaining(
            targetDate = LocalDate.of(2026, 12, 20),
            anchorPayday = LocalDate.of(2026, 12, 10),
            frequency = PayFrequency.BIWEEKLY,
            paydayLagDays = 4
        )
        assertEquals(LocalDate.of(2026, 12, 7), monSunWindow.startDate)
        assertEquals(LocalDate.of(2026, 12, 20), monSunWindow.endDate)
        assertEquals(LocalDate.of(2026, 12, 24), monSunWindow.payday)
    }
}
