package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AccountEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceFormatters
import com.example.ui.components.parseColorHex
import com.example.ui.viewmodel.SmartSpendViewModel

@Composable
fun AccountsScreen(
    viewModel: SmartSpendViewModel,
    onAddAccount: () -> Unit,
    onQuickTransfer: () -> Unit,
    onViewAccountTransactions: (Long) -> Unit
) {
    val accounts by viewModel.accounts.collectAsState()
    val totalBalance by viewModel.totalAvailableBalance.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    var activeDeleteAccount by remember { mutableStateOf<AccountEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("accounts_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Accounts & Wallets",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Manage your financial accounts and cards",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onAddAccount,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_account_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add")
            }
        }

        // Net Worth Hero Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "TOTAL LIQUID BALANCE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = FinanceFormatters.formatCurrency(totalBalance, currencySymbol),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onQuickTransfer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("quick_transfer_btn")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Transfer Between Accounts")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (accounts.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.AccountBalance,
                title = "No Accounts Added",
                message = "Add your Bank Accounts, Cash Wallets, or UPI IDs to track accurate balances across your money.",
                actionLabel = "Add First Account",
                onAction = onAddAccount,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(accounts, key = { it.id }) { acc ->
                    val accColor = parseColorHex(acc.colorHex)

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onViewAccountTransactions(acc.id) }
                            .testTag("account_card_${acc.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(accColor.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (acc.type) {
                                        "CASH" -> Icons.Default.Payments
                                        "UPI" -> Icons.Default.PhoneAndroid
                                        "CREDIT_CARD" -> Icons.Default.CreditCard
                                        "SAVINGS" -> Icons.Default.Savings
                                        else -> Icons.Default.AccountBalance
                                    },
                                    contentDescription = null,
                                    tint = accColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${acc.type.replace("_", " ")}${if (acc.accountNumberLast4.isNotBlank()) " •••• ${acc.accountNumberLast4}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = FinanceFormatters.formatCurrency(acc.balance, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = { activeDeleteAccount = acc },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Account", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeDeleteAccount?.let { acc ->
        AlertDialog(
            onDismissRequest = { activeDeleteAccount = null },
            title = { Text("Delete Account?") },
            text = { Text("Are you sure you want to delete '${acc.name}'? Existing transactions associated with this account will remain.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount(acc)
                        activeDeleteAccount = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDeleteAccount = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
