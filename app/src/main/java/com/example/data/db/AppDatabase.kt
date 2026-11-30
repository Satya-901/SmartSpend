package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.FinanceDao
import com.example.data.model.AccountEntity
import com.example.data.model.BudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DashboardWidgetEntity
import com.example.data.model.DebtEntity
import com.example.data.model.GoalContributionEntity
import com.example.data.model.RecurringTransactionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TransactionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        DebtEntity::class,
        RecurringTransactionEntity::class,
        DashboardWidgetEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smartspend_db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        seedDefaultCategories(database.financeDao())
                        seedDefaultWidgets(database.financeDao())
                    }
                }
            }
        }

        suspend fun seedDefaultCategories(dao: FinanceDao) {
            if (dao.getCategoryCount() > 0) return

            val defaultExpense = listOf(
                CategoryEntity(name = "Food & Dining", type = "EXPENSE", iconName = "restaurant", colorHex = "#EF4444"),
                CategoryEntity(name = "Shopping", type = "EXPENSE", iconName = "shopping_bag", colorHex = "#F97316"),
                CategoryEntity(name = "Transportation", type = "EXPENSE", iconName = "directions_bus", colorHex = "#F59E0B"),
                CategoryEntity(name = "Fuel", type = "EXPENSE", iconName = "local_gas_station", colorHex = "#EAB308"),
                CategoryEntity(name = "Rent", type = "EXPENSE", iconName = "home", colorHex = "#84CC16"),
                CategoryEntity(name = "Electricity & Bills", type = "EXPENSE", iconName = "bolt", colorHex = "#10B981"),
                CategoryEntity(name = "Healthcare", type = "EXPENSE", iconName = "medical_services", colorHex = "#06B6D4"),
                CategoryEntity(name = "Entertainment", type = "EXPENSE", iconName = "movie", colorHex = "#3B82F6"),
                CategoryEntity(name = "Travel", type = "EXPENSE", iconName = "flight", colorHex = "#6366F1"),
                CategoryEntity(name = "Education", type = "EXPENSE", iconName = "school", colorHex = "#8B5CF6"),
                CategoryEntity(name = "Groceries", type = "EXPENSE", iconName = "shopping_cart", colorHex = "#EC4899"),
                CategoryEntity(name = "Personal Care", type = "EXPENSE", iconName = "spa", colorHex = "#F43F5E"),
                CategoryEntity(name = "Subscriptions", type = "EXPENSE", iconName = "subscriptions", colorHex = "#14B8A6"),
                CategoryEntity(name = "EMI & Loans", type = "EXPENSE", iconName = "account_balance", colorHex = "#64748B"),
                CategoryEntity(name = "Other", type = "EXPENSE", iconName = "more_horiz", colorHex = "#94A3B8")
            )

            val defaultIncome = listOf(
                CategoryEntity(name = "Salary", type = "INCOME", iconName = "payments", colorHex = "#10B981"),
                CategoryEntity(name = "Freelancing", type = "INCOME", iconName = "laptop", colorHex = "#06B6D4"),
                CategoryEntity(name = "Business", type = "INCOME", iconName = "storefront", colorHex = "#3B82F6"),
                CategoryEntity(name = "Investments", type = "INCOME", iconName = "trending_up", colorHex = "#8B5CF6"),
                CategoryEntity(name = "Interest", type = "INCOME", iconName = "percent", colorHex = "#F59E0B"),
                CategoryEntity(name = "Gifts", type = "INCOME", iconName = "card_giftcard", colorHex = "#EC4899"),
                CategoryEntity(name = "Other Income", type = "INCOME", iconName = "attach_money", colorHex = "#14B8A6")
            )

            dao.insertCategories(defaultExpense + defaultIncome)
        }

        suspend fun seedDefaultWidgets(dao: FinanceDao) {
            if (dao.getDashboardWidgetCount() > 0) return

            val defaults = listOf(
                DashboardWidgetEntity(widgetType = "TOTAL_BALANCE", title = "Total Available Balance", size = "LARGE", orderIndex = 0),
                DashboardWidgetEntity(widgetType = "TOTAL_INCOME", title = "Total Income", size = "SMALL", orderIndex = 1),
                DashboardWidgetEntity(widgetType = "TOTAL_EXPENSES", title = "Total Expenses", size = "SMALL", orderIndex = 2),
                DashboardWidgetEntity(widgetType = "NET_WORTH", title = "Net Cash Flow", size = "SMALL", orderIndex = 3),
                DashboardWidgetEntity(widgetType = "TOTAL_SAVINGS", title = "Total Savings", size = "SMALL", orderIndex = 4),
                DashboardWidgetEntity(widgetType = "BUDGET_ALERTS", title = "Budget Alerts", size = "MEDIUM", orderIndex = 5),
                DashboardWidgetEntity(widgetType = "INCOME_EXPENSE_CHART", title = "Cash Flow Trend", size = "LARGE", orderIndex = 6),
                DashboardWidgetEntity(widgetType = "EXPENSE_BREAKDOWN", title = "Expense Breakdown", size = "LARGE", orderIndex = 7),
                DashboardWidgetEntity(widgetType = "ACCOUNT_BALANCES", title = "Account Balances", size = "MEDIUM", orderIndex = 8),
                DashboardWidgetEntity(widgetType = "UPCOMING_BILLS", title = "Upcoming Bills", size = "MEDIUM", orderIndex = 9),
                DashboardWidgetEntity(widgetType = "RECENT_TRANSACTIONS", title = "Recent Transactions", size = "LARGE", orderIndex = 10),
                DashboardWidgetEntity(widgetType = "SAVINGS_GOALS_PROGRESS", title = "Savings Goals", size = "MEDIUM", orderIndex = 11),
                DashboardWidgetEntity(widgetType = "MONEY_I_LENT", title = "Money I Lent", size = "SMALL", orderIndex = 12),
                DashboardWidgetEntity(widgetType = "MONEY_I_BORROWED", title = "Money I Borrowed", size = "SMALL", orderIndex = 13),
                DashboardWidgetEntity(widgetType = "FINANCIAL_HEALTH", title = "Financial Health", size = "MEDIUM", orderIndex = 14)
            )

            dao.insertDashboardWidgets(defaults)
        }
    }
}
