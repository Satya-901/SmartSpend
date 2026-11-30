package com.example.data.repository

import com.example.data.dao.FinanceDao
import com.example.data.db.AppDatabase
import com.example.data.model.AccountEntity
import com.example.data.model.BudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DebtEntity
import com.example.data.model.GoalContributionEntity
import com.example.data.model.RecurringTransactionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TransactionEntity
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FinanceRepository(private val dao: FinanceDao) {

    val allAccounts: Flow<List<AccountEntity>> = dao.getAllAccounts()
    val allCategories: Flow<List<CategoryEntity>> = dao.getAllCategories()
    val allTransactions: Flow<List<TransactionEntity>> = dao.getAllTransactions()
    val allSavingsGoals: Flow<List<SavingsGoalEntity>> = dao.getAllSavingsGoals()
    val allDebts: Flow<List<DebtEntity>> = dao.getAllDebts()
    val allRecurring: Flow<List<RecurringTransactionEntity>> = dao.getAllRecurringTransactions()

    fun getBudgetsForMonth(month: Int, year: Int): Flow<List<BudgetEntity>> =
        dao.getBudgetsForMonth(month, year)

    fun getGoalContributions(goalId: Long): Flow<List<GoalContributionEntity>> =
        dao.getContributionsForGoal(goalId)

    suspend fun ensureDefaultCategories() {
        AppDatabase.seedDefaultCategories(dao)
    }

    // Account CRUD
    suspend fun addAccount(account: AccountEntity): Long = dao.insertAccount(account)
    suspend fun updateAccount(account: AccountEntity) = dao.updateAccount(account)
    suspend fun deleteAccount(account: AccountEntity) = dao.deleteAccount(account)
    suspend fun getAccountById(id: Long): AccountEntity? = dao.getAccountById(id)

    // Category CRUD
    suspend fun addCategory(category: CategoryEntity): Long = dao.insertCategory(category)
    suspend fun updateCategory(category: CategoryEntity) = dao.updateCategory(category)
    suspend fun deleteCategory(category: CategoryEntity) = dao.deleteCategory(category)

    // Transaction CRUD
    suspend fun addTransaction(tx: TransactionEntity): Long = dao.addTransaction(tx)
    suspend fun deleteTransaction(tx: TransactionEntity) = dao.deleteTransaction(tx)
    suspend fun updateTransaction(oldTx: TransactionEntity, newTx: TransactionEntity) =
        dao.updateTransaction(oldTx, newTx)

    // Budgets CRUD
    suspend fun addBudget(budget: BudgetEntity): Long = dao.insertBudget(budget)
    suspend fun updateBudget(budget: BudgetEntity) = dao.updateBudget(budget)
    suspend fun deleteBudget(budget: BudgetEntity) = dao.deleteBudget(budget)

    // Savings Goals
    suspend fun addSavingsGoal(goal: SavingsGoalEntity): Long = dao.insertSavingsGoal(goal)
    suspend fun updateSavingsGoal(goal: SavingsGoalEntity) = dao.updateSavingsGoal(goal)
    suspend fun deleteSavingsGoal(goal: SavingsGoalEntity) = dao.deleteSavingsGoal(goal)
    suspend fun addContribution(contribution: GoalContributionEntity) =
        dao.addGoalContribution(contribution)

    // Debts
    suspend fun addDebt(debt: DebtEntity): Long = dao.insertDebt(debt)
    suspend fun updateDebt(debt: DebtEntity) = dao.updateDebt(debt)
    suspend fun deleteDebt(debt: DebtEntity) = dao.deleteDebt(debt)
    suspend fun recordDebtRepayment(debtId: Long, amount: Double) =
        dao.recordDebtRepayment(debtId, amount)

    // Recurring
    suspend fun addRecurring(recurring: RecurringTransactionEntity): Long =
        dao.insertRecurringTransaction(recurring)
    suspend fun updateRecurring(recurring: RecurringTransactionEntity) =
        dao.updateRecurringTransaction(recurring)
    suspend fun deleteRecurring(recurring: RecurringTransactionEntity) =
        dao.deleteRecurringTransaction(recurring)

    // Process recurring bill into a real transaction
    suspend fun executeRecurringTransaction(recurring: RecurringTransactionEntity): Long {
        val newTx = TransactionEntity(
            amount = recurring.amount,
            type = recurring.type,
            sourceAccountId = recurring.accountId,
            categoryId = recurring.categoryId,
            paymentMethod = "AUTO_PAY",
            timestamp = System.currentTimeMillis(),
            notes = "Recurring: ${recurring.title}. ${recurring.notes}".trim()
        )
        val id = dao.addTransaction(newTx)

        // Advance nextExecutionDate based on frequency
        val cal = Calendar.getInstance().apply { timeInMillis = recurring.nextExecutionDate }
        when (recurring.frequency.uppercase()) {
            "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, 1)
            "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            "YEARLY" -> cal.add(Calendar.YEAR, 1)
            else -> cal.add(Calendar.MONTH, 1) // default monthly
        }
        dao.updateRecurringTransaction(recurring.copy(nextExecutionDate = cal.timeInMillis))
        return id
    }

    // CSV Data Exporter
    fun exportTransactionsToCsv(
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>
    ): String {
        val accountMap = accounts.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        val sb = StringBuilder()
        sb.append("ID,Date,Type,Amount,Category,Subcategory,Account,TargetAccount,PaymentMethod,Notes,Tags\n")

        for (tx in transactions) {
            val dateStr = dateFormat.format(Date(tx.timestamp))
            val catName = categoryMap[tx.categoryId]?.name ?: "Uncategorized"
            val accName = accountMap[tx.sourceAccountId]?.name ?: "Unknown"
            val targetAccName = tx.targetAccountId?.let { accountMap[it]?.name } ?: ""
            val cleanNotes = tx.notes.replace(",", " ")
            val cleanTags = tx.tags.replace(",", ";")

            sb.append("${tx.id},\"$dateStr\",${tx.type},${tx.amount},\"$catName\",\"${tx.subCategory}\",\"$accName\",\"$targetAccName\",${tx.paymentMethod},\"$cleanNotes\",\"$cleanTags\"\n")
        }

        return sb.toString()
    }

    // Data Reset
    suspend fun resetAllData() {
        dao.clearAllTransactions()
        dao.clearAllAccounts()
        dao.clearAllBudgets()
        dao.clearAllSavingsGoals()
        dao.clearAllGoalContributions()
        dao.clearAllDebts()
        dao.clearAllRecurring()
        dao.clearAllDashboardWidgets()
    }

    // --- Widgets ---
    val allWidgets: Flow<List<com.example.data.model.DashboardWidgetEntity>> = dao.getAllDashboardWidgets()

    suspend fun ensureDefaultWidgets() {
        AppDatabase.seedDefaultWidgets(dao)
    }

    suspend fun addWidget(widget: com.example.data.model.DashboardWidgetEntity): Long =
        dao.insertDashboardWidget(widget)

    suspend fun updateWidget(widget: com.example.data.model.DashboardWidgetEntity) =
        dao.updateDashboardWidget(widget)

    suspend fun updateWidgets(widgets: List<com.example.data.model.DashboardWidgetEntity>) =
        dao.updateDashboardWidgets(widgets)

    suspend fun deleteWidget(widget: com.example.data.model.DashboardWidgetEntity) =
        dao.deleteDashboardWidget(widget)

    suspend fun resetDashboardWidgets() {
        dao.clearAllDashboardWidgets()
        AppDatabase.seedDefaultWidgets(dao)
    }
}
