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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FinanceFormatters
import com.example.ui.components.getCategoryIcon
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferBlue
import com.example.ui.viewmodel.SmartSpendViewModel
import java.util.Calendar

@Composable
fun CalendarScreen(
    viewModel: SmartSpendViewModel,
    onSelectTransaction: (TransactionEntity) -> Unit
) {
    val allTransactions by viewModel.allTransactions.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()

    val categoryMap = remember(categories) { categories.associateBy { it.id } }

    var calYear by remember { mutableStateOf(Calendar.getInstance().get(Calendar.YEAR)) }
    var calMonth by remember { mutableStateOf(Calendar.getInstance().get(Calendar.MONTH)) }
    var selectedDay by remember { mutableStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) }

    val monthNames = arrayOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    // Compute transactions for current month
    val monthTransactions = remember(allTransactions, calYear, calMonth) {
        allTransactions.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            c.get(Calendar.YEAR) == calYear && c.get(Calendar.MONTH) == calMonth
        }
    }

    // Daily breakdown for selected day
    val selectedDayTransactions = remember(monthTransactions, selectedDay) {
        monthTransactions.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
            c.get(Calendar.DAY_OF_MONTH) == selectedDay
        }
    }

    val dayIncome = selectedDayTransactions.filter { it.type == "INCOME" }.sumOf { it.amount }
    val dayExpense = selectedDayTransactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }

    // Calendar grid calculations
    val calendarInstance = Calendar.getInstance().apply {
        set(Calendar.YEAR, calYear)
        set(Calendar.MONTH, calMonth)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val daysInMonth = calendarInstance.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOfWeek = calendarInstance.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sun, 1 = Mon ...

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calendar_screen")
    ) {
        // Month Navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${monthNames[calMonth]} $calYear",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Financial Calendar View",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row {
                IconButton(onClick = {
                    if (calMonth == 0) {
                        calMonth = 11
                        calYear--
                    } else {
                        calMonth--
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous Month")
                }
                IconButton(onClick = {
                    if (calMonth == 11) {
                        calMonth = 0
                        calYear++
                    } else {
                        calMonth++
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Month")
                }
            }
        }

        // Days of week header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            val dayHeaders = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
            dayHeaders.forEach {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Calendar Days Grid
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                val totalSlots = firstDayOfWeek + daysInMonth
                val totalRows = (totalSlots + 6) / 7

                for (row in 0 until totalRows) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        for (col in 0 until 7) {
                            val slot = row * 7 + col
                            val dayNumber = slot - firstDayOfWeek + 1

                            if (dayNumber in 1..daysInMonth) {
                                val isSelected = dayNumber == selectedDay
                                val dayTxs = monthTransactions.filter {
                                    val c = Calendar.getInstance().apply { timeInMillis = it.timestamp }
                                    c.get(Calendar.DAY_OF_MONTH) == dayNumber
                                }
                                val hasIncome = dayTxs.any { it.type == "INCOME" }
                                val hasExpense = dayTxs.any { it.type == "EXPENSE" }

                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                        .clickable { selectedDay = dayNumber },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$dayNumber",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        // Dots
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (hasIncome) {
                                                Box(modifier = Modifier.size(4.dp).background(if (isSelected) Color.White else IncomeGreen, CircleShape))
                                            }
                                            if (hasExpense) {
                                                Box(modifier = Modifier.size(4.dp).background(if (isSelected) Color.White else ExpenseRed, CircleShape))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(38.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Selected Day Summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$selectedDay ${monthNames[calMonth]} Transactions",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Net: ${FinanceFormatters.formatCurrency(dayIncome - dayExpense, currencySymbol)}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = if (dayIncome >= dayExpense) IncomeGreen else ExpenseRed
            )
        }

        // Selected Day Transactions List
        if (selectedDayTransactions.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.EventNote,
                title = "No Transactions on this Day",
                message = "Zero transactions logged on $selectedDay ${monthNames[calMonth]} $calYear.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(selectedDayTransactions) { tx ->
                    val category = categoryMap[tx.categoryId]

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTransaction(tx) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (tx.type == "TRANSFER") Icons.Default.SwapHoriz else getCategoryIcon(category?.iconName ?: "category"),
                                contentDescription = null,
                                tint = when (tx.type) {
                                    "INCOME" -> IncomeGreen
                                    "EXPENSE" -> ExpenseRed
                                    else -> TransferBlue
                                },
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    category?.name ?: if (tx.notes.isNotBlank()) tx.notes else "Transaction",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    FinanceFormatters.formatTime(tx.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = when (tx.type) {
                                    "INCOME" -> "+ ${FinanceFormatters.formatCurrency(tx.amount, currencySymbol)}"
                                    "EXPENSE" -> "- ${FinanceFormatters.formatCurrency(tx.amount, currencySymbol)}"
                                    else -> FinanceFormatters.formatCurrency(tx.amount, currencySymbol)
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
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
