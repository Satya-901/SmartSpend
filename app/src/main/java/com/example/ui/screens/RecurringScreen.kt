package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RecurringTransactionEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceFormatters
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.viewmodel.SmartSpendViewModel

@Composable
fun RecurringScreen(
    viewModel: SmartSpendViewModel,
    onAddRecurring: () -> Unit
) {
    val recurringList by viewModel.recurringList.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var activeDeleteRecurring by remember { mutableStateOf<RecurringTransactionEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recurring_screen")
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
                    text = "Recurring & Bills",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Automate and track subscription bills",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onAddRecurring,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_recurring_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Bill")
            }
        }

        if (recurringList.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.EventRepeat,
                title = "No Recurring Bills Scheduled",
                message = "Add recurring subscriptions like Rent, Netflix, Insurance, or Salary to stay ahead of upcoming expenses.",
                actionLabel = "Schedule Recurring Bill",
                onAction = onAddRecurring,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(recurringList, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().testTag("recurring_item_${item.id}")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${item.frequency.lowercase().replaceFirstChar { it.uppercase() }} • Next due: ${FinanceFormatters.formatDate(item.nextExecutionDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = FinanceFormatters.formatCurrency(item.amount, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (item.type == "INCOME") IncomeGreen else ExpenseRed
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.notes.isNotBlank()) {
                                    Text(
                                        text = item.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }

                                Row {
                                    Button(
                                        onClick = { viewModel.executeRecurring(item) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("pay_recurring_btn_${item.id}")
                                    ) {
                                        Text("Record as Paid")
                                    }
                                    IconButton(onClick = { activeDeleteRecurring = item }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeDeleteRecurring?.let { item ->
        AlertDialog(
            onDismissRequest = { activeDeleteRecurring = null },
            title = { Text("Delete Recurring Bill?") },
            text = { Text("Are you sure you want to stop tracking '${item.title}'?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteRecurring(item)
                        activeDeleteRecurring = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDeleteRecurring = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
