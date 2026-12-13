package com.clearpay.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class ShiftStatus {
    COMPLETED,
    UPCOMING,
    CANCELLED
}

enum class PayPeriodStatus {
    OPEN,
    REVIEWED,
    AWAITING_PAYMENT,
    PAID
}

enum class TransactionType {
    INCOME,
    EXPENSE,
    SAVINGS_TRANSFER,
    SAVINGS_WITHDRAWAL
}

enum class TransactionStatus {
    PENDING,
    COMPLETED,
    CANCELLED
}

@Serializable
@Entity(tableName = "shifts")
data class ShiftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val clockInMinutes: Int? = null,
    val clockOutMinutes: Int? = null,
    val breakMinutes: Int = 0,
    val totalHours: Double,
    val hourlyWage: Double,
    val employer: String,
    val status: ShiftStatus = ShiftStatus.COMPLETED,
    val notes: String = "",
    val payPeriodId: Long? = null,
    val isDemo: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isStatHoliday: Boolean = false
)

@Serializable
@Entity(tableName = "pay_periods")
data class PayPeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDateIso: String,
    val endDateIso: String,
    val paydayIso: String,
    val status: PayPeriodStatus = PayPeriodStatus.OPEN,
    val reviewedAtMillis: Long? = null,
    val paidAtMillis: Long? = null,
    val estimatedHours: Double = 0.0,
    val estimatedGross: Double = 0.0,
    val estimatedFederalTax: Double = 0.0,
    val estimatedProvincialTax: Double = 0.0,
    val estimatedCpp: Double = 0.0,
    val estimatedEi: Double = 0.0,
    val estimatedNet: Double = 0.0,
    val actualPaidAmount: Double? = null,
    val snapshotHourlyWage: Double = 13.0,
    val snapshotAge: Int = 15,
    val snapshotProvinceCode: String = "AB",
    val snapshotTaxYear: Int = 2026,
    val notes: String = "",
    val isDemo: Boolean = false
)

@Serializable
@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val paymentMethod: String,
    val dateIso: String,
    val status: TransactionStatus = TransactionStatus.COMPLETED,
    val linkedPayPeriodId: Long? = null,
    val linkedGoalId: Long? = null,
    val notes: String = "",
    val isDemo: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val importHash: String? = null,
    val reimbursedAmount: Double = 0.0
)

@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val targetDateIso: String? = null,
    val isPrimary: Boolean = false,
    val isDemo: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "goal_contributions")
data class GoalContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amount: Double,
    val dateIso: String,
    val sourceLabel: String,
    val linkedPayPeriodId: Long? = null,
    val isDemo: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val monthlyLimit: Double,
    val isCustom: Boolean = false,
    val isDemo: Boolean = false
)

@Serializable
@Entity(tableName = "recurring_expenses")
data class RecurringExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val paymentMethod: String,
    val dayOfMonth: Int,
    val isActive: Boolean = true,
    val isDemo: Boolean = false
)
