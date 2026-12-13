package com.clearpay.app.data.backup

import com.clearpay.app.data.db.CategoryBudgetEntity
import com.clearpay.app.data.db.GoalContributionEntity
import com.clearpay.app.data.db.PayPeriodEntity
import com.clearpay.app.data.db.RecurringExpenseEntity
import com.clearpay.app.data.db.SavingsGoalEntity
import com.clearpay.app.data.db.ShiftEntity
import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.prefs.UserSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ClearPayBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtIso: String,
    val settings: UserSettings,
    val shifts: List<ShiftEntity>,
    val payPeriods: List<PayPeriodEntity>,
    val transactions: List<TransactionEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val goalContributions: List<GoalContributionEntity>,
    val categoryBudgets: List<CategoryBudgetEntity>,
    val recurringExpenses: List<RecurringExpenseEntity>
)

object BackupSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeBackup(payload: ClearPayBackupPayload): String = json.encodeToString(payload)

    fun decodeBackup(rawJson: String): Result<ClearPayBackupPayload> = runCatching {
        json.decodeFromString<ClearPayBackupPayload>(rawJson)
    }

    fun exportTransactionsCsv(
        transactions: List<TransactionEntity>,
        shifts: List<ShiftEntity>,
        currency: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("RecordType,Date,Title,Category,Method,TypeOrStatus,Hours,Amount($currency),Notes")
        for (tx in transactions) {
            sb.appendLine(
                listOf(
                    "Transaction",
                    tx.dateIso,
                    csvEscape(tx.title),
                    csvEscape(tx.category),
                    csvEscape(tx.paymentMethod),
                    "${tx.type.name}/${tx.status.name}",
                    "",
                    String.format("%.2f", tx.amount),
                    csvEscape(tx.notes)
                ).joinToString(",")
            )
        }
        for (s in shifts) {
            sb.appendLine(
                listOf(
                    "Shift",
                    s.dateIso,
                    csvEscape(s.employer),
                    "Work Shift",
                    "Hourly @ ${String.format("%.2f", s.hourlyWage)}",
                    s.status.name,
                    String.format("%.2f", s.totalHours),
                    String.format("%.2f", s.totalHours * s.hourlyWage),
                    csvEscape(s.notes)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }
}
