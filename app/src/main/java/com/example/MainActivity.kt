package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.TransactionEntity
import com.example.ui.components.QuickAddBottomSheet
import com.example.ui.components.QuickAddTab
import com.example.ui.screens.*
import com.example.ui.theme.SmartSpendTheme
import com.example.ui.viewmodel.SmartSpendViewModel
import com.example.widget.SmartSpendWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow

enum class AppScreen(val title: String) {
    DASHBOARD("Dashboard"),
    TRANSACTIONS("Transactions"),
    BUDGETS("Budgets & Goals"),
    ACCOUNTS("Accounts & Wallets"),
    ANALYTICS("Analytics"),
    DEBTS("Debt Manager"),
    CALENDAR("Calendar"),
    RECURRING("Recurring Bills"),
    SETTINGS("Settings & Hub")
}

class MainActivity : ComponentActivity() {
    private val pendingIntentFlow = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingIntentFlow.value = intent
        SmartSpendWidgetUpdater.updateAllWidgets(applicationContext)

        setContent {
            val viewModel: SmartSpendViewModel = viewModel()
            val darkModeOverride by viewModel.darkModeOverride.collectAsState()
            val useDarkTheme = darkModeOverride ?: isSystemInDarkTheme()
            val currentIntent by pendingIntentFlow.collectAsState()

            SmartSpendTheme(darkTheme = useDarkTheme) {
                SmartSpendApp(
                    viewModel = viewModel,
                    activeIntent = currentIntent,
                    onIntentHandled = { pendingIntentFlow.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentFlow.value = intent
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartSpendApp(
    viewModel: SmartSpendViewModel,
    activeIntent: Intent? = null,
    onIntentHandled: () -> Unit = {}
) {
    var currentScreen by remember { mutableStateOf(AppScreen.DASHBOARD) }
    var screenStack by remember { mutableStateOf(listOf(AppScreen.DASHBOARD)) }

    var showQuickAddSheet by remember { mutableStateOf(false) }
    var quickAddTab by remember { mutableStateOf(QuickAddTab.TRANSACTION) }
    var quickAddTxType by remember { mutableStateOf("EXPENSE") }
    var selectedTxForDetails by remember { mutableStateOf<TransactionEntity?>(null) }

    LaunchedEffect(activeIntent) {
        val intent = activeIntent ?: return@LaunchedEffect
        when (intent.action) {
            SmartSpendWidgetUpdater.ACTION_ADD_EXPENSE -> {
                quickAddTab = QuickAddTab.TRANSACTION
                quickAddTxType = "EXPENSE"
                showQuickAddSheet = true
            }
            SmartSpendWidgetUpdater.ACTION_ADD_INCOME -> {
                quickAddTab = QuickAddTab.TRANSACTION
                quickAddTxType = "INCOME"
                showQuickAddSheet = true
            }
            SmartSpendWidgetUpdater.ACTION_ADD_TRANSFER -> {
                quickAddTab = QuickAddTab.TRANSACTION
                quickAddTxType = "TRANSFER"
                showQuickAddSheet = true
            }
            SmartSpendWidgetUpdater.ACTION_VIEW_TRANSACTIONS -> {
                currentScreen = AppScreen.TRANSACTIONS
                screenStack = listOf(AppScreen.DASHBOARD, AppScreen.TRANSACTIONS)
            }
            SmartSpendWidgetUpdater.ACTION_VIEW_BUDGETS -> {
                currentScreen = AppScreen.BUDGETS
                screenStack = listOf(AppScreen.DASHBOARD, AppScreen.BUDGETS)
            }
            SmartSpendWidgetUpdater.ACTION_VIEW_ACCOUNTS -> {
                currentScreen = AppScreen.ACCOUNTS
                screenStack = listOf(AppScreen.DASHBOARD, AppScreen.ACCOUNTS)
            }
        }
        onIntentHandled()
    }

    val accounts by viewModel.accounts.collectAsState()
    val categories by viewModel.categories.collectAsState()

    fun navigateTo(screen: AppScreen) {
        if (screen != currentScreen) {
            screenStack = screenStack + screen
            currentScreen = screen
        }
    }

    fun navigateBack() {
        if (screenStack.size > 1) {
            val updated = screenStack.dropLast(1)
            screenStack = updated
            currentScreen = updated.last()
        } else {
            currentScreen = AppScreen.DASHBOARD
        }
    }

    // Intercept hardware and gesture back navigation
    BackHandler(enabled = currentScreen != AppScreen.DASHBOARD) {
        navigateBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (currentScreen != AppScreen.DASHBOARD && currentScreen != AppScreen.TRANSACTIONS && currentScreen != AppScreen.BUDGETS && currentScreen != AppScreen.SETTINGS) {
                TopAppBar(
                    title = { Text(currentScreen.title) },
                    navigationIcon = {
                        IconButton(onClick = { navigateBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("main_bottom_nav"),
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationBarItem(
                    selected = currentScreen == AppScreen.DASHBOARD,
                    onClick = {
                        currentScreen = AppScreen.DASHBOARD
                        screenStack = listOf(AppScreen.DASHBOARD)
                    },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("nav_home")
                )

                NavigationBarItem(
                    selected = currentScreen == AppScreen.TRANSACTIONS,
                    onClick = {
                        currentScreen = AppScreen.TRANSACTIONS
                        screenStack = listOf(AppScreen.DASHBOARD, AppScreen.TRANSACTIONS)
                    },
                    icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Transactions") },
                    label = { Text("Records") },
                    modifier = Modifier.testTag("nav_records")
                )

                // Quick Add Center Button
                NavigationBarItem(
                    selected = false,
                    onClick = {
                        quickAddTab = QuickAddTab.TRANSACTION
                        showQuickAddSheet = true
                    },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Quick Add", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    },
                    label = { Text("Add") },
                    modifier = Modifier.testTag("nav_quick_add")
                )

                NavigationBarItem(
                    selected = currentScreen == AppScreen.BUDGETS,
                    onClick = {
                        currentScreen = AppScreen.BUDGETS
                        screenStack = listOf(AppScreen.DASHBOARD, AppScreen.BUDGETS)
                    },
                    icon = { Icon(Icons.Default.PieChart, contentDescription = "Budgets") },
                    label = { Text("Budgets") },
                    modifier = Modifier.testTag("nav_budgets")
                )

                NavigationBarItem(
                    selected = currentScreen == AppScreen.SETTINGS,
                    onClick = {
                        currentScreen = AppScreen.SETTINGS
                        screenStack = listOf(AppScreen.DASHBOARD, AppScreen.SETTINGS)
                    },
                    icon = { Icon(Icons.Default.Tune, contentDescription = "Settings Hub") },
                    label = { Text("Hub") },
                    modifier = Modifier.testTag("nav_hub")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                AppScreen.DASHBOARD -> DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToTransactions = { navigateTo(AppScreen.TRANSACTIONS) },
                    onNavigateToBudgets = { navigateTo(AppScreen.BUDGETS) },
                    onNavigateToAccounts = { navigateTo(AppScreen.ACCOUNTS) },
                    onNavigateToDebts = { navigateTo(AppScreen.DEBTS) },
                    onNavigateToRecurring = { navigateTo(AppScreen.RECURRING) },
                    onNavigateToAnalytics = { navigateTo(AppScreen.ANALYTICS) },
                    onQuickAdd = {
                        quickAddTab = QuickAddTab.TRANSACTION
                        showQuickAddSheet = true
                    },
                    onSelectTransaction = { tx ->
                        selectedTxForDetails = tx
                        navigateTo(AppScreen.TRANSACTIONS)
                    }
                )

                AppScreen.TRANSACTIONS -> TransactionsScreen(
                    viewModel = viewModel,
                    onQuickAdd = {
                        quickAddTab = QuickAddTab.TRANSACTION
                        showQuickAddSheet = true
                    },
                    initialSelectedTx = selectedTxForDetails
                )

                AppScreen.BUDGETS -> BudgetsAndGoalsScreen(
                    viewModel = viewModel,
                    onAddBudget = {
                        quickAddTab = QuickAddTab.BUDGET
                        showQuickAddSheet = true
                    },
                    onAddGoal = {
                        quickAddTab = QuickAddTab.GOAL
                        showQuickAddSheet = true
                    }
                )

                AppScreen.ACCOUNTS -> AccountsScreen(
                    viewModel = viewModel,
                    onAddAccount = {
                        quickAddTab = QuickAddTab.ACCOUNT
                        showQuickAddSheet = true
                    },
                    onQuickTransfer = {
                        quickAddTab = QuickAddTab.TRANSACTION
                        showQuickAddSheet = true
                    },
                    onViewAccountTransactions = { accId ->
                        viewModel.selectedAccountFilter.value = accId
                        navigateTo(AppScreen.TRANSACTIONS)
                    }
                )

                AppScreen.ANALYTICS -> AnalyticsScreen(viewModel = viewModel)

                AppScreen.DEBTS -> DebtManagerScreen(
                    viewModel = viewModel,
                    onAddDebt = {
                        quickAddTab = QuickAddTab.DEBT
                        showQuickAddSheet = true
                    }
                )

                AppScreen.CALENDAR -> CalendarScreen(
                    viewModel = viewModel,
                    onSelectTransaction = { tx ->
                        selectedTxForDetails = tx
                        navigateTo(AppScreen.TRANSACTIONS)
                    }
                )

                AppScreen.RECURRING -> RecurringScreen(
                    viewModel = viewModel,
                    onAddRecurring = {
                        quickAddTab = QuickAddTab.RECURRING
                        showQuickAddSheet = true
                    }
                )

                AppScreen.SETTINGS -> SettingsScreen(
                    viewModel = viewModel,
                    onNavigateToAccounts = { navigateTo(AppScreen.ACCOUNTS) },
                    onNavigateToDebts = { navigateTo(AppScreen.DEBTS) },
                    onNavigateToRecurring = { navigateTo(AppScreen.RECURRING) },
                    onNavigateToCalendar = { navigateTo(AppScreen.CALENDAR) },
                    onNavigateToAnalytics = { navigateTo(AppScreen.ANALYTICS) }
                )
            }
        }
    }

    if (showQuickAddSheet) {
        QuickAddBottomSheet(
            viewModel = viewModel,
            accounts = accounts,
            categories = categories,
            initialTab = quickAddTab,
            initialTxType = quickAddTxType,
            onDismiss = { showQuickAddSheet = false }
        )
    }
}
