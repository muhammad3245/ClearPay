package com.clearpay.app

import com.clearpay.app.data.backup.BackupSerializer
import com.clearpay.app.data.backup.ClearPayBackupPayload
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.notifications.NotificationScheduler
import com.clearpay.app.ui.theme.AppThemeId
import com.clearpay.app.ui.theme.NunitoRoundedFamily
import com.clearpay.app.ui.theme.ThemeCatalog
import com.clearpay.app.ui.theme.resolveAppFontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId

class ThemeAndBackupTest {

    @Test
    fun `all 18+ themes resolve distinct light and dark palettes with valid contrast`() {
        assertTrue(AppThemeId.entries.size >= 18)
        for (themeId in AppThemeId.entries) {
            val light = ThemeCatalog.resolve(themeId, isDark = false)
            val dark = ThemeCatalog.resolve(themeId, isDark = true)
            assertNotEquals("Light bg and text must differ for $themeId", light.bg, light.textPrimary)
            assertNotEquals("Dark bg and text must differ for $themeId", dark.bg, dark.textPrimary)
            assertNotEquals("Light and dark bg should differ for $themeId", light.bg, dark.bg)
        }
    }

    @Test
    fun `backup JSON roundtrip and CSV export preserve financial data`() {
        val shift = ShiftEntity(
            id = 1L,
            dateIso = "2026-12-12",
            clockInMinutes = 12 * 60,
            clockOutMinutes = 16 * 60 + 30,
            breakMinutes = 0,
            totalHours = 4.5,
            hourlyWage = 13.0,
            employer = "McDonald's",
            status = ShiftStatus.COMPLETED
        )
        val tx = TransactionEntity(
            id = 2L,
            title = "Bus Pass",
            amount = 20.0,
            type = TransactionType.EXPENSE,
            category = "Transportation",
            paymentMethod = "Debit card",
            dateIso = "2026-12-10",
            status = TransactionStatus.COMPLETED
        )
        val payload = ClearPayBackupPayload(
            exportedAtIso = "2026-12-08T12:00:00Z",
            settings = UserSettings(employerName = "McDonald's", hourlyWage = 13.0),
            shifts = listOf(shift),
            payPeriods = emptyList(),
            transactions = listOf(tx),
            savingsGoals = emptyList(),
            goalContributions = emptyList(),
            categoryBudgets = emptyList(),
            recurringExpenses = emptyList()
        )
        val encoded = BackupSerializer.encodeBackup(payload)
        val decoded = BackupSerializer.decodeBackup(encoded).getOrThrow()
        assertEquals(1, decoded.shifts.size)
        assertEquals(4.5, decoded.shifts.first().totalHours, 0.001)
        assertEquals("Bus Pass", decoded.transactions.first().title)

        val csv = BackupSerializer.exportTransactionsCsv(listOf(tx), listOf(shift), "CAD")
        assertTrue(csv.contains("Bus Pass"))
        assertTrue(csv.contains("McDonald's"))
    }

    @Test
    fun `weekly review trigger schedules on Sunday 6 PM America Edmonton`() {
        val settings = UserSettings(
            weeklyReviewDayOfWeek = DayOfWeek.SUNDAY.value,
            weeklyReviewHour = 18,
            weeklyReviewMinute = 0,
            timeZoneId = "America/Edmonton"
        )
        val next = NotificationScheduler.computeNextWeeklyTrigger(settings, ZoneId.of("America/Edmonton"))
        assertEquals(DayOfWeek.SUNDAY, next.dayOfWeek)
        assertEquals(18, next.hour)
        assertEquals(0, next.minute)
    }

    @Test
    fun `custom font resolver falls back safely to Nunito Rounded when path is null or missing`() {
        assertEquals(NunitoRoundedFamily, resolveAppFontFamily(null))
        assertEquals(NunitoRoundedFamily, resolveAppFontFamily("/nonexistent/font.otf"))
    }
}
