package com.example.presentation.navigation

import android.app.Application
import com.example.util.PinSecurityHelper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.repository.DataStorePreferencesRepository
import com.example.data.repository.FirebaseAiInsightsRepository
import com.example.data.repository.FirestoreBudgetRepository
import com.example.data.repository.FirestoreExpenseRepository
import com.example.data.repository.LocalTrialBudgetRepository
import com.example.data.repository.LocalTrialExpenseRepository
import com.example.data.repository.LocalTrialStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.Expense
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.usecase.ExpenseAnalyticsUseCase
import com.example.presentation.add_expense.AddExpenseSheet
import com.example.presentation.add_expense.AddExpenseViewModel
import com.example.presentation.auth.signOutUser
import com.example.presentation.budget.BudgetScreen
import com.example.presentation.budget.BudgetViewModel
import com.example.presentation.components.LanguageSwitcherChip
import com.example.presentation.components.UiState
import com.example.presentation.dashboard.DashboardScreen
import com.example.presentation.dashboard.DashboardViewModel
import com.example.presentation.expenses.ExpensesScreen
import com.example.presentation.expenses.ExpensesViewModel
import com.example.presentation.lock.LockScreen
import com.example.presentation.settings.SettingsScreen
import com.example.presentation.settings.SettingsViewModel
import com.example.presentation.statistics.StatisticsScreen
import com.example.presentation.statistics.StatisticsViewModel
import com.example.util.NotificationHelper
import com.example.widget.SpendWiseWidgetProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object DashboardRoute
@Serializable data object ExpensesRoute
@Serializable data object StatisticsRoute
@Serializable data object BudgetsRoute
@Serializable data object SettingsRoute

private data class TopNavItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Authenticated application shell handling type-safe Navigation Compose, adaptive NavigationBar/NavigationRail,
 * FAB + AddExpenseSheet, LockScreen gating, smart 80% budget alerts, and home widget sync.
 */
