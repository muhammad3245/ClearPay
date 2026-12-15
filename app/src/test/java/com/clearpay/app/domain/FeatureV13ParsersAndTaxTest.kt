package com.clearpay.app.domain

import com.clearpay.app.domain.payroll.AlbertaHolidayRules
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import com.clearpay.app.domain.payroll.CanadianProvince
import com.clearpay.app.domain.payroll.PayrollProfile
import com.clearpay.app.domain.payroll.PaystubOcrParser
import com.clearpay.app.domain.schedule.BreakDetectionSource
import com.clearpay.app.domain.schedule.ScheduleOcrParser
import com.clearpay.app.domain.statement.OcrFragment
import com.clearpay.app.domain.statement.ReceiptOcrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FeatureV13ParsersAndTaxTest {

    private fun frag(text: String, x: Float, y: Float, w: Float = 180f) = OcrFragment(
        text = text,
        left = x,
        top = y,
        right = x + w,
        bottom = y + 18f
    )

    @Test
    fun `alberta statutory holidays and break rule work for 2026`() {
        assertEquals("New Year's Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 1, 1)))
        assertEquals("Alberta Family Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 2, 16)))
        assertEquals("Good Friday", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 4, 3)))
        assertEquals("Victoria Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 5, 18)))
        assertEquals("Canada Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 7, 1)))
        assertEquals("Labour Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 9, 7)))
        assertEquals("Thanksgiving Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 10, 12)))
        assertEquals("Remembrance Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 11, 11)))
        assertEquals("Christmas Day", AlbertaHolidayRules.holidayNameOn(LocalDate.of(2026, 12, 25)))
        assertEquals(30, AlbertaHolidayRules.recommendedBreakMinutes(360))
        assertEquals(0, AlbertaHolidayRules.recommendedBreakMinutes(270))
    }

    @Test
    fun `schedule OCR detects explicit breaks, meal windows, split shifts, and stat holidays`() {
        val frags = listOf(
            frag("2026-12-14", 10f, 10f),
            frag("12:00 PM - 5:30 PM", 150f, 10f),
            frag("30m break", 380f, 10f),

            frag("2026-12-15", 10f, 50f),
            frag("11:00 AM - 7:00 PM", 150f, 50f),
            frag("Meal 2:30 PM - 3:00 PM", 150f, 74f),

            frag("2026-12-16", 10f, 110f),
            frag("12:00 PM - 3:00 PM", 150f, 110f),
            frag("2026-12-16", 10f, 140f),
            frag("3:30 PM - 7:00 PM", 150f, 140f),

            frag("2026-12-25", 10f, 180f),
            frag("4:00 PM - 8:00 PM", 150f, 180f)
        )

        val res = ScheduleOcrParser.parseOcrFragments("schedule.png", frags, LocalDate.of(2026, 12, 13))
        assertEquals(4, res.shifts.size)

        val s1 = res.shifts[0]
        assertEquals(30, s1.breakMinutes)
        assertEquals(BreakDetectionSource.EXPLICIT_TEXT, s1.breakSource)
        assertEquals(5.0, s1.totalHours, 0.01)

        val s2 = res.shifts[1]
        assertEquals(30, s2.breakMinutes)
        assertEquals(BreakDetectionSource.MEAL_WINDOW, s2.breakSource)
        assertEquals(7.5, s2.totalHours, 0.01)

        val s3 = res.shifts[2]
        assertEquals(30, s3.breakMinutes)
        assertEquals(BreakDetectionSource.SPLIT_SEGMENTS, s3.breakSource)
        assertEquals(6.5, s3.totalHours, 0.01)

        val s4 = res.shifts[3]
        assertTrue(s4.isStatHoliday)
        assertEquals("Christmas Day", s4.holidayName)
    }

    @Test
    fun `paystub OCR calibrator extracts rate, lag days, vacation pay, and extra deduction`() {
        val frags = listOf(
            frag("Period End Date: 2026-12-13", 10f, 10f, 300f),
            frag("Pay Date: 2026-12-18", 10f, 40f, 300f),
            frag("Regular 20.00 13.00 260.00", 10f, 70f, 340f),
            frag("Vacation Pay 10.40", 10f, 100f, 260f),
            frag("Gross Pay 270.40", 10f, 130f, 260f),
            frag("Federal Tax 0.00", 10f, 160f, 240f),
            frag("AB Tax 0.00", 10f, 190f, 240f),
            frag("EI 4.41", 10f, 220f, 220f),
            frag("Net Pay 261.99", 10f, 250f, 260f) // Includes $4.00 extra uniform deduction
        )
        val profile = PayrollProfile(age = 15, province = CanadianProvince.AB, hourlyWage = 13.0)
        val res = PaystubOcrParser.parseOcrFragments("paystub.pdf", frags, profile)

        assertEquals(5, res.suggestedLagDays)
        assertTrue(res.detectedVacationPay4Pct)
        assertEquals(13.0, res.hourlyRate ?: 0.0, 0.01)
        assertEquals(270.40, res.grossPay ?: 0.0, 0.01)
        assertEquals(261.99, res.netPay ?: 0.0, 0.01)
        assertEquals(4.0, res.suggestedExtraDeduction, 0.05)
    }

    @Test
    fun `receipt OCR extracts merchant, date, total amount, and category`() {
        val frags = listOf(
            frag("TIM HORTONS #4021", 20f, 10f, 240f),
            frag("2026-12-12", 20f, 40f, 140f),
            frag("SUBTOTAL", 20f, 70f),
            frag("$8.00", 240f, 70f),
            frag("GST", 20f, 95f),
            frag("$0.40", 240f, 95f),
            frag("TOTAL", 20f, 120f),
            frag("$8.40", 240f, 120f),
            frag("INTERAC DEBIT APPROVED", 20f, 150f, 260f)
        )
        val res = ReceiptOcrParser.parseOcrFragments(frags)
        assertEquals("TIM HORTONS #4021", res.merchant)
        assertEquals("2026-12-12", res.dateIso)
        assertNotNull(res.totalAmount)
        assertEquals(8.40, res.totalAmount!!, 0.01)
        assertEquals("Food", res.category)
        assertEquals("Debit card", res.paymentMethod)
    }

    @Test
    fun `annual income tax owed is zero under BPA for part-time minor worker`() {
        val (fed, prov) = CanadianPayrollEngine.estimateAnnualIncomeTaxOwed(
            ytdGross = 6_500.0,
            province = CanadianProvince.AB,
            ytdCppPaid = 0.0,
            ytdEiPaid = 105.95
        )
        assertEquals(0.0, fed, 0.01)
        assertEquals(0.0, prov, 0.01)
    }

    @Test
    fun `custom breakdown mode and customizable weekly 40h overtime calculate accurately`() {
        val monday = LocalDate.of(2026, 12, 7)
        val shifts = (0..4).map { idx ->
            com.clearpay.app.domain.payroll.ShiftHoursInput(
                date = monday.plusDays(idx.toLong()),
                totalHours = 9.0 // 45h/wk -> 5h weekly OT with 0 daily OT threshold
            )
        }
        val profile = PayrollProfile(
            hourlyWage = 20.0,
            deductionMode = com.clearpay.app.domain.payroll.DeductionMode.CUSTOM_BREAKDOWN,
            customIncomeTaxPercent = 10.0,
            customPensionPercent = 5.0,
            customInsurancePercent = 2.0,
            dailyOvertimeThresholdHours = 0.0,
            weeklyOvertimeThresholdHours = 40.0,
            overtimeMultiplier = 1.5,
            firstDayOfWeek = java.time.DayOfWeek.MONDAY
        )
        val calc = CanadianPayrollEngine.calculatePaychequeForShifts(shifts, profile)
        // 40 * $20 + 5 * $30 = $950.00 gross
        assertEquals(950.0, calc.grossEarnings, 0.01)
        assertEquals(5.0, calc.overtimeHours, 0.01)
        // 10% tax = $95, 5% pension = $47.50, 2% ins = $19 -> total $161.50, net $788.50
        assertEquals(95.0, calc.federalTax, 0.01)
        assertEquals(47.50, calc.cppDeduction, 0.01)
        assertEquals(19.0, calc.eiDeduction, 0.01)
        assertEquals(788.50, calc.netPay, 0.01)
    }

    @Test
    fun `schedule OCR handles stacked date tiles, 2-line times, 24h military, duration, and ICS`() {
        val frags = listOf(
            // Stacked month/day tile + 2-line clock times
            frag("DEC", 10f, 10f),
            frag("14", 10f, 34f),
            frag("4:00 P.M.", 140f, 34f),
            frag("8:30 PM", 140f, 60f),

            // 24h military range with break
            frag("2026-12-15", 10f, 100f),
            frag("1600 - 2100", 140f, 100f),
            frag("30m break", 320f, 100f),

            // Duration-only line
            frag("Dec 16, 2026", 10f, 140f),
            frag("5.5 hrs", 140f, 140f)
        )
        val res = ScheduleOcrParser.parseOcrFragments("workforce.png", frags, LocalDate.of(2026, 12, 13))
        assertEquals(3, res.shifts.size)
        assertEquals(4.5, res.shifts[0].totalHours, 0.01)
        assertEquals(4.5, res.shifts[1].totalHours, 0.01)
        assertEquals(30, res.shifts[1].breakMinutes)
        assertEquals(5.5, res.shifts[2].totalHours, 0.01)

        val ics = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            SUMMARY:Work Shift
            DTSTART:20261218T160000
            DTEND:20261218T210000
            END:VEVENT
            END:VCALENDAR
        """.trimIndent().split("\n").mapIndexed { idx, line -> frag(line.trim(), 0f, idx * 22f) }
        val icsRes = ScheduleOcrParser.parseOcrFragments("shifts.ics", ics)
        assertEquals(1, icsRes.shifts.size)
        assertEquals(LocalDate.of(2026, 12, 18), icsRes.shifts[0].date)
        assertEquals(5.0, icsRes.shifts[0].totalHours, 0.01)
    }
}
