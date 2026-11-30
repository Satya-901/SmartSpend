package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.db.AppDatabase
import com.example.ui.components.FinanceFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

object SmartSpendWidgetUpdater {

    const val ACTION_ADD_EXPENSE = "com.example.smartspend.ADD_EXPENSE"
    const val ACTION_ADD_INCOME = "com.example.smartspend.ADD_INCOME"
    const val ACTION_ADD_TRANSFER = "com.example.smartspend.ADD_TRANSFER"
    const val ACTION_VIEW_TRANSACTIONS = "com.example.smartspend.VIEW_TRANSACTIONS"
    const val ACTION_VIEW_BUDGETS = "com.example.smartspend.VIEW_BUDGETS"
    const val ACTION_VIEW_ACCOUNTS = "com.example.smartspend.VIEW_ACCOUNTS"

    fun updateAllWidgets(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(context)
                val dao = db.financeDao()

                val accounts = dao.getAllAccounts().first()
                val transactions = dao.getAllTransactions().first()
                val categories = dao.getAllCategories().first()
                val goals = dao.getAllSavingsGoals().first()

                val now = Calendar.getInstance()
                val currentMonth = now.get(Calendar.MONTH) + 1
                val currentYear = now.get(Calendar.YEAR)
                val budgets = dao.getBudgetsForMonth(currentMonth, currentYear).first()

                val appWidgetManager = AppWidgetManager.getInstance(context)

                // 1. Update Financial Overview Widget
                updateOverviewWidget(context, appWidgetManager, accounts, transactions, goals)

                // 2. Update Balance Widget
                updateBalanceWidget(context, appWidgetManager, accounts)

                // 3. Update Expense Widget
                updateExpenseWidget(context, appWidgetManager, transactions)

                // 4. Update Budget Widget
                updateBudgetWidget(context, appWidgetManager, budgets, transactions)

                // 5. Update Recent Transactions Widget
                updateRecentTransactionsWidget(context, appWidgetManager, transactions, categories)

                // 6. Update Savings Goal Widget
                updateSavingsGoalWidget(context, appWidgetManager, goals)

                // 7. Update Quick Add Widget
                updateQuickAddWidget(context, appWidgetManager)

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun updateOverviewWidget(
        context: Context,
        manager: AppWidgetManager,
        accounts: List<com.example.data.model.AccountEntity>,
        transactions: List<com.example.data.model.TransactionEntity>,
        goals: List<com.example.data.model.SavingsGoalEntity>
    ) {
        val component = ComponentName(context, OverviewWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val totalBalance = accounts.sumOf { it.balance }
        val income = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
        val expense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val savings = goals.sumOf { it.savedAmount }

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_financial_overview)
            views.setTextViewText(R.id.tv_widget_total_balance, FinanceFormatters.formatCurrency(totalBalance, "₹"))
            views.setTextViewText(R.id.tv_widget_account_count, "${accounts.size} Accounts")
            views.setTextViewText(R.id.tv_widget_income, "+ ${FinanceFormatters.formatShortCurrency(income, "₹")}")
            views.setTextViewText(R.id.tv_widget_expenses, "- ${FinanceFormatters.formatShortCurrency(expense, "₹")}")
            views.setTextViewText(R.id.tv_widget_savings, FinanceFormatters.formatShortCurrency(savings, "₹"))

            // Click to open Accounts
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_VIEW_ACCOUNTS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(context, 101, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_overview_root, pendingIntent)

            manager.updateAppWidget(id, views)
        }
    }