@Composable
fun SpendWiseAppShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    isGuestMode: Boolean,
    isArabic: Boolean,
    widthSizeClass: WindowWidthSizeClass,
    preferencesRepository: DataStorePreferencesRepository,
    onRequestGoogleSignIn: () -> Unit,
    onExitGuestMode: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val databaseId = remember(app) { app.getString(R.string.firestore_database_id) }
    val expenseRepo: ExpenseRepository = remember(isGuestMode, databaseId, app) {
        if (isGuestMode) {
            LocalTrialExpenseRepository(LocalTrialStore(app))
        } else {
            FirestoreExpenseRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }
    val budgetRepo: BudgetRepository = remember(isGuestMode, databaseId, app) {
        if (isGuestMode) {
            LocalTrialBudgetRepository(LocalTrialStore(app))
        } else {
            FirestoreBudgetRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }
    val insightsRepo = remember(preferencesRepository) {
        FirebaseAiInsightsRepository(preferencesRepository)
    }

    val refreshWidgetCallback = remember(app) {
        { SpendWiseWidgetProvider.refreshAll(app) }
    }

    val dashboardViewModel: DashboardViewModel = viewModel(
        key = "dash_$currentUserId",
        factory = viewModelFactory {
            initializer {
                DashboardViewModel(
                    expenseRepository = expenseRepo,
                    budgetRepository = budgetRepo,
                    preferencesRepository = preferencesRepository,
                    insightsRepository = insightsRepo,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val expensesViewModel: ExpensesViewModel = viewModel(
        key = "exp_$currentUserId",
        factory = viewModelFactory {
            initializer {
                ExpensesViewModel(
                    expenseRepository = expenseRepo,
                    preferencesRepository = preferencesRepository,
                    currentUserId = currentUserId,
                    onDataMutated = refreshWidgetCallback
                )
            }
        }
    )

    val addExpenseViewModel: AddExpenseViewModel = viewModel(
        key = "add_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AddExpenseViewModel(
                    expenseRepository = expenseRepo,
                    currentUserId = currentUserId,
                    onDataMutated = refreshWidgetCallback
                )
            }
        }
    )

    val statisticsViewModel: StatisticsViewModel = viewModel(
        key = "stats_$currentUserId",
        factory = viewModelFactory {
            initializer {
                StatisticsViewModel(
                    expenseRepository = expenseRepo,
                    preferencesRepository = preferencesRepository,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val budgetViewModel: BudgetViewModel = viewModel(
        key = "budget_$currentUserId",
        factory = viewModelFactory {
            initializer {
                BudgetViewModel(
                    expenseRepository = expenseRepo,
                    budgetRepository = budgetRepo,
                    preferencesRepository = preferencesRepository,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val settingsViewModel: SettingsViewModel = viewModel(
        key = "settings_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                SettingsViewModel(
                    expenseRepository = expenseRepo,
                    budgetRepository = budgetRepo,
                    preferencesRepository = preferencesRepository,
                    currentUserId = currentUserId,
                    onDataMutated = { SpendWiseWidgetProvider.refreshAll(application) }
                )
            }
        }
    )

    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val dashState by dashboardViewModel.uiState.collectAsStateWithLifecycle()

    // Sync today's total to the home screen widget & trigger 80% smart budget alert once per month
    LaunchedEffect(dashState, prefs.notificationsEnabled, prefs.lastBudgetAlertMonthKey) {
        val data = (dashState as? UiState.Success)?.data ?: return@LaunchedEffect
        val formattedToday = CurrencyCatalog.format(data.summary.todaySpent, data.preferences.currencyCode)
        preferencesRepository.updateWidgetTodayTotal(formattedToday, data.preferences.currencyCode)
        SpendWiseWidgetProvider.refreshAll(app)

        val currentMonthKey = ExpenseAnalyticsUseCase.monthKey()
        if (prefs.notificationsEnabled &&
            data.summary.isOver80Percent &&
            prefs.lastBudgetAlertMonthKey != currentMonthKey
        ) {
            NotificationHelper.showBudgetWarningNotification(
                context = app,
                percentUsed = (data.summary.budgetProgress * 100).toInt(),
                spentFormatted = CurrencyCatalog.format(
                    data.summary.totalSpentThisMonth,
                    data.preferences.currencyCode,
                    decimals = 0
                ),
                limitFormatted = CurrencyCatalog.format(
                    data.summary.totalBudgetThisMonth,
                    data.preferences.currencyCode,
                    decimals = 0
                )
            )
            preferencesRepository.updateLastBudgetAlertMonthKey(currentMonthKey)
        }
    }

    // Lock screen gate when PIN or Biometric lock is active
    val requiresLock = (prefs.pinLockEnabled && PinSecurityHelper.hasConfiguredPin(prefs.pinCode)) || prefs.biometricEnabled
    var unlockedThisSession by remember(currentUserId) { mutableStateOf(false) }

    if (requiresLock && !unlockedThisSession) {
        LockScreen(
            pinLockEnabled = prefs.pinLockEnabled,
            expectedPin = prefs.pinCode,
            biometricEnabled = prefs.biometricEnabled,
            onUnlocked = { unlockedThisSession = true }
        )
        return
    }

    var showAddSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }

    if (showAddSheet) {
        AddExpenseSheet(
            viewModel = addExpenseViewModel,
            defaultCurrency = prefs.currencyCode,
            initialExpense = editingExpense,
            isArabic = isArabic,
            onDismiss = {
                showAddSheet = false
                editingExpense = null
            }
        )
    }

    val navItems = remember {
        listOf(
            TopNavItem(DashboardRoute, R.string.nav_dashboard, Icons.Rounded.Home, Icons.Outlined.Home, "nav_dashboard"),
            TopNavItem(ExpensesRoute, R.string.nav_expenses, Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_expenses"),
            TopNavItem(StatisticsRoute, R.string.nav_statistics, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_statistics"),
            TopNavItem(BudgetsRoute, R.string.nav_budgets, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_budgets"),
            TopNavItem(SettingsRoute, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val isCompact = widthSizeClass == WindowWidthSizeClass.Compact

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExpense = null
                    showAddSheet = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.fab_add_expense)
                )
            }
        },
        bottomBar = {
            if (isCompact) {
                NavigationBar {
                    navItems.forEach { item ->
                        val selected = currentDest?.hasRoute(item.route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTo(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(item.labelRes),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isCompact) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Spacer(Modifier.weight(1f))
                    navItems.forEach { item ->
                        val selected = currentDest?.hasRoute(item.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.padding(vertical = 4.dp).testTag(item.testTag)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LanguageSwitcherChip(
                        isArabic = isArabic,
                        onToggle = { nextLanguage: AppLanguage ->
                            scope.launch {
                                preferencesRepository.updateLanguage(nextLanguage.code)
                            }
                        }
                    )
                }

                if (isGuestMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("trial_mode_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.trial_banner_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = onRequestGoogleSignIn,
                                modifier = Modifier.testTag("trial_banner_sign_in")
                            ) {
                                Text(
                                    text = stringResource(R.string.trial_banner_cta),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute
                    ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                viewModel = dashboardViewModel,
                                userDisplayName = userDisplayName,
                                isArabic = isArabic,
                                onAddExpenseClick = {
                                    editingExpense = null
                                    showAddSheet = true
                                },
                                onEditExpenseClick = { exp ->
                                    editingExpense = exp
                                    showAddSheet = true
                                },
                                onViewAllExpenses = { navigateTo(ExpensesRoute) },
                                onSetBudgetClick = { navigateTo(BudgetsRoute) }
                            )
                        }

                        composable<ExpensesRoute> {
                            ExpensesScreen(
                                viewModel = expensesViewModel,
                                isArabic = isArabic,
                                onEditExpense = { exp ->
                                    editingExpense = exp
                                    showAddSheet = true
                                },
                                onAddExpenseClick = {
                                    editingExpense = null
                                    showAddSheet = true
                                },
                                onShowUndoSnackbar = { msg, actionLabel, onUndo ->
                                    scope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = msg,
                                            actionLabel = actionLabel,
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            onUndo()
                                        }
                                    }
                                }
                            )
                        }

                        composable<StatisticsRoute> {
                            StatisticsScreen(
                                viewModel = statisticsViewModel,
                                isArabic = isArabic
                            )
                        }

                        composable<BudgetsRoute> {
                            BudgetScreen(
                                viewModel = budgetViewModel,
                                isArabic = isArabic
                            )
                        }

                        composable<SettingsRoute> {
                            val credentialManager = remember(context) { CredentialManager.create(context) }
                            SettingsScreen(
                                viewModel = settingsViewModel,
                                userEmail = userEmail,
                                userName = userDisplayName,
                                isGuestMode = isGuestMode,
                                isArabic = isArabic,
                                onSignOutClick = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                },
                                onGoogleSignInClick = onRequestGoogleSignIn,
                                onExitGuestClick = onExitGuestMode,
                                onLockNow = { unlockedThisSession = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
