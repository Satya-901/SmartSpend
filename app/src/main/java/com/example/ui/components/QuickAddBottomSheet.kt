package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AccountEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.TransactionEntity
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.TransferBlue
import com.example.ui.viewmodel.SmartSpendViewModel
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

enum class QuickAddTab(val label: String) {
    TRANSACTION("Transaction"),
    ACCOUNT("Account"),
    BUDGET("Budget"),
    GOAL("Goal"),
    DEBT("Debt"),
    RECURRING("Bill")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddBottomSheet(
    viewModel: SmartSpendViewModel,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    initialTab: QuickAddTab = QuickAddTab.TRANSACTION,
    initialTxType: String = "EXPENSE",
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Mode Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                edgePadding = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickAddTab.values().forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label, fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            when (selectedTab) {
                QuickAddTab.TRANSACTION -> AddTransactionForm(viewModel, accounts, categories, initialTxType, onDismiss)
                QuickAddTab.ACCOUNT -> AddAccountForm(viewModel, onDismiss)
                QuickAddTab.BUDGET -> AddBudgetForm(viewModel, categories, onDismiss)
                QuickAddTab.GOAL -> AddGoalForm(viewModel, onDismiss)
                QuickAddTab.DEBT -> AddDebtForm(viewModel, onDismiss)
                QuickAddTab.RECURRING -> AddRecurringForm(viewModel, accounts, categories, onDismiss)
            }
        }
    }
}

