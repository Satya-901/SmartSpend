package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // CASH, BANK, UPI, CREDIT_CARD, SAVINGS, WALLET
    val balance: Double,
    val initialBalance: Double = 0.0,
    val accountNumberLast4: String = "",
    val colorHex: String = "#059669"
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // EXPENSE, INCOME
    val iconName: String,
    val colorHex: String,
    val isCustom: Boolean = false
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String, // EXPENSE, INCOME, TRANSFER
    val sourceAccountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long? = null,
    val subCategory: String = "",
    val paymentMethod: String = "UPI",
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "",
    val tags: String = "",
    val receiptUri: String? = null,
    val location: String? = null
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long? = null, // null represents overall total budget
    val limitAmount: Double,
    val period: String = "MONTHLY", // MONTHLY, WEEKLY
    val month: Int, // 1-12
    val year: Int
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0,
    val targetDate: Long,
    val colorHex: String = "#10B981"
)

@Entity(tableName = "goal_contributions")
data class GoalContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amount: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val amount: Double,
    val paidAmount: Double = 0.0,
    val isBorrowed: Boolean, // true = borrowed by me, false = lent by me
    val startDate: Long = System.currentTimeMillis(),
    val dueDate: Long,
    val status: String = "PENDING", // PENDING, PARTIAL, SETTLED
    val notes: String = ""
)

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amount: Double,
    val type: String = "EXPENSE", // EXPENSE, INCOME
    val accountId: Long,
    val categoryId: Long,
    val frequency: String = "MONTHLY", // DAILY, WEEKLY, MONTHLY, YEARLY
    val nextExecutionDate: Long,
    val isActive: Boolean = true,
    val notes: String = ""
)

@Entity(tableName = "dashboard_widgets")
data class DashboardWidgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val widgetType: String,
    val title: String,
    val size: String = "MEDIUM", // SMALL (1 col), MEDIUM (2 cols compact), LARGE (2 cols full)
    val orderIndex: Int = 0,
    val isVisible: Boolean = true,
    val customDateRange: String = "DEFAULT", // DEFAULT, TODAY, THIS_WEEK, THIS_MONTH, THIS_YEAR, ALL_TIME
    val selectedAccountId: Long? = null,
    val selectedCategoryId: Long? = null
)
