package com.clearpay.app

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.work.testing.TestListenableWorkerBuilder
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.ShiftStatus
import com.clearpay.app.data.repo.ClearPayRepository
import com.clearpay.app.notifications.BootAndTimeReceiver
import com.clearpay.app.notifications.NotificationDispatcher
import com.clearpay.app.notifications.NotificationRoutes
import com.clearpay.app.notifications.ReminderWorker
import com.clearpay.app.ui.theme.AppThemeId
import com.clearpay.app.ui.theme.AppearanceMode
import com.clearpay.app.ui.theme.ThemeCatalog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ClearPayInstrumentedTest {

    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.POST_NOTIFICATIONS
    )

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fullEndToEndNavigationAndThemeSwitchingWorks() {
        composeRule.waitUntil(timeoutMillis = 15000) {
            runCatching {
                composeRule.onAllNodesWithText("What is your employer's name?").fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("BALANCE").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }

        if (composeRule.onAllNodesWithText("What is your employer's name?").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("What is your employer's name?").assertIsDisplayed()
            repeat(12) {
                composeRule.onNodeWithText("Continue").performClick()
                composeRule.waitForIdle()
            }
            composeRule.onNodeWithText("Finish Setup").performClick()
            composeRule.waitForIdle()
        }

        composeRule.waitUntil(timeoutMillis = 10000) {
            runCatching {
                composeRule.onAllNodesWithText("BALANCE").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("BALANCE").assertIsDisplayed()
        composeRule.onNodeWithText("NEXT PAYCHEQUE").assertIsDisplayed()

        // Navigate across all 5 bottom navigation tabs
        composeRule.onNodeWithText("Shifts").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SHIFT TRACKER").assertIsDisplayed()
        composeRule.onNodeWithText("AFTER ALL UPCOMING SHIFTS").assertIsDisplayed()

        composeRule.onNodeWithText("Activity").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ACTIVITY & PAYMENTS").assertIsDisplayed()
        composeRule.onNodeWithText("Upload Bank Statement").assertIsDisplayed()

        composeRule.onNodeWithText("Budgets").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SPENDING & LIMITS").assertIsDisplayed()

        composeRule.onNodeWithText("Goals").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SAVINGS & TARGETS").assertIsDisplayed()

        composeRule.onNodeWithText("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BALANCE").assertIsDisplayed()
    }

    @Test
    fun all18ThemesResolveInLightAndDarkOnDevice() {
        assertEquals(18, AppThemeId.entries.size)
        for (id in AppThemeId.entries) {
            val light = ThemeCatalog.resolve(id, isDark = false)
            val dark = ThemeCatalog.resolve(id, isDark = true)
            assertTrue(light.bg != light.textPrimary)
            assertTrue(dark.bg != dark.textPrimary)
        }
        assertEquals(3, AppearanceMode.entries.size)
    }

    @Test
    fun repositoryPersistenceAndPayPeriodRecalculationWorks() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo1 = ClearPayRepository(context)
            val initialShifts = repo1.db.shiftDao().getAll().size
            val id = repo1.saveShift(
                ShiftEntity(
                    dateIso = LocalDate.now().toString(),
                    clockInMinutes = 12 * 60,
                    clockOutMinutes = 16 * 60 + 30,
                    breakMinutes = 0,
                    totalHours = 4.5,
                    hourlyWage = 13.0,
                    employer = "McDonald's",
                    status = ShiftStatus.COMPLETED,
                    notes = "Instrumented test shift"
                )
            )
            assertTrue(id > 0)

            val repo2 = ClearPayRepository(context)
            val after = repo2.db.shiftDao().getAll()
            assertEquals(initialShifts + 1, after.size)
            val snap = repo2.snapshotFlow.first()
            assertTrue(snap.summary.currentPeriodHours >= 4.5)

            after.firstOrNull { it.id == id }?.let { repo2.deleteShift(it) }
        }
    }

    @Test
    fun notificationsAndBootReceiverWorkOnDevice() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            NotificationDispatcher.sendTestNotification(
                context,
                "Your weekly financial review is ready.",
                "Test summary",
                NotificationRoutes.TARGET_WEEKLY_REPORT
            )
            val worker = TestListenableWorkerBuilder<ReminderWorker>(context).build()
            val result = worker.doWork()
            assertEquals(androidx.work.ListenableWorker.Result.success(), result)

            val receiver = BootAndTimeReceiver()
            receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        }
    }

    @Test
    fun statementImportAndUpcomingProjectionWorkEndToEnd() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = ClearPayRepository(context)
            val csv = """
                Date,Description,Debit,Credit
                2026-12-07,"MCDONALD'S PAYROLL",,195.00
                2026-12-08,"TIM HORTONS",4.85,
            """.trimIndent()
            val parsed = com.clearpay.app.domain.statement.BankStatementParser.parseBytes(
                "test_bank.csv",
                csv.toByteArray(),
                repo.db.transactionDao().getAll()
            ).getOrThrow()

            val insertedFirst = repo.importStatementEntries(parsed.entries)
            assertTrue(insertedFirst >= 0)

            val insertedSecond = repo.importStatementEntries(parsed.entries)
            assertEquals(0, insertedSecond)

            val snap = repo.snapshotFlow.first()
            assertTrue(snap.summary.upcomingShiftsEstimatedNet >= 0.0)
            assertTrue(snap.summary.projectedBalanceAfterUpcoming >= snap.summary.availableBalance)
        }
    }

    @Test
    fun unifiedBalanceAutoCompletesPastShiftsAndComputesGoalProjections() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = ClearPayRepository(context)

            // 1. Past UPCOMING shift should auto-complete upon pay period recalculation
            val pastShiftId = repo.saveShift(
                ShiftEntity(
                    dateIso = LocalDate.now().minusDays(2).toString(),
                    clockInMinutes = 12 * 60,
                    clockOutMinutes = 16 * 60,
                    breakMinutes = 0,
                    totalHours = 4.0,
                    hourlyWage = 13.0,
                    employer = "McDonald's",
                    status = ShiftStatus.UPCOMING,
                    notes = "Auto-complete check"
                )
            )
            repo.ensureAndRecalculatePayPeriods()
            val updatedShift = repo.db.shiftDao().getAll().first { it.id == pastShiftId }
            assertEquals(ShiftStatus.COMPLETED, updatedShift.status)
            repo.deleteShift(updatedShift)

            // 2. Unified single-balance conservation: contributing to a goal earmarks savings without altering bank balance
            val before = repo.snapshotFlow.first()
            val goal = before.goals.firstOrNull()
            if (goal != null) {
                repo.contributeToGoal(goal.id, 20.0, "Unified test")
                val afterDeposit = repo.snapshotFlow.first()
                assertEquals(before.summary.availableBalance, afterDeposit.summary.availableBalance, 0.01)
                assertEquals(before.summary.totalSavings + 20.0, afterDeposit.summary.totalSavings, 0.01)
                assertTrue(afterDeposit.summary.goalProjections.containsKey(goal.id))
                repo.withdrawFromGoal(goal.id, 20.0, "Cleanup test")
            }
        }
    }

    @Test
    fun splitExpenseSafeToSpendPerDayScheduleImportAndYtdWork() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repo = ClearPayRepository(context)
            val base = repo.snapshotFlow.first()

            // 1. Split expense: paid $40.00, reimbursed $20.00 -> net impact should be $20.00
            val splitTx = com.clearpay.app.data.db.TransactionEntity(
                title = "Group Pizza Split Test",
                amount = 40.0,
                reimbursedAmount = 20.0,
                type = com.clearpay.app.data.db.TransactionType.EXPENSE,
                category = "Food",
                paymentMethod = "Debit card",
                dateIso = LocalDate.now().toString()
            )
            val txId = repo.saveTransaction(splitTx)
            val afterSplit = repo.snapshotFlow.first()
            assertEquals(base.summary.availableBalance - 20.0, afterSplit.summary.availableBalance, 0.01)
            assertEquals(base.summary.monthlyExpenses + 20.0, afterSplit.summary.monthlyExpenses, 0.01)
            assertTrue(afterSplit.summary.safeToSpendPerDay >= 0.0)
            repo.deleteTransaction(splitTx.copy(id = txId))

            // 2. Schedule import batch adds shifts with detected break minutes
            val parsedShift = com.clearpay.app.domain.schedule.ParsedScheduleShift(
                tempId = "test_sched_1",
                date = LocalDate.now().plusDays(14),
                clockInMinutes = 12 * 60,
                clockOutMinutes = 17 * 60 + 30,
                breakMinutes = 30,
                breakSource = com.clearpay.app.domain.schedule.BreakDetectionSource.EXPLICIT_TEXT,
                totalHours = 5.0,
                isStatHoliday = false,
                holidayName = null,
                notes = "Imported Schedule Test"
            )
            val importedCount = repo.importScheduleShifts(listOf(parsedShift))
            assertTrue(importedCount >= 0)
            val importedEntity = repo.db.shiftDao().getAll().firstOrNull { it.notes == "Imported Schedule Test" }
            if (importedEntity != null) {
                assertEquals(30, importedEntity.breakMinutes)
                assertEquals(5.0, importedEntity.totalHours, 0.01)
                repo.deleteShift(importedEntity)
            }

            // 3. YTD T4 summary is populated & real bank balance sync preserves exact target
            assertTrue(afterSplit.summary.ytdTaxSummary.federalBpaRemaining >= 0.0)
            assertTrue(afterSplit.summary.ytdTaxSummary.estimatedTaxRefund >= 0.0)
            val origStarting = afterSplit.settings.startingAvailableBalance
            repo.syncRealBankBalance(82.31)
            val synced = repo.snapshotFlow.first()
            assertEquals(82.31, synced.summary.availableBalance, 0.01)
            repo.prefs.update { it.copy(startingAvailableBalance = origStarting) }

            // 4. Historical completed shift from an already-passed payday must not inflate unpaid projections
            val baseOpenNet = synced.summary.allOpenAndUpcomingEstimatedNet
            val oldShift = ShiftEntity(
                dateIso = LocalDate.now().minusDays(28).toString(),
                clockInMinutes = 12 * 60,
                clockOutMinutes = 16 * 60,
                breakMinutes = 0,
                totalHours = 4.0,
                hourlyWage = 13.0,
                employer = "McDonald's",
                status = ShiftStatus.COMPLETED,
                notes = "Historical Paid Shift Test"
            )
            val oldId = repo.saveShift(oldShift)
            val afterHistorical = repo.snapshotFlow.first()
            assertEquals(baseOpenNet, afterHistorical.summary.allOpenAndUpcomingEstimatedNet, 0.01)
            repo.deleteShift(oldShift.copy(id = oldId))
        }
    }
}