@Composable
fun AddTransactionForm(
    viewModel: SmartSpendViewModel,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    initialTxType: String = "EXPENSE",
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    var amountText by remember { mutableStateOf("") }
    var txType by remember(initialTxType) { mutableStateOf(initialTxType) } // EXPENSE, INCOME, TRANSFER
    var selectedSourceAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var selectedTargetAccountId by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: 0L) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var subCategory by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("UPI") }
    var notes by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var receiptUriString by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Android Photo Picker launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val targetFile = File(context.filesDir, "receipt_${System.currentTimeMillis()}.jpg")
                FileOutputStream(targetFile).use { out ->
                    inputStream?.copyTo(out)
                }
                receiptUriString = Uri.fromFile(targetFile).toString()
            } catch (e: Exception) {
                receiptUriString = uri.toString()
            }
        }
    }

    // Auto select first category of appropriate type
    val availableCategories = categories.filter { it.type == txType }
    LaunchedEffect(txType, availableCategories) {
        if (txType != "TRANSFER" && (selectedCategoryId == null || availableCategories.none { it.id == selectedCategoryId })) {
            selectedCategoryId = availableCategories.firstOrNull()?.id
        }
    }

    if (accounts.isEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "No Account Found",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Please create at least one Account (e.g., Cash or Bank) from the 'Account' tab before logging transactions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Type Selector Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val types = listOf("EXPENSE" to "Expense", "INCOME" to "Income", "TRANSFER" to "Transfer")
            types.forEach { (typeVal, label) ->
                val isSelected = txType == typeVal
                val color = when (typeVal) {
                    "EXPENSE" -> ExpenseRed
                    "INCOME" -> IncomeGreen
                    else -> TransferBlue
                }
                Button(
                    onClick = { txType = typeVal },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSelected) color else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f).testTag("tx_type_$typeVal")
                ) {
                    Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }

        // Amount Input
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (${viewModel.currencySymbol.collectAsState().value})") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("amount_input"),
            shape = RoundedCornerShape(12.dp)
        )

        // Account Selection
        Text("Account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(accounts) { acc ->
                val isSelected = selectedSourceAccountId == acc.id
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedSourceAccountId = acc.id },
                    label = { Text("${acc.name} (${FinanceFormatters.formatShortCurrency(acc.balance, viewModel.currencySymbol.collectAsState().value)})") },
                    leadingIcon = {
                        Box(modifier = Modifier.size(10.dp).background(parseColorHex(acc.colorHex), CircleShape))
                    },
                    modifier = Modifier.testTag("acc_chip_${acc.id}")
                )
            }
        }

        // Transfer target account
        if (txType == "TRANSFER") {
            Text("Transfer To (Destination Account)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val eligibleTargets = accounts.filter { it.id != selectedSourceAccountId }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(eligibleTargets) { acc ->
                    val isSelected = selectedTargetAccountId == acc.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedTargetAccountId = acc.id },
                        label = { Text(acc.name) },
                        leadingIcon = {
                            Box(modifier = Modifier.size(10.dp).background(parseColorHex(acc.colorHex), CircleShape))
                        }
                    )
                }
            }
        }

        // Category selection (for Income and Expense)
        if (txType != "TRANSFER") {
            Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableCategories) { cat ->
                    val isSelected = selectedCategoryId == cat.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.name) },
                        leadingIcon = {
                            Icon(
                                imageVector = getCategoryIcon(cat.iconName),
                                contentDescription = null,
                                tint = parseColorHex(cat.colorHex),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("cat_chip_${cat.name.lowercase().replace(" ", "_")}")
                    )
                }
            }

            OutlinedTextField(
                value = subCategory,
                onValueChange = { subCategory = it },
                label = { Text("Subcategory (Optional)") },
                placeholder = { Text("e.g., Grocery, Dinner, Client A") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Payment Method
        Text("Payment Method", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val methods = listOf("UPI", "Debit Card", "Credit Card", "Cash", "Net Banking")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(methods) { method ->
                FilterChip(
                    selected = paymentMethod == method,
                    onClick = { paymentMethod = method },
                    label = { Text(method) }
                )
            }
        }

        // Notes and Tags
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Description / Notes") },
            placeholder = { Text("What was this for?") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = tags,
            onValueChange = { tags = it },
            label = { Text("Tags (comma-separated)") },
            placeholder = { Text("e.g., vacation, tax, team") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        // Receipt Attachment
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("attach_receipt_button")
            ) {
                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (receiptUriString == null) "Attach Bill / Receipt" else "Change Receipt")
            }

            if (receiptUriString != null) {
                Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp))) {
                    AsyncImage(
                        model = receiptUriString,
                        contentDescription = "Receipt Attachment",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        // Submit Button
        Button(
            onClick = {
                val amt = amountText.toDoubleOrNull()
                if (amt == null || amt <= 0) {
                    errorMessage = "Please enter a valid amount greater than 0"
                    return@Button
                }
                if (selectedSourceAccountId == 0L) {
                    errorMessage = "Please select an account"
                    return@Button
                }
                if (txType == "TRANSFER" && selectedTargetAccountId == selectedSourceAccountId) {
                    errorMessage = "Transfer destination must be different from source"
                    return@Button
                }

                val transaction = TransactionEntity(
                    amount = amt,
                    type = txType,
                    sourceAccountId = selectedSourceAccountId,
                    targetAccountId = if (txType == "TRANSFER") selectedTargetAccountId else null,
                    categoryId = if (txType != "TRANSFER") selectedCategoryId else null,
                    subCategory = subCategory.trim(),
                    paymentMethod = paymentMethod,
                    timestamp = System.currentTimeMillis(),
                    notes = notes.trim(),
                    tags = tags.trim(),
                    receiptUri = receiptUriString
                )
                viewModel.addTransaction(transaction)
                onComplete()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_transaction_button")
        ) {
            Text("Save Transaction", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun AddAccountForm(
    viewModel: SmartSpendViewModel,
    onComplete: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("BANK") }
    var balanceText by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf("#059669") }
    var error by remember { mutableStateOf<String?>(null) }

    val accountTypes = listOf("BANK" to "Bank Account", "CASH" to "Cash Wallet", "UPI" to "UPI Account", "CREDIT_CARD" to "Credit Card", "SAVINGS" to "Savings", "WALLET" to "Other Wallet")
    val colors = listOf("#059669", "#3B82F6", "#8B5CF6", "#F59E0B", "#EF4444", "#EC4899", "#14B8A6")

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Create Financial Account", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Account Name") },
            placeholder = { Text("e.g., HDFC Bank, Daily Cash, GooglePay") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("account_name_input"),
            shape = RoundedCornerShape(12.dp)
        )

        Text("Account Type", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(accountTypes) { (tVal, label) ->
                FilterChip(
                    selected = type == tVal,
                    onClick = { type = tVal },
                    label = { Text(label) }
                )
            }
        }

        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it },
            label = { Text("Opening Balance (${viewModel.currencySymbol.collectAsState().value})") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("account_balance_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = last4,
            onValueChange = { if (it.length <= 4) last4 = it },
            label = { Text("Last 4 digits (Optional)") },
            placeholder = { Text("1234") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Text("Card Accent Color", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            colors.forEach { cHex ->
                val c = parseColorHex(cHex)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(c)
                        .clickable { selectedColor = cHex }
                        .then(
                            if (selectedColor == cHex) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier
                        )
                )
            }
        }

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                if (name.isBlank()) {
                    error = "Account name cannot be empty"
                    return@Button
                }
                val bal = balanceText.toDoubleOrNull() ?: 0.0
                viewModel.addAccount(
                    name = name.trim(),
                    type = type,
                    startingBalance = bal,
                    last4 = last4.trim(),
                    colorHex = selectedColor
                )
                onComplete()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_account_button")
        ) {
            Text("Add Account", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AddBudgetForm(
    viewModel: SmartSpendViewModel,
    categories: List<CategoryEntity>,
    onComplete: () -> Unit
) {
    var limitText by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) } // null = overall monthly
    var period by remember { mutableStateOf("MONTHLY") }
    var error by remember { mutableStateOf<String?>(null) }

    val expenseCategories = categories.filter { it.type == "EXPENSE" }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Set Budget Limit", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

        OutlinedTextField(
            value = limitText,
            onValueChange = { limitText = it },
            label = { Text("Budget Limit (${viewModel.currencySymbol.collectAsState().value})") },
            placeholder = { Text("e.g., 20000") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("budget_limit_input"),
            shape = RoundedCornerShape(12.dp)
        )

        Text("Budget Scope", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedCategoryId == null,
                onClick = { selectedCategoryId = null },
                label = { Text("Overall Total Monthly") }
            )
        }

        Text("Or Select Specific Category", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(expenseCategories) { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { selectedCategoryId = cat.id },
                    label = { Text(cat.name) },
                    leadingIcon = {
                        Icon(getCategoryIcon(cat.iconName), contentDescription = null, tint = parseColorHex(cat.colorHex), modifier = Modifier.size(16.dp))
                    }
                )
            }
        }

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                val limit = limitText.toDoubleOrNull()
                if (limit == null || limit <= 0) {
                    error = "Please enter a valid budget limit"
                    return@Button
                }
                viewModel.addBudget(
                    categoryId = selectedCategoryId,
                    limitAmount = limit,
                    period = period
                )
                onComplete()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_budget_button")
        ) {
            Text("Set Budget", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AddGoalForm(
    viewModel: SmartSpendViewModel,
    onComplete: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetAmountText by remember { mutableStateOf("") }
    var daysTarget by remember { mutableStateOf("180") } // default ~6 months
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Create Savings Goal", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Goal Name") },
            placeholder = { Text("e.g., Emergency Fund, New Laptop, Vacation") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("goal_name_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = targetAmountText,
            onValueChange = { targetAmountText = it },
            label = { Text("Target Amount (${viewModel.currencySymbol.collectAsState().value})") },
            placeholder = { Text("e.g., 50000") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("goal_amount_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = daysTarget,
            onValueChange = { daysTarget = it },
            label = { Text("Target Timeline (Days from today)") },
            placeholder = { Text("e.g., 90, 180, 365") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                if (name.isBlank()) {
                    error = "Goal name cannot be empty"
                    return@Button
                }
                val target = targetAmountText.toDoubleOrNull()
                if (target == null || target <= 0) {
                    error = "Please enter a valid target amount"
                    return@Button
                }
                val days = daysTarget.toLongOrNull() ?: 180L
                val targetDate = System.currentTimeMillis() + days * 24 * 3600 * 1000

                viewModel.addSavingsGoal(
                    name = name.trim(),
                    targetAmount = target,
                    targetDate = targetDate,
                    colorHex = "#10B981"
                )
                onComplete()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_goal_button")
        ) {
            Text("Save Goal", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AddDebtForm(
    viewModel: SmartSpendViewModel,
    onComplete: () -> Unit
) {
    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var isBorrowed by remember { mutableStateOf(false) } // false = Lent by me, true = Borrowed by me
    var daysUntilDue by remember { mutableStateOf("30") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Track Debt or Lending", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(
                selected = !isBorrowed,
                onClick = { isBorrowed = false },
                label = { Text("I Lent Money (+)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = isBorrowed,
                onClick = { isBorrowed = true },
                label = { Text("I Borrowed Money (-)") },
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = personName,
            onValueChange = { personName = it },
            label = { Text("Person Name") },
            placeholder = { Text("e.g., Alex, Priya, Landlord") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("debt_person_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (${viewModel.currencySymbol.collectAsState().value})") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("debt_amount_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = daysUntilDue,
            onValueChange = { daysUntilDue = it },
            label = { Text("Due In (Days)") },
            placeholder = { Text("30") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (Optional)") },
            placeholder = { Text("Purpose or terms") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                if (personName.isBlank()) {
                    error = "Please enter person's name"
                    return@Button
                }
                val amt = amountText.toDoubleOrNull()
                if (amt == null || amt <= 0) {
                    error = "Please enter a valid amount"
                    return@Button
                }
                val days = daysUntilDue.toLongOrNull() ?: 30L
                val dueDate = System.currentTimeMillis() + days * 24 * 3600 * 1000

                viewModel.addDebt(
                    personName = personName.trim(),
                    amount = amt,
                    isBorrowed = isBorrowed,
                    dueDate = dueDate,
                    notes = notes.trim()
                )
                onComplete()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_debt_button")
        ) {
            Text("Save Record", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AddRecurringForm(
    viewModel: SmartSpendViewModel,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    onComplete: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("MONTHLY") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull { it.type == "EXPENSE" }?.id ?: 0L) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val frequencies = listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly", "YEARLY" to "Yearly")

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Schedule Recurring Bill / Subscription", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Bill / Subscription Title") },
            placeholder = { Text("e.g., Netflix, Monthly Rent, Wi-Fi Bill") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("recurring_title_input"),
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (${viewModel.currencySymbol.collectAsState().value})") },
            placeholder = { Text("0.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("recurring_amount_input"),
            shape = RoundedCornerShape(12.dp)
        )

        Text("Recurrence Frequency", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            frequencies.forEach { (fVal, label) ->
                FilterChip(
                    selected = frequency == fVal,
                    onClick = { frequency = fVal },
                    label = { Text(label) }
                )
            }
        }

        if (error != null) {
            Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                if (title.isBlank()) {
                    error = "Title cannot be empty"
                    return@Button
                }
                val amt = amountText.toDoubleOrNull()
                if (amt == null || amt <= 0) {
                    error = "Please enter a valid amount"
                    return@Button
                }
                val nextDate = System.currentTimeMillis() + 30L * 24 * 3600 * 1000 // default next month

                viewModel.addRecurring(
                    title = title.trim(),
                    amount = amt,
                    type = "EXPENSE",
                    accountId = selectedAccountId,
                    categoryId = selectedCategoryId,
                    frequency = frequency,
                    nextDate = nextDate,
                    notes = notes.trim()
                )
                onComplete()
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_recurring_button")
        ) {
            Text("Set Recurring Bill", fontWeight = FontWeight.Bold)
        }
    }
}
