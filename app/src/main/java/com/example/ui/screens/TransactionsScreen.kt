package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.model.AccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.TransactionEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceFormatters
import com.example.ui.components.getCategoryIcon
import com.example.ui.components.parseColorHex
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferBlue
import com.example.ui.viewmodel.SmartSpendViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: SmartSpendViewModel,
    onQuickAdd: () -> Unit,
    initialSelectedTx: TransactionEntity? = null
) {
    val context = LocalContext.current
    val accounts by viewModel.accounts.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val transactions by viewModel.filteredTransactions.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedType by viewModel.selectedTypeFilter.collectAsState()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsState()
    val selectedAccount by viewModel.selectedAccountFilter.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var activeDialogTx by remember { mutableStateOf(initialSelectedTx) }

    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("transactions_screen")
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Transactions",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${transactions.size} records found",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { viewModel.exportTransactionsCsv(context) },
                    modifier = Modifier.testTag("export_csv_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = "Export CSV", tint = MaterialTheme.colorScheme.primary)
                }
                FilledTonalButton(
                    onClick = onQuickAdd,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_transaction_top_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.searchQuery.value = it },
            placeholder = { Text("Search by description, tag, or amount...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.searchQuery.value = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("transaction_search_input")
        )

        // Type Filter Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val types = listOf("ALL" to "All Types", "EXPENSE" to "Expenses", "INCOME" to "Income", "TRANSFER" to "Transfers")
            items(types) { (typeKey, label) ->
                FilterChip(
                    selected = selectedType == typeKey,
                    onClick = { viewModel.selectedTypeFilter.value = typeKey },
                    label = { Text(label) },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("filter_type_$typeKey")
                )
            }
        }

        // Account Filter Chips (if accounts exist)
        if (accounts.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedAccount == null,
                        onClick = { viewModel.selectedAccountFilter.value = null },
                        label = { Text("All Accounts") }
                    )
                }
                items(accounts) { acc ->
                    FilterChip(
                        selected = selectedAccount == acc.id,
                        onClick = {
                            viewModel.selectedAccountFilter.value = if (selectedAccount == acc.id) null else acc.id
                        },
                        label = { Text(acc.name) },
                        leadingIcon = {
                            Box(modifier = Modifier.size(8.dp).background(parseColorHex(acc.colorHex), CircleShape))
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Transaction List or Empty State
        if (transactions.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.ReceiptLong,
                title = "No Transactions Found",
                message = if (searchQuery.isNotEmpty()) "No transactions match your search filter." else "No transactions have been recorded yet.",
                actionLabel = "Add Transaction",
                onAction = onQuickAdd,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(transactions, key = { it.id }) { tx ->
                    val category = categoryMap[tx.categoryId]
                    val sourceAcc = accountMap[tx.sourceAccountId]
                    val targetAcc = tx.targetAccountId?.let { accountMap[it] }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeDialogTx = tx }
                            .testTag("tx_item_${tx.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Icon Badge
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (tx.type) {
                                            "INCOME" -> IncomeGreen.copy(alpha = 0.15f)
                                            "EXPENSE" -> ExpenseRed.copy(alpha = 0.15f)
                                            else -> TransferBlue.copy(alpha = 0.15f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (tx.type == "TRANSFER") Icons.Default.SwapHoriz else getCategoryIcon(category?.iconName ?: "category"),
                                    contentDescription = null,
                                    tint = when (tx.type) {
                                        "INCOME" -> IncomeGreen
                                        "EXPENSE" -> ExpenseRed
                                        else -> TransferBlue
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            // Details
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = when (tx.type) {
                                            "TRANSFER" -> "Transfer to ${targetAcc?.name ?: "Account"}"
                                            else -> category?.name ?: if (tx.notes.isNotBlank()) tx.notes else "Transaction"
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    if (tx.receiptUri != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            Icons.Default.AttachFile,
                                            contentDescription = "Receipt attached",
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (tx.subCategory.isNotBlank()) {
                                    Text(
                                        text = tx.subCategory,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${sourceAcc?.name ?: "Account"} • ${tx.paymentMethod} • ${FinanceFormatters.formatDateTime(tx.timestamp)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (tx.notes.isNotBlank() && tx.type != "TRANSFER") {
                                    Text(
                                        text = tx.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Amount
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = when (tx.type) {
                                        "INCOME" -> "+ ${FinanceFormatters.formatCurrency(tx.amount, currencySymbol)}"
                                        "EXPENSE" -> "- ${FinanceFormatters.formatCurrency(tx.amount, currencySymbol)}"
                                        else -> FinanceFormatters.formatCurrency(tx.amount, currencySymbol)
                                    },
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                    color = when (tx.type) {
                                        "INCOME" -> IncomeGreen
                                        "EXPENSE" -> ExpenseRed
                                        else -> TransferBlue
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Transaction Details Dialog
    activeDialogTx?.let { tx ->
        val category = categoryMap[tx.categoryId]
        val sourceAcc = accountMap[tx.sourceAccountId]
        val targetAcc = tx.targetAccountId?.let { accountMap[it] }

        var showDeleteConfirm by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { activeDialogTx = null },
            title = {
                Text(
                    text = when (tx.type) {
                        "INCOME" -> "Income Details"
                        "EXPENSE" -> "Expense Details"
                        else -> "Transfer Details"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = FinanceFormatters.formatCurrency(tx.amount, currencySymbol),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = when (tx.type) {
                            "INCOME" -> IncomeGreen
                            "EXPENSE" -> ExpenseRed
                            else -> TransferBlue
                        }
                    )

                    HorizontalDivider()

                    DetailRow("Date & Time", FinanceFormatters.formatDateTime(tx.timestamp))
                    DetailRow("Account", sourceAcc?.name ?: "Unknown")
                    if (tx.targetAccountId != null) {
                        DetailRow("Target Account", targetAcc?.name ?: "Unknown")
                    }
                    if (category != null) {
                        DetailRow("Category", category.name)
                    }
                    if (tx.subCategory.isNotBlank()) {
                        DetailRow("Subcategory", tx.subCategory)
                    }
                    DetailRow("Payment Method", tx.paymentMethod)
                    if (tx.notes.isNotBlank()) {
                        DetailRow("Notes", tx.notes)
                    }
                    if (tx.tags.isNotBlank()) {
                        DetailRow("Tags", tx.tags)
                    }

                    // Receipt Preview
                    if (tx.receiptUri != null) {
                        Text("Receipt / Bill Attachment", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            AsyncImage(
                                model = tx.receiptUri,
                                contentDescription = "Receipt Attachment",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.duplicateTransaction(tx)
                    activeDialogTx = null
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Duplicate")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                    TextButton(onClick = { activeDialogTx = null }) {
                        Text("Close")
                    }
                }
            }
        )

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete Transaction?") },
                text = { Text("This will permanently remove this transaction and revert its effect on your account balance.") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteTransaction(tx)
                            showDeleteConfirm = false
                            activeDialogTx = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
    }
}
