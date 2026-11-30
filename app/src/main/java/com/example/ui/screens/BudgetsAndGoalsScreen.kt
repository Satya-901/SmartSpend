package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BudgetEntity
import com.example.data.model.SavingsGoalEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceFormatters
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.BudgetUsage
import com.example.ui.viewmodel.SmartSpendViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsAndGoalsScreen(
    viewModel: SmartSpendViewModel,
    onAddBudget: () -> Unit,
    onAddGoal: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Budgets, 1 = Goals
    val budgetUsages by viewModel.budgetUsages.collectAsState()
    val savingsGoals by viewModel.savingsGoals.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var activeContributionGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var activeDeleteBudget by remember { mutableStateOf<BudgetEntity?>(null) }
    var activeDeleteGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("budgets_and_goals_screen")
    ) {
        // Screen Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Budgets & Goals",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Track limits and savings milestones",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { if (selectedTab == 0) onAddBudget() else onAddGoal() },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_budget_or_goal_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (selectedTab == 0) "New Budget" else "New Goal")
            }
        }

        // Sub Navigation Tabs
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Monthly Budgets (${budgetUsages.size})", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("tab_budgets")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Savings Goals (${savingsGoals.size})", fontWeight = FontWeight.Bold) },
                modifier = Modifier.testTag("tab_goals")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
            // Budgets List
            if (budgetUsages.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.PieChart,
                    title = "No Budgets Set",
                    message = "Set spending limits for this month or specific categories to prevent overspending.",
                    actionLabel = "Create Budget",
                    onAction = onAddBudget,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(budgetUsages, key = { it.budget.id }) { usage ->
                        val progressColor = when {
                            usage.percentage >= 1.0f -> ExpenseRed
                            usage.percentage >= 0.75f -> WarningAmber
                            else -> IncomeGreen
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth().testTag("budget_card_${usage.budget.id}")
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = usage.categoryName,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${usage.budget.period.lowercase().replaceFirstChar { it.uppercase() }} Budget",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(onClick = { activeDeleteBudget = usage.budget }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Progress Bar
                                LinearProgressIndicator(
                                    progress = { usage.percentage.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp)),
                                    color = progressColor,
                                    trackColor = MaterialTheme.colorScheme.surface
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = FinanceFormatters.formatCurrency(usage.spentAmount, currencySymbol),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = progressColor
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        val remaining = (usage.limitAmount - usage.spentAmount).coerceAtLeast(0.0)
                                        Text(
                                            text = FinanceFormatters.formatCurrency(remaining, currencySymbol),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (usage.isOverBudget) ExpenseRed else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                if (usage.isOverBudget) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Over budget by ${FinanceFormatters.formatCurrency(usage.spentAmount - usage.limitAmount, currencySymbol)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ExpenseRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Savings Goals List
            if (savingsGoals.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Savings,
                    title = "No Savings Goals Yet",
                    message = "Set a target for an emergency fund, travel, or vehicle to watch your savings grow.",
                    actionLabel = "Create Savings Goal",
                    onAction = onAddGoal,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(savingsGoals, key = { it.id }) { goal ->
                        val pct = if (goal.targetAmount > 0) (goal.savedAmount / goal.targetAmount).toFloat() else 0f
                        val isComplete = goal.savedAmount >= goal.targetAmount

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth().testTag("goal_card_${goal.id}")
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = goal.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Target Date: ${FinanceFormatters.formatDate(goal.targetDate)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(onClick = { activeDeleteGoal = goal }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                LinearProgressIndicator(
                                    progress = { pct.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp)),
                                    color = if (isComplete) IncomeGreen else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surface
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${(pct * 100).toInt()}% saved",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isComplete) IncomeGreen else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${FinanceFormatters.formatShortCurrency(goal.savedAmount, currencySymbol)} of ${FinanceFormatters.formatCurrency(goal.targetAmount, currencySymbol)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Button(
                                        onClick = { activeContributionGoal = goal },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("add_contribution_btn_${goal.id}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Contribute")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Contribution Dialog
    activeContributionGoal?.let { goal ->
        var amountText by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { activeContributionGoal = null },
            title = { Text("Add Contribution to ${goal.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Contribution Amount ($currencySymbol)") },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contribution_amount_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (Optional)") },
                        placeholder = { Text("e.g., Monthly bonus deposit") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull()
                        if (amt == null || amt <= 0) {
                            error = "Enter a valid amount"
                            return@Button
                        }
                        viewModel.addSavingsContribution(goal.id, amt, notes.trim())
                        activeContributionGoal = null
                    },
                    modifier = Modifier.testTag("confirm_contribution_button")
                ) {
                    Text("Add Contribution")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeContributionGoal = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Budget Confirmation
    activeDeleteBudget?.let { budget ->
        AlertDialog(
            onDismissRequest = { activeDeleteBudget = null },
            title = { Text("Delete Budget?") },
            text = { Text("Are you sure you want to remove this budget?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteBudget(budget)
                        activeDeleteBudget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDeleteBudget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Goal Confirmation
    activeDeleteGoal?.let { goal ->
        AlertDialog(
            onDismissRequest = { activeDeleteGoal = null },
            title = { Text("Delete Savings Goal?") },
            text = { Text("Are you sure you want to delete '${goal.name}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteSavingsGoal(goal)
                        activeDeleteGoal = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDeleteGoal = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
