package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.AccountEntity
import com.example.data.model.BudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DebtEntity
import com.example.data.model.GoalContributionEntity
import com.example.data.model.RecurringTransactionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {

    // --- Accounts ---
    @Query("SELECT * FROM accounts ORDER BY name ASC")
    fun getAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccountById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    // --- Categories ---
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY name ASC")
    fun getCategoriesByType(type: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Delete
    suspend fun deleteCategory(category: CategoryEntity)

    // --- Transactions ---
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :startTime AND :endTime ORDER BY timestamp DESC")
    fun getTransactionsInRange(startTime: Long, endTime: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE sourceAccountId = :accountId OR targetAccountId = :accountId ORDER BY timestamp DESC")
    fun getTransactionsForAccount(accountId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactionRecord(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransactionRecord(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransactionRecord(transaction: TransactionEntity)

    // Atomic transaction logging with account balance updates
    @Transaction
    suspend fun addTransaction(tx: TransactionEntity): Long {
        val id = insertTransactionRecord(tx)
        when (tx.type) {
            "EXPENSE" -> {
                val source = getAccountById(tx.sourceAccountId)
                if (source != null) {
                    updateAccount(source.copy(balance = source.balance - tx.amount))
                }
            }
            "INCOME" -> {
                val source = getAccountById(tx.sourceAccountId)
                if (source != null) {
                    updateAccount(source.copy(balance = source.balance + tx.amount))
                }
            }
            "TRANSFER" -> {
                val source = getAccountById(tx.sourceAccountId)
                if (source != null) {
                    updateAccount(source.copy(balance = source.balance - tx.amount))
                }
                if (tx.targetAccountId != null) {
                    val target = getAccountById(tx.targetAccountId)
                    if (target != null) {
                        updateAccount(target.copy(balance = target.balance + tx.amount))
                    }
                }
            }
        }
        return id
    }

    @Transaction
    suspend fun deleteTransaction(tx: TransactionEntity) {
        deleteTransactionRecord(tx)
        // Reverse balance impact
        when (tx.type) {
            "EXPENSE" -> {
                val source = getAccountById(tx.sourceAccountId)
                if (source != null) {
                    updateAccount(source.copy(balance = source.balance + tx.amount))
                }
            }
            "INCOME" -> {
                val source = getAccountById(tx.sourceAccountId)
                if (source != null) {
                    updateAccount(source.copy(balance = source.balance - tx.amount))
                }
            }
            "TRANSFER" -> {
                val source = getAccountById(tx.sourceAccountId)
                if (source != null) {
                    updateAccount(source.copy(balance = source.balance + tx.amount))
                }
                if (tx.targetAccountId != null) {
                    val target = getAccountById(tx.targetAccountId)
                    if (target != null) {
                        updateAccount(target.copy(balance = target.balance - tx.amount))
                    }
                }
            }
        }
    }

    @Transaction
    suspend fun updateTransaction(oldTx: TransactionEntity, newTx: TransactionEntity) {
        deleteTransaction(oldTx)
        addTransaction(newTx)
    }

    // --- Budgets ---
    @Query("SELECT * FROM budgets WHERE month = :month AND year = :year")
    fun getBudgetsForMonth(month: Int, year: Int): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity): Long

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    // --- Savings Goals & Contributions ---
    @Query("SELECT * FROM savings_goals ORDER BY targetDate ASC")
    fun getAllSavingsGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getSavingsGoalById(id: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateSavingsGoal(goal: SavingsGoalEntity)

    @Delete
    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity)

    @Query("SELECT * FROM goal_contributions WHERE goalId = :goalId ORDER BY timestamp DESC")
    fun getContributionsForGoal(goalId: Long): Flow<List<GoalContributionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalContributionRecord(contribution: GoalContributionEntity): Long

    @Transaction
    suspend fun addGoalContribution(contribution: GoalContributionEntity) {
        insertGoalContributionRecord(contribution)
        val goal = getSavingsGoalById(contribution.goalId)
        if (goal != null) {
            updateSavingsGoal(goal.copy(savedAmount = goal.savedAmount + contribution.amount))
        }
    }

    // --- Debts ---
    @Query("SELECT * FROM debts ORDER BY dueDate ASC")
    fun getAllDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getDebtById(id: Long): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Delete
    suspend fun deleteDebt(debt: DebtEntity)

    @Transaction
    suspend fun recordDebtRepayment(debtId: Long, paymentAmount: Double) {
        val debt = getDebtById(debtId) ?: return
        val newPaid = (debt.paidAmount + paymentAmount).coerceAtMost(debt.amount)
        val newStatus = if (newPaid >= debt.amount) "SETTLED" else "PARTIAL"
        updateDebt(debt.copy(paidAmount = newPaid, status = newStatus))
    }

    // --- Recurring Transactions ---
    @Query("SELECT * FROM recurring_transactions ORDER BY nextExecutionDate ASC")
    fun getAllRecurringTransactions(): Flow<List<RecurringTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringTransaction(recurring: RecurringTransactionEntity): Long

    @Update
    suspend fun updateRecurringTransaction(recurring: RecurringTransactionEntity)

    @Delete
    suspend fun deleteRecurringTransaction(recurring: RecurringTransactionEntity)

    // Full database reset (for Settings > Reset Data)
    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    @Query("DELETE FROM accounts")
    suspend fun clearAllAccounts()

    @Query("DELETE FROM budgets")
    suspend fun clearAllBudgets()

    @Query("DELETE FROM savings_goals")
    suspend fun clearAllSavingsGoals()

    @Query("DELETE FROM goal_contributions")
    suspend fun clearAllGoalContributions()

    @Query("DELETE FROM debts")
    suspend fun clearAllDebts()

    @Query("DELETE FROM recurring_transactions")
    suspend fun clearAllRecurring()

    // --- Dashboard Widgets ---
    @Query("SELECT * FROM dashboard_widgets ORDER BY orderIndex ASC")
    fun getAllDashboardWidgets(): Flow<List<com.example.data.model.DashboardWidgetEntity>>

    @Query("SELECT COUNT(*) FROM dashboard_widgets")
    suspend fun getDashboardWidgetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDashboardWidget(widget: com.example.data.model.DashboardWidgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDashboardWidgets(widgets: List<com.example.data.model.DashboardWidgetEntity>)

    @Update
    suspend fun updateDashboardWidget(widget: com.example.data.model.DashboardWidgetEntity)

    @Update
    suspend fun updateDashboardWidgets(widgets: List<com.example.data.model.DashboardWidgetEntity>)

    @Delete
    suspend fun deleteDashboardWidget(widget: com.example.data.model.DashboardWidgetEntity)

    @Query("DELETE FROM dashboard_widgets")
    suspend fun clearAllDashboardWidgets()
}