    private fun updateBalanceWidget(
        context: Context,
        manager: AppWidgetManager,
        accounts: List<com.example.data.model.AccountEntity>
    ) {
        val component = ComponentName(context, BalanceWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val totalBalance = accounts.sumOf { it.balance }
        val cashBal = accounts.filter { it.type == "CASH" }.sumOf { it.balance }
        val bankBal = accounts.filter { it.type == "BANK" || it.type == "SAVINGS" }.sumOf { it.balance }

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_balance)
            views.setTextViewText(R.id.tv_widget_balance_total, FinanceFormatters.formatCurrency(totalBalance, "₹"))
            views.setTextViewText(R.id.tv_widget_balance_cash, FinanceFormatters.formatCurrency(cashBal, "₹"))
            views.setTextViewText(R.id.tv_widget_balance_bank, FinanceFormatters.formatCurrency(bankBal, "₹"))

            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_VIEW_ACCOUNTS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(context, 102, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_balance_root, pendingIntent)

            manager.updateAppWidget(id, views)
        }
    }

    private fun updateExpenseWidget(
        context: Context,
        manager: AppWidgetManager,
        transactions: List<com.example.data.model.TransactionEntity>
    ) {
        val component = ComponentName(context, ExpenseWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val cal = Calendar.getInstance()
        val now = cal.timeInMillis

        // Today
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startToday = cal.timeInMillis

        // Week
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        val startWeek = cal.timeInMillis

        // Month
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val startMonth = cal.timeInMillis

        val expenseTxs = transactions.filter { it.type == "EXPENSE" }
        val todayTotal = expenseTxs.filter { it.timestamp in startToday..now }.sumOf { it.amount }
        val weekTotal = expenseTxs.filter { it.timestamp in startWeek..now }.sumOf { it.amount }
        val monthTotal = expenseTxs.filter { it.timestamp in startMonth..now }.sumOf { it.amount }

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_expense)
            views.setTextViewText(R.id.tv_widget_expense_today, FinanceFormatters.formatCurrency(todayTotal, "₹"))
            views.setTextViewText(R.id.tv_widget_expense_week, FinanceFormatters.formatShortCurrency(weekTotal, "₹"))
            views.setTextViewText(R.id.tv_widget_expense_month, FinanceFormatters.formatShortCurrency(monthTotal, "₹"))

            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_VIEW_TRANSACTIONS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(context, 103, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_expense_root, pendingIntent)

            manager.updateAppWidget(id, views)
        }
    }

    private fun updateBudgetWidget(
        context: Context,
        manager: AppWidgetManager,
        budgets: List<com.example.data.model.BudgetEntity>,
        transactions: List<com.example.data.model.TransactionEntity>
    ) {
        val component = ComponentName(context, BudgetWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val now = Calendar.getInstance()
        val m = now.get(Calendar.MONTH) + 1
        val y = now.get(Calendar.YEAR)

        val thisMonthTxs = transactions.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            c.get(Calendar.MONTH) + 1 == m && c.get(Calendar.YEAR) == y && it.type == "EXPENSE"
        }

        val totalBudget = budgets.firstOrNull { it.categoryId == null }
        val limit = totalBudget?.limitAmount ?: 0.0
        val spent = thisMonthTxs.sumOf { it.amount }
        val remaining = (limit - spent).coerceAtLeast(0.0)
        val pct = if (limit > 0) ((spent / limit) * 100).toInt().coerceIn(0, 100) else 0

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_budget)
            views.setTextViewText(R.id.tv_widget_budget_pct, "$pct%")
            views.setProgressBar(R.id.pb_widget_budget, 100, pct, false)
            views.setTextViewText(R.id.tv_widget_budget_spent, FinanceFormatters.formatShortCurrency(spent, "₹"))
            views.setTextViewText(R.id.tv_widget_budget_remaining, FinanceFormatters.formatShortCurrency(remaining, "₹"))
            views.setTextViewText(R.id.tv_widget_budget_limit, FinanceFormatters.formatShortCurrency(limit, "₹"))

            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_VIEW_BUDGETS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(context, 104, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_budget_root, pendingIntent)

            manager.updateAppWidget(id, views)
        }
    }

    private fun updateRecentTransactionsWidget(
        context: Context,
        manager: AppWidgetManager,
        transactions: List<com.example.data.model.TransactionEntity>,
        categories: List<com.example.data.model.CategoryEntity>
    ) {
        val component = ComponentName(context, RecentTransactionsWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val catMap = categories.associateBy { it.id }
        val recentList = transactions.take(3)

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_recent_transactions)

            if (recentList.isEmpty()) {
                views.setViewVisibility(R.id.ll_widget_tx1, View.VISIBLE)
                views.setTextViewText(R.id.tv_widget_tx1_title, "No transactions yet")
                views.setTextViewText(R.id.tv_widget_tx1_date, "Tap to record your first spend")
                views.setTextViewText(R.id.tv_widget_tx1_amount, "₹ 0.00")
                views.setViewVisibility(R.id.ll_widget_tx2, View.GONE)
                views.setViewVisibility(R.id.ll_widget_tx3, View.GONE)
            } else {
                // Item 1
                views.setViewVisibility(R.id.ll_widget_tx1, View.VISIBLE)
                val tx1 = recentList[0]
                val cat1 = catMap[tx1.categoryId]
                views.setTextViewText(R.id.tv_widget_tx1_title, cat1?.name ?: if (tx1.notes.isNotBlank()) tx1.notes else "Transaction")
                views.setTextViewText(R.id.tv_widget_tx1_date, FinanceFormatters.formatDate(tx1.timestamp))
                views.setTextViewText(
                    R.id.tv_widget_tx1_amount,
                    if (tx1.type == "INCOME") "+ ${FinanceFormatters.formatCurrency(tx1.amount, "₹")}" else "- ${FinanceFormatters.formatCurrency(tx1.amount, "₹")}"
                )
                views.setTextColor(R.id.tv_widget_tx1_amount, if (tx1.type == "INCOME") 0xFF10B981.toInt() else 0xFFEF4444.toInt())

                // Item 2
                if (recentList.size > 1) {
                    views.setViewVisibility(R.id.ll_widget_tx2, View.VISIBLE)
                    val tx2 = recentList[1]
                    val cat2 = catMap[tx2.categoryId]
                    views.setTextViewText(R.id.tv_widget_tx2_title, cat2?.name ?: if (tx2.notes.isNotBlank()) tx2.notes else "Transaction")
                    views.setTextViewText(R.id.tv_widget_tx2_date, FinanceFormatters.formatDate(tx2.timestamp))
                    views.setTextViewText(
                        R.id.tv_widget_tx2_amount,
                        if (tx2.type == "INCOME") "+ ${FinanceFormatters.formatCurrency(tx2.amount, "₹")}" else "- ${FinanceFormatters.formatCurrency(tx2.amount, "₹")}"
                    )
                    views.setTextColor(R.id.tv_widget_tx2_amount, if (tx2.type == "INCOME") 0xFF10B981.toInt() else 0xFFEF4444.toInt())
                } else {
                    views.setViewVisibility(R.id.ll_widget_tx2, View.GONE)
                }

                // Item 3
                if (recentList.size > 2) {
                    views.setViewVisibility(R.id.ll_widget_tx3, View.VISIBLE)
                    val tx3 = recentList[2]
                    val cat3 = catMap[tx3.categoryId]
                    views.setTextViewText(R.id.tv_widget_tx3_title, cat3?.name ?: if (tx3.notes.isNotBlank()) tx3.notes else "Transaction")
                    views.setTextViewText(R.id.tv_widget_tx3_date, FinanceFormatters.formatDate(tx3.timestamp))
                    views.setTextViewText(
                        R.id.tv_widget_tx3_amount,
                        if (tx3.type == "INCOME") "+ ${FinanceFormatters.formatCurrency(tx3.amount, "₹")}" else "- ${FinanceFormatters.formatCurrency(tx3.amount, "₹")}"
                    )
                    views.setTextColor(R.id.tv_widget_tx3_amount, if (tx3.type == "INCOME") 0xFF10B981.toInt() else 0xFFEF4444.toInt())
                } else {
                    views.setViewVisibility(R.id.ll_widget_tx3, View.GONE)
                }
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_VIEW_TRANSACTIONS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(context, 105, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_tx_root, pendingIntent)

            manager.updateAppWidget(id, views)
        }
    }

    private fun updateSavingsGoalWidget(
        context: Context,
        manager: AppWidgetManager,
        goals: List<com.example.data.model.SavingsGoalEntity>
    ) {
        val component = ComponentName(context, SavingsGoalWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        val goal = goals.firstOrNull()

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_savings_goal)

            if (goal != null) {
                val pct = if (goal.targetAmount > 0) ((goal.savedAmount / goal.targetAmount) * 100).toInt().coerceIn(0, 100) else 0
                views.setTextViewText(R.id.tv_widget_goal_name, goal.name)
                views.setTextViewText(R.id.tv_widget_goal_pct, "$pct%")
                views.setProgressBar(R.id.pb_widget_goal, 100, pct, false)
                views.setTextViewText(R.id.tv_widget_goal_saved, FinanceFormatters.formatCurrency(goal.savedAmount, "₹"))
                views.setTextViewText(R.id.tv_widget_goal_target, FinanceFormatters.formatCurrency(goal.targetAmount, "₹"))
            } else {
                views.setTextViewText(R.id.tv_widget_goal_name, "No Savings Goal")
                views.setTextViewText(R.id.tv_widget_goal_pct, "0%")
                views.setProgressBar(R.id.pb_widget_goal, 100, 0, false)
                views.setTextViewText(R.id.tv_widget_goal_saved, "₹ 0.00")
                views.setTextViewText(R.id.tv_widget_goal_target, "₹ 0.00")
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_VIEW_BUDGETS
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(context, 106, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_goal_root, pendingIntent)

            manager.updateAppWidget(id, views)
        }
    }

    private fun updateQuickAddWidget(
        context: Context,
        manager: AppWidgetManager
    ) {
        val component = ComponentName(context, QuickAddWidgetProvider::class.java)
        val widgetIds = manager.getAppWidgetIds(component)
        if (widgetIds.isEmpty()) return

        for (id in widgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_add)

            // Add Expense button
            val expenseIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_ADD_EXPENSE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val expensePending = PendingIntent.getActivity(context, 201, expenseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.btn_widget_add_expense, expensePending)

            // Add Income button
            val incomeIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_ADD_INCOME
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val incomePending = PendingIntent.getActivity(context, 202, incomeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.btn_widget_add_income, incomePending)

            // Add Transfer button
            val transferIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_ADD_TRANSFER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val transferPending = PendingIntent.getActivity(context, 203, transferIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.btn_widget_add_transfer, transferPending)

            manager.updateAppWidget(id, views)
        }
    }
}
