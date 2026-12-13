package com.clearpay.app.domain.payroll

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.TemporalAdjusters

/**
 * Alberta Employment Standards statutory (general) holiday calculator and rest-break helper.
 */
object AlbertaHolidayRules {

    /**
     * Returns the official Alberta statutory holiday name on [date], or null if none.
     * Covers the 9 Alberta general holidays: New Year's Day, Family Day, Good Friday,
     * Victoria Day, Canada Day, Labour Day, Thanksgiving Day, Remembrance Day, Christmas Day.
     */
    fun holidayNameOn(date: LocalDate): String? {
        val y = date.year
        return holidaysForYear(y)[date]
    }

    fun holidaysForYear(year: Int): Map<LocalDate, String> {
        val map = linkedMapOf<LocalDate, String>()
        map[LocalDate.of(year, Month.JANUARY, 1)] = "New Year's Day"
        map[LocalDate.of(year, Month.FEBRUARY, 1).with(TemporalAdjusters.dayOfWeekInMonth(3, DayOfWeek.MONDAY))] =
            "Alberta Family Day"
        map[goodFriday(year)] = "Good Friday"
        map[LocalDate.of(year, Month.MAY, 25).with(TemporalAdjusters.previous(DayOfWeek.MONDAY))] =
            "Victoria Day"
        map[LocalDate.of(year, Month.JULY, 1)] = "Canada Day"
        map[LocalDate.of(year, Month.SEPTEMBER, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY))] =
            "Labour Day"
        map[LocalDate.of(year, Month.OCTOBER, 1).with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY))] =
            "Thanksgiving Day"
        map[LocalDate.of(year, Month.NOVEMBER, 11)] = "Remembrance Day"
        map[LocalDate.of(year, Month.DECEMBER, 25)] = "Christmas Day"
        return map
    }

    /**
     * Alberta Employment Standards require at least a 30-minute break for shifts longer than 5 hours,
     * and two 30-minute breaks (60m total) at 10+ hours.
     */
    fun recommendedBreakMinutes(shiftSpanMinutes: Int): Int = when {
        shiftSpanMinutes >= 10 * 60 -> 60
        shiftSpanMinutes > 5 * 60 -> 30
        else -> 0
    }

    private fun goodFriday(year: Int): LocalDate {
        // Anonymous Gregorian algorithm for Easter Sunday, minus 2 days
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day).minusDays(2)
    }
}
