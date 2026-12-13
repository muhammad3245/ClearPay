package com.clearpay.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class ClearPayConverters {
    @TypeConverter fun fromShiftStatus(v: ShiftStatus): String = v.name
    @TypeConverter fun toShiftStatus(v: String): ShiftStatus = ShiftStatus.valueOf(v)

    @TypeConverter fun fromPayPeriodStatus(v: PayPeriodStatus): String = v.name
    @TypeConverter fun toPayPeriodStatus(v: String): PayPeriodStatus = PayPeriodStatus.valueOf(v)

    @TypeConverter fun fromTxType(v: TransactionType): String = v.name
    @TypeConverter fun toTxType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromTxStatus(v: TransactionStatus): String = v.name
    @TypeConverter fun toTxStatus(v: String): TransactionStatus = TransactionStatus.valueOf(v)
}

@Database(
    entities = [
        ShiftEntity::class,
        PayPeriodEntity::class,
        TransactionEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        CategoryBudgetEntity::class,
        RecurringExpenseEntity::class
    ],
    version = 4,
    exportSchema = true
)
@TypeConverters(ClearPayConverters::class)
abstract class ClearPayDatabase : RoomDatabase() {
    abstract fun shiftDao(): ShiftDao
    abstract fun payPeriodDao(): PayPeriodDao
    abstract fun transactionDao(): TransactionDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun goalContributionDao(): GoalContributionDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun recurringExpenseDao(): RecurringExpenseDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN importHash TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shifts ADD COLUMN isStatHoliday INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN reimbursedAmount REAL NOT NULL DEFAULT 0.0")
            }
        }

        @Volatile
        private var INSTANCE: ClearPayDatabase? = null

        fun getInstance(context: Context): ClearPayDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ClearPayDatabase::class.java,
                    "clearpay_local.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
