package com.clearpay.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShiftDao {
    @Query("SELECT * FROM shifts ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts ORDER BY dateIso DESC, createdAtMillis DESC")
    suspend fun getAll(): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE dateIso BETWEEN :startIso AND :endIso ORDER BY dateIso ASC")
    suspend fun getBetween(startIso: String, endIso: String): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE id = :id")
    suspend fun getById(id: Long): ShiftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shift: ShiftEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shifts: List<ShiftEntity>)

    @Update
    suspend fun update(shift: ShiftEntity)

    @Delete
    suspend fun delete(shift: ShiftEntity)

    @Query("DELETE FROM shifts WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM shifts")
    suspend fun deleteAll()
}

@Dao
interface PayPeriodDao {
    @Query("SELECT * FROM pay_periods ORDER BY paydayIso DESC")
    fun observeAll(): Flow<List<PayPeriodEntity>>

    @Query("SELECT * FROM pay_periods ORDER BY paydayIso DESC")
    suspend fun getAll(): List<PayPeriodEntity>

    @Query("SELECT * FROM pay_periods WHERE id = :id")
    suspend fun getById(id: Long): PayPeriodEntity?

    @Query("SELECT * FROM pay_periods WHERE startDateIso <= :dateIso AND endDateIso >= :dateIso LIMIT 1")
    suspend fun getContainingDate(dateIso: String): PayPeriodEntity?

    @Query("SELECT * FROM pay_periods WHERE paydayIso = :paydayIso LIMIT 1")
    suspend fun getByPayday(paydayIso: String): PayPeriodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(period: PayPeriodEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(periods: List<PayPeriodEntity>)

    @Update
    suspend fun update(period: PayPeriodEntity)

    @Delete
    suspend fun delete(period: PayPeriodEntity)

    @Query("DELETE FROM pay_periods WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM pay_periods")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY dateIso DESC, createdAtMillis DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(txs: List<TransactionEntity>)

    @Update
    suspend fun update(tx: TransactionEntity)

    @Delete
    suspend fun delete(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY isPrimary DESC, createdAtMillis ASC")
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY isPrimary DESC, createdAtMillis ASC")
    suspend fun getAll(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getById(id: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(goals: List<SavingsGoalEntity>)

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Delete
    suspend fun delete(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAll()
}

@Dao
interface GoalContributionDao {
    @Query("SELECT * FROM goal_contributions ORDER BY dateIso DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<GoalContributionEntity>>

    @Query("SELECT * FROM goal_contributions ORDER BY dateIso DESC, createdAtMillis DESC")
    suspend fun getAll(): List<GoalContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contribution: GoalContributionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(contributions: List<GoalContributionEntity>)

    @Query("DELETE FROM goal_contributions WHERE goalId = :goalId")
    suspend fun deleteForGoal(goalId: Long)

    @Query("DELETE FROM goal_contributions WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM goal_contributions")
    suspend fun deleteAll()
}

@Dao
interface CategoryBudgetDao {
    @Query("SELECT * FROM category_budgets ORDER BY category ASC")
    fun observeAll(): Flow<List<CategoryBudgetEntity>>

    @Query("SELECT * FROM category_budgets ORDER BY category ASC")
    suspend fun getAll(): List<CategoryBudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: CategoryBudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<CategoryBudgetEntity>)

    @Update
    suspend fun update(budget: CategoryBudgetEntity)

    @Delete
    suspend fun delete(budget: CategoryBudgetEntity)

    @Query("DELETE FROM category_budgets WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM category_budgets")
    suspend fun deleteAll()
}

@Dao
interface RecurringExpenseDao {
    @Query("SELECT * FROM recurring_expenses ORDER BY dayOfMonth ASC")
    fun observeAll(): Flow<List<RecurringExpenseEntity>>

    @Query("SELECT * FROM recurring_expenses ORDER BY dayOfMonth ASC")
    suspend fun getAll(): List<RecurringExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecurringExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecurringExpenseEntity>)

    @Update
    suspend fun update(item: RecurringExpenseEntity)

    @Delete
    suspend fun delete(item: RecurringExpenseEntity)

    @Query("DELETE FROM recurring_expenses WHERE isDemo = 1")
    suspend fun deleteDemo()

    @Query("DELETE FROM recurring_expenses")
    suspend fun deleteAll()
}
