package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceFormatters
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.SmartSpendViewModel

@Composable
fun DebtManagerScreen(
    viewModel: SmartSpendViewModel,
    onAddDebt: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Lent (+), 1 = Borrowed (-)
    val debts by viewModel.debts.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var activeRepaymentDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var activeDeleteDebt by remember { mutableStateOf<DebtEntity?>(null) }

    val lentList = remember(debts) { debts.filter { !it.isBorrowed } }
    val borrowedList = remember(debts) { debts.filter { it.isBorrowed } }

    val totalLent = lentList.sumOf { (it.amount - it.paidAmount).coerceAtLeast(0.0) }
    val totalBorrowed = borrowedList.sumOf { (it.amount - it.paidAmount).coerceAtLeast(0.0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("debt_manager_screen")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Debt & Lending",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Track money you owe or are owed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onAddDebt,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_debt_top_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        // Summary Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Total to Receive", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FinanceFormatters.formatCurrency(totalLent, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = IncomeGreen
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Total to Pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FinanceFormatters.formatCurrency(totalBorrowed, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ExpenseRed
                    )
                }
            }
        }

        // Tabs
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Money I Lent (${lentList.size})", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Money I Borrowed (${borrowedList.size})", fontWeight = FontWeight.Bold) }
            )
        }

        val displayList = if (selectedTab == 0) lentList else borrowedList

        if (displayList.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.Handshake,
                title = if (selectedTab == 0) "No Lent Records" else "No Borrowed Records",
                message = if (selectedTab == 0) "Log money you lend to friends or family to track repayments." else "Track personal loans or borrowed funds with due dates.",
                actionLabel = "Record Debt / Loan",
                onAction = onAddDebt,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayList, key = { it.id }) { debt ->
                    val remaining = (debt.amount - debt.paidAmount).coerceAtLeast(0.0)
                    val statusColor = when (debt.status) {
                        "SETTLED" -> IncomeGreen
                        "PARTIAL" -> WarningAmber
                        else -> ExpenseRed
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().testTag("debt_card_${debt.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = debt.personName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Due: ${FinanceFormatters.formatDate(debt.dueDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = debt.status,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Remaining Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = FinanceFormatters.formatCurrency(remaining, currencySymbol),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = if (debt.isBorrowed) ExpenseRed else IncomeGreen
                                    )
                                    Text(
                                        text = "Original: ${FinanceFormatters.formatShortCurrency(debt.amount, currencySymbol)} (Paid: ${FinanceFormatters.formatShortCurrency(debt.paidAmount, currencySymbol)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row {
                                    if (debt.status != "SETTLED") {
                                        Button(
                                            onClick = { activeRepaymentDebt = debt },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("record_repayment_btn_${debt.id}")
                                        ) {
                                            Text("Repay")
                                        }
                                    }
                                    IconButton(onClick = { activeDeleteDebt = debt }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }

                            if (debt.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(debt.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    // Repayment Dialog
    activeRepaymentDebt?.let { debt ->
        var payAmountText by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        val remaining = debt.amount - debt.paidAmount

        AlertDialog(
            onDismissRequest = { activeRepaymentDebt = null },
            title = { Text("Record Payment for ${debt.personName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Remaining balance: ${FinanceFormatters.formatCurrency(remaining, currencySymbol)}")
                    OutlinedTextField(
                        value = payAmountText,
                        onValueChange = { payAmountText = it },
                        label = { Text("Payment Amount ($currencySymbol)") },
                        placeholder = { Text(remaining.toString()) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("repayment_amount_input"),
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
                        val amt = payAmountText.toDoubleOrNull()
                        if (amt == null || amt <= 0) {
                            error = "Enter a valid amount"
                            return@Button
                        }
                        viewModel.recordDebtRepayment(debt.id, amt)
                        activeRepaymentDebt = null
                    },
                    modifier = Modifier.testTag("confirm_repayment_button")
                ) {
                    Text("Record Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeRepaymentDebt = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Debt Dialog
    activeDeleteDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { activeDeleteDebt = null },
            title = { Text("Delete Record?") },
            text = { Text("Are you sure you want to remove this record for '${debt.personName}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDebt(debt)
                        activeDeleteDebt = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDeleteDebt = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
