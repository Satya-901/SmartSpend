package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.AccountEntity
import com.example.data.model.BudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DebtEntity
import com.example.data.model.GoalContributionEntity
import com.example.data.model.RecurringTransactionEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.FinanceRepository
import com.example.widget.SmartSpendWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

enum class DateFilter(val label: String) {
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    THIS_YEAR("This Year"),
    ALL_TIME("All Time")
}

data class CategorySpendItem(
    val category: CategoryEntity,
    val amount: Double,
    val percentage: Float
)

data class MonthTrendItem(
    val monthLabel: String,
    val income: Double,
    val expense: Double
)

data class DayTrendItem(
    val dayLabel: String,
    val expense: Double
)

data class BudgetUsage(
    val budget: BudgetEntity,
    val categoryName: String,
    val spentAmount: Double,
    val limitAmount: Double,
    val percentage: Float,
    val isOverBudget: Boolean
)

class SmartSpendViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: FinanceRepository

    init {
        val db = AppDatabase.getDatabase(application)
        repository = FinanceRepository(db.financeDao())
        viewModelScope.launch {
            repository.ensureDefaultCategories()
            repository.ensureDefaultWidgets()
        }
    }

    // Raw entity streams
    val accounts: StateFlow<List<AccountEntity>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransactions: StateFlow<List<TransactionEntity>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsGoals: StateFlow<List<SavingsGoalEntity>> = repository.allSavingsGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<DebtEntity>> = repository.allDebts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recurringList: StateFlow<List<RecurringTransactionEntity>> = repository.allRecurring
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Month & Year state for budgets
    private val currentCal = Calendar.getInstance()
    val currentMonth = MutableStateFlow(currentCal.get(Calendar.MONTH) + 1)
    val currentYear = MutableStateFlow(currentCal.get(Calendar.YEAR))

    val currentBudgets: StateFlow<List<BudgetEntity>> = combine(
        currentMonth,
        currentYear
    ) { m, y -> m to y }
        .combine(repository.getBudgetsForMonth(currentCal.get(Calendar.MONTH) + 1, currentCal.get(Calendar.YEAR))) { _, b -> b }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User preference state
    val currencySymbol = MutableStateFlow("₹")
    val selectedDateFilter = MutableStateFlow(DateFilter.THIS_MONTH)
    val searchQuery = MutableStateFlow("")
    val selectedTypeFilter = MutableStateFlow("ALL") // ALL, EXPENSE, INCOME, TRANSFER
    val selectedCategoryFilter = MutableStateFlow<Long?>(null)
    val selectedAccountFilter = MutableStateFlow<Long?>(null)

    // Dark Mode: null = system default, true = dark, false = light
    val darkModeOverride = MutableStateFlow<Boolean?>(null)

    // Total Available Balance (Sum of all account balances)
    val totalAvailableBalance: StateFlow<Double> = accounts.combine(MutableStateFlow(0)) { accs, _ ->
        accs.sumOf { it.balance }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Filtered Transactions
    val filteredTransactions: StateFlow<List<TransactionEntity>> = combine(
        allTransactions,
        selectedDateFilter,
        searchQuery,
        selectedTypeFilter,
        selectedCategoryFilter
    ) { txs, dateFilter, query, typeFilter, catFilter ->
        val range = getDateRange(dateFilter)
        txs.filter { tx ->
            val matchesDate = tx.timestamp in range.first..range.second
            val matchesType = typeFilter == "ALL" || tx.type == typeFilter
            val matchesCat = catFilter == null || tx.categoryId == catFilter
            val matchesQuery = if (query.isBlank()) true else {
                tx.notes.contains(query, ignoreCase = true) ||
                        tx.tags.contains(query, ignoreCase = true) ||
                        tx.subCategory.contains(query, ignoreCase = true) ||
                        tx.amount.toString().contains(query)
            }
            matchesDate && matchesType && matchesCat && matchesQuery
        }
    }.combine(selectedAccountFilter) { txList, accFilter ->
        if (accFilter == null) txList
        else txList.filter { it.sourceAccountId == accFilter || it.targetAccountId == accFilter }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Income, Expense, Cashflow calculations based on filtered transactions
    val totalIncome: StateFlow<Double> = filteredTransactions.combine(MutableStateFlow(0)) { txs, _ ->
        txs.filter { it.type == "INCOME" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalExpense: StateFlow<Double> = filteredTransactions.combine(MutableStateFlow(0)) { txs, _ ->
        txs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val netCashFlow: StateFlow<Double> = combine(totalIncome, totalExpense) { inc, exp ->
        inc - exp
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Total Savings from Savings Goals
    val totalSavings: StateFlow<Double> = savingsGoals.combine(MutableStateFlow(0)) { goals, _ ->
        goals.sumOf { it.savedAmount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Category Spend Breakdown
    val categorySpendBreakdown: StateFlow<List<CategorySpendItem>> = combine(
        filteredTransactions,
        categories
    ) { txs, cats ->
        val expenseTxs = txs.filter { it.type == "EXPENSE" }
        val totalExp = expenseTxs.sumOf { it.amount }
        if (totalExp <= 0.0) return@combine emptyList<CategorySpendItem>()

        val catMap = cats.associateBy { it.id }
        expenseTxs.groupBy { it.categoryId }
            .mapNotNull { (catId, items) ->
                val category = catId?.let { catMap[it] } ?: CategoryEntity(
                    id = 0,
                    name = "Uncategorized",
                    type = "EXPENSE",
                    iconName = "more_horiz",
                    colorHex = "#94A3B8"
                )
                val sum = items.sumOf { it.amount }
                val pct = (sum / totalExp).toFloat()
                CategorySpendItem(category, sum, pct)
            }
            .sortedByDescending { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Budget Usage List
    val budgetUsages: StateFlow<List<BudgetUsage>> = combine(
        currentBudgets,
        allTransactions,
        categories
    ) { budgets, txs, cats ->
        val now = Calendar.getInstance()
        val currentMonthIdx = now.get(Calendar.MONTH) + 1
        val currentYearVal = now.get(Calendar.YEAR)

        // Filter transactions for this month
        val thisMonthTxs = txs.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            c.get(Calendar.MONTH) + 1 == currentMonthIdx && c.get(Calendar.YEAR) == currentYearVal && it.type == "EXPENSE"
        }

        val catMap = cats.associateBy { it.id }

        budgets.map { b ->
            val spent = if (b.categoryId == null) {
                thisMonthTxs.sumOf { it.amount }
            } else {
                thisMonthTxs.filter { it.categoryId == b.categoryId }.sumOf { it.amount }
            }
            val catName = if (b.categoryId == null) "Overall Monthly Budget" else (catMap[b.categoryId]?.name ?: "Category")
            val pct = if (b.limitAmount > 0) (spent / b.limitAmount).toFloat() else 0f
            BudgetUsage(
                budget = b,
                categoryName = catName,
                spentAmount = spent,
                limitAmount = b.limitAmount,
                percentage = pct,
                isOverBudget = spent > b.limitAmount
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Month-to-month trend (last 6 months)
    val monthlyTrend: StateFlow<List<MonthTrendItem>> = allTransactions.combine(MutableStateFlow(0)) { txs, _ ->
        val cal = Calendar.getInstance()
        val list = mutableListOf<MonthTrendItem>()
        val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

        for (i in 5 downTo 0) {
            val targetCal = Calendar.getInstance().apply {
                add(Calendar.MONTH, -i)
            }
            val m = targetCal.get(Calendar.MONTH)
            val y = targetCal.get(Calendar.YEAR)

            val monthTxs = txs.filter {
                val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                c.get(Calendar.MONTH) == m && c.get(Calendar.YEAR) == y
            }

            val inc = monthTxs.filter { it.type == "INCOME" }.sumOf { it.amount }
            val exp = monthTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
            list.add(MonthTrendItem("${monthNames[m]}", inc, exp))
        }
        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Daily spending trend for current selected range
    val dailySpendTrend: StateFlow<List<DayTrendItem>> = filteredTransactions.combine(MutableStateFlow(0)) { txs, _ ->
        val expenseTxs = txs.filter { it.type == "EXPENSE" }
        val dayMap = mutableMapOf<String, Double>()
        val cal = Calendar.getInstance()

        // Group by day of month or date
        for (tx in expenseTxs) {
            cal.timeInMillis = tx.timestamp
            val day = "${cal.get(Calendar.DAY_OF_MONTH)}"
            dayMap[day] = (dayMap[day] ?: 0.0) + tx.amount
        }

        dayMap.entries.map { DayTrendItem(it.key, it.value) }.sortedBy { it.dayLabel.toIntOrNull() ?: 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Upcoming reminders (Debts due soon + Active Recurring within 7 days)
    val upcomingBills: StateFlow<List<RecurringTransactionEntity>> = recurringList.combine(MutableStateFlow(0)) { list, _ ->
        val sevenDaysAhead = System.currentTimeMillis() + 7L * 24 * 3600 * 1000
        list.filter { it.isActive && it.nextExecutionDate <= sevenDaysAhead }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Widget specific metrics
    val cashBalance: StateFlow<Double> = accounts.combine(MutableStateFlow(0)) { accs, _ ->
        accs.filter { it.type == "CASH" }.sumOf { it.balance }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val bankBalance: StateFlow<Double> = accounts.combine(MutableStateFlow(0)) { accs, _ ->
        accs.filter { it.type == "BANK" || it.type == "SAVINGS" }.sumOf { it.balance }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val creditCardOutstanding: StateFlow<Double> = accounts.combine(MutableStateFlow(0)) { accs, _ ->
        accs.filter { it.type == "CREDIT_CARD" }.sumOf { it.balance.coerceAtLeast(0.0) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val averageDailySpend: StateFlow<Double> = combine(filteredTransactions, selectedDateFilter) { txs, filter ->
        val exp = txs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val days = when (filter) {
            DateFilter.TODAY -> 1
            DateFilter.THIS_WEEK -> 7
            DateFilter.THIS_MONTH -> Calendar.getInstance().get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            DateFilter.THIS_YEAR -> Calendar.getInstance().get(Calendar.DAY_OF_YEAR).coerceAtLeast(1)
            DateFilter.ALL_TIME -> 30
        }
        exp / days
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val weeklySpendTrend: StateFlow<List<DayTrendItem>> = allTransactions.combine(MutableStateFlow(0)) { txs, _ ->
        val cal = Calendar.getInstance()
        val dayNames = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val daySums = DoubleArray(7) { 0.0 }
        val sevenDaysAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000

        txs.filter { it.type == "EXPENSE" && it.timestamp >= sevenDaysAgo }.forEach { tx ->
            cal.timeInMillis = tx.timestamp
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1
            if (dayOfWeek in 0..6) {
                daySums[dayOfWeek] += tx.amount
            }
        }
        (0..6).map { DayTrendItem(dayNames[it], daySums[it]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val financialHealthScore: StateFlow<Int> = combine(
        totalIncome,
        totalExpense,
        budgetUsages,
        debts
    ) { inc, exp, budgets, debtList ->
        var score = 50
        if (inc > 0) {
            val surplusRate = (inc - exp) / inc
            score += when {
                surplusRate >= 0.3 -> 30
                surplusRate >= 0.15 -> 20
                surplusRate >= 0.0 -> 10
                else -> -15
            }
        }
        if (budgets.isNotEmpty()) {
            val anyOver = budgets.any { it.isOverBudget }
            val allSafe = budgets.all { it.percentage <= 0.8f }
            if (allSafe) score += 15
            else if (anyOver) score -= 15
        }
        val overdue = debtList.any { it.status == "PENDING" && it.dueDate < System.currentTimeMillis() && it.isBorrowed }
        if (overdue) score -= 15 else if (debtList.isNotEmpty()) score += 5

        score.coerceIn(10, 100)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 75)



    private fun notifyWidgets() {
        SmartSpendWidgetUpdater.updateAllWidgets(getApplication())
    }

    // --- Actions ---

    fun addTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.addTransaction(tx)
            notifyWidgets()
        }
    }

    fun updateTransaction(oldTx: TransactionEntity, newTx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransaction(oldTx, newTx)
            notifyWidgets()
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
            notifyWidgets()
        }
    }

    fun duplicateTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            val duplicate = tx.copy(
                id = 0,
                timestamp = System.currentTimeMillis(),
                notes = if (tx.notes.isBlank()) "Duplicate" else "${tx.notes} (Copy)"
            )
            repository.addTransaction(duplicate)
            notifyWidgets()
        }
    }

    fun addAccount(name: String, type: String, startingBalance: Double, last4: String, colorHex: String) {
        viewModelScope.launch {
            val account = AccountEntity(
                name = name,
                type = type,
                balance = startingBalance,
                initialBalance = startingBalance,
                accountNumberLast4 = last4,
                colorHex = colorHex
            )
            val accId = repository.addAccount(account)

            // If starting balance is positive, log initial balance as Income transaction so total calculation aligns perfectly
            if (startingBalance > 0.0) {
                val initCategory = categories.value.firstOrNull { it.type == "INCOME" }
                repository.addTransaction(
                    TransactionEntity(
                        amount = startingBalance,
                        type = "INCOME",
                        sourceAccountId = accId,
                        categoryId = initCategory?.id,
                        paymentMethod = "OPENING_BALANCE",
                        timestamp = System.currentTimeMillis(),
                        notes = "Initial Opening Balance for $name"
                    )
                )
            }
            notifyWidgets()
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.deleteAccount(account)
            notifyWidgets()
        }
    }

    fun addCategory(name: String, type: String, iconName: String, colorHex: String) {
        viewModelScope.launch {
            repository.addCategory(
                CategoryEntity(
                    name = name,
                    type = type,
                    iconName = iconName,
                    colorHex = colorHex,
                    isCustom = true
                )
            )
            notifyWidgets()
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            notifyWidgets()
        }
    }

    fun addBudget(categoryId: Long?, limitAmount: Double, period: String) {
        viewModelScope.launch {
            val now = Calendar.getInstance()
            repository.addBudget(
                BudgetEntity(
                    categoryId = categoryId,
                    limitAmount = limitAmount,
                    period = period,
                    month = now.get(Calendar.MONTH) + 1,
                    year = now.get(Calendar.YEAR)
                )
            )
            notifyWidgets()
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repository.deleteBudget(budget)
            notifyWidgets()
        }
    }

    fun addSavingsGoal(name: String, targetAmount: Double, targetDate: Long, colorHex: String) {
        viewModelScope.launch {
            repository.addSavingsGoal(
                SavingsGoalEntity(
                    name = name,
                    targetAmount = targetAmount,
                    targetDate = targetDate,
                    colorHex = colorHex
                )
            )
            notifyWidgets()
        }
    }

    fun addSavingsContribution(goalId: Long, amount: Double, notes: String) {
        viewModelScope.launch {
            repository.addContribution(
                GoalContributionEntity(
                    goalId = goalId,
                    amount = amount,
                    notes = notes
                )
            )
            notifyWidgets()
        }
    }

    fun deleteSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goal)
            notifyWidgets()
        }
    }

    fun addDebt(personName: String, amount: Double, isBorrowed: Boolean, dueDate: Long, notes: String) {
        viewModelScope.launch {
            repository.addDebt(
                DebtEntity(
                    personName = personName,
                    amount = amount,
                    isBorrowed = isBorrowed,
                    dueDate = dueDate,
                    notes = notes
                )
            )
        }
    }

    fun recordDebtRepayment(debtId: Long, paymentAmount: Double) {
        viewModelScope.launch {
            repository.recordDebtRepayment(debtId, paymentAmount)
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch {
            repository.deleteDebt(debt)
        }
    }

    fun addRecurring(
        title: String,
        amount: Double,
        type: String,
        accountId: Long,
        categoryId: Long,
        frequency: String,
        nextDate: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addRecurring(
                RecurringTransactionEntity(
                    title = title,
                    amount = amount,
                    type = type,
                    accountId = accountId,
                    categoryId = categoryId,
                    frequency = frequency,
                    nextExecutionDate = nextDate,
                    notes = notes
                )
            )
        }
    }

    fun executeRecurring(recurring: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.executeRecurringTransaction(recurring)
        }
    }

    fun deleteRecurring(recurring: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.deleteRecurring(recurring)
        }
    }

    fun exportTransactionsCsv(context: Context) {
        viewModelScope.launch {
            val csv = repository.exportTransactionsToCsv(
                allTransactions.value,
                accounts.value,
                categories.value
            )
            try {
                val file = File(context.cacheDir, "smartspend_transactions_${System.currentTimeMillis()}.csv")
                FileOutputStream(file).use { it.write(csv.toByteArray()) }

                val uri: Uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "SmartSpend Transactions Export")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share Transactions CSV"))
            } catch (e: Exception) {
                Toast.makeText(context, "Export prepared (${allTransactions.value.size} transactions)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            repository.ensureDefaultCategories()
            notifyWidgets()
        }
    }

    private fun getDateRange(filter: DateFilter): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis

        return when (filter) {
            DateFilter.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                start to now
            }
            DateFilter.THIS_WEEK -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                start to now
            }
            DateFilter.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                start to now
            }
            DateFilter.THIS_YEAR -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                start to now
            }
            DateFilter.ALL_TIME -> {
                0L to Long.MAX_VALUE
            }
        }
    }
}
