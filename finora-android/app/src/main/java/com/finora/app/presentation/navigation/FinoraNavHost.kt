package com.finora.app.presentation.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.finora.app.presentation.screens.accounts.AccountsScreen
import com.finora.app.presentation.screens.analytics.AnalyticsScreen
import com.finora.app.presentation.screens.budgets.BudgetsScreen
import com.finora.app.presentation.screens.budgets.BudgetsViewModel
import com.finora.app.presentation.screens.categories.CategoriesScreen
import com.finora.app.presentation.screens.dashboard.DashboardScreen
import com.finora.app.presentation.screens.dashboard.DashboardViewModel
import com.finora.app.presentation.screens.profile.ProfileScreen
import com.finora.app.presentation.screens.reports.ReportsScreen
import com.finora.app.presentation.screens.reports.ReportsViewModel
import com.finora.app.presentation.screens.savings.SavingsGoalsScreen
import com.finora.app.presentation.screens.settings.SettingsScreen
import com.finora.app.presentation.screens.transactions.AddTransactionScreen
import com.finora.app.presentation.screens.transactions.AddTransactionViewModel
import com.finora.app.presentation.screens.transactions.TransactionDetailScreen
import com.finora.app.presentation.screens.transactions.TransactionsScreen
import com.finora.app.presentation.screens.transactions.TransactionsViewModel
import com.finora.app.presentation.screens.transfers.TransferScreen
import com.finora.app.presentation.screens.transfers.TransferViewModel
import com.finora.app.presentation.theme.FinoraSecondary

private const val KEY_NEEDS_REFRESH = "finora_needs_refresh"

private fun markBackStackRefresh(navController: NavController) {
    val routes = listOf(
        FinoraRoutes.HOME,
        FinoraRoutes.TRANSACTIONS,
        FinoraRoutes.BUDGETS,
        FinoraRoutes.REPORTS,
        FinoraRoutes.ADD_TRANSACTION,
        FinoraRoutes.TRANSFER
    )
    routes.forEach { route ->
        runCatching {
            navController.getBackStackEntry(route).savedStateHandle[KEY_NEEDS_REFRESH] = true
        }
    }
}

@Composable
fun FinoraNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = bottomNavDestinations.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavDestinations.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = {
                                Text(
                                    text = dest.label,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showBottomBar) {
                FloatingActionButton(
                    onClick = { navController.navigate(FinoraRoutes.ADD_TRANSACTION) },
                    containerColor = FinoraSecondary
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Tambah Transaksi"
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = FinoraRoutes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(FinoraRoutes.HOME) { entry ->
                val dashboardViewModel: DashboardViewModel = hiltViewModel()
                val needsRefresh by entry.savedStateHandle
                    .getStateFlow(KEY_NEEDS_REFRESH, false)
                    .collectAsStateWithLifecycle()

                LaunchedEffect(needsRefresh) {
                    if (needsRefresh) {
                        dashboardViewModel.refresh()
                        entry.savedStateHandle[KEY_NEEDS_REFRESH] = false
                    }
                }

                DashboardScreen(
                    onOpenAccounts = { navController.navigate(FinoraRoutes.ACCOUNTS) },
                    onOpenTransfer = { navController.navigate(FinoraRoutes.TRANSFER) },
                    onOpenBudgets = { navController.navigate(FinoraRoutes.BUDGETS) },
                    onOpenSavings = { navController.navigate(FinoraRoutes.SAVINGS_GOALS) },
                    onOpenTransactions = { navController.navigate(FinoraRoutes.TRANSACTIONS) },
                    onOpenTransactionDetail = { id ->
                        navController.navigate(FinoraRoutes.transactionDetail(id))
                    },
                    viewModel = dashboardViewModel
                )
            }
            composable(FinoraRoutes.TRANSACTIONS) { entry ->
                val transactionsViewModel: TransactionsViewModel = hiltViewModel()
                val needsRefresh by entry.savedStateHandle
                    .getStateFlow(KEY_NEEDS_REFRESH, false)
                    .collectAsStateWithLifecycle()

                LaunchedEffect(needsRefresh) {
                    if (needsRefresh) {
                        transactionsViewModel.refresh()
                        entry.savedStateHandle[KEY_NEEDS_REFRESH] = false
                    }
                }

                TransactionsScreen(
                    onOpenTransactionDetail = { id ->
                        navController.navigate(FinoraRoutes.transactionDetail(id))
                    },
                    viewModel = transactionsViewModel
                )
            }
            composable(FinoraRoutes.BUDGETS) { entry ->
                val budgetsViewModel: BudgetsViewModel = hiltViewModel()
                val needsRefresh by entry.savedStateHandle
                    .getStateFlow(KEY_NEEDS_REFRESH, false)
                    .collectAsStateWithLifecycle()

                LaunchedEffect(needsRefresh) {
                    if (needsRefresh) {
                        budgetsViewModel.refresh()
                        entry.savedStateHandle[KEY_NEEDS_REFRESH] = false
                    }
                }

                BudgetsScreen(viewModel = budgetsViewModel)
            }
            composable(FinoraRoutes.REPORTS) { entry ->
                val reportsViewModel: ReportsViewModel = hiltViewModel()
                val needsRefresh by entry.savedStateHandle
                    .getStateFlow(KEY_NEEDS_REFRESH, false)
                    .collectAsStateWithLifecycle()

                LaunchedEffect(needsRefresh) {
                    if (needsRefresh) {
                        reportsViewModel.refresh()
                        entry.savedStateHandle[KEY_NEEDS_REFRESH] = false
                    }
                }

                ReportsScreen(viewModel = reportsViewModel)
            }
            composable(FinoraRoutes.PROFILE) {
                ProfileScreen(
                    onNavigateAccounts = { navController.navigate(FinoraRoutes.ACCOUNTS) },
                    onNavigateTransfer = { navController.navigate(FinoraRoutes.TRANSFER) },
                    onNavigateCategories = { navController.navigate(FinoraRoutes.CATEGORIES) },
                    onNavigateSavings = { navController.navigate(FinoraRoutes.SAVINGS_GOALS) },
                    onNavigateAnalytics = { navController.navigate(FinoraRoutes.ANALYTICS) },
                    onNavigateSettings = { navController.navigate(FinoraRoutes.SETTINGS) }
                )
            }
            composable(FinoraRoutes.ADD_TRANSACTION) { entry ->
                val addTxViewModel: AddTransactionViewModel = hiltViewModel()
                val needsRefresh by entry.savedStateHandle
                    .getStateFlow(KEY_NEEDS_REFRESH, false)
                    .collectAsStateWithLifecycle()

                LaunchedEffect(needsRefresh) {
                    if (needsRefresh) {
                        addTxViewModel.reloadMetadata()
                        entry.savedStateHandle[KEY_NEEDS_REFRESH] = false
                    }
                }

                AddTransactionScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateCreateAccount = { navController.navigate(FinoraRoutes.ACCOUNTS) },
                    onNavigateManageCategories = { navController.navigate(FinoraRoutes.CATEGORIES) },
                    onTransactionSaved = {
                        markBackStackRefresh(navController)
                        navController.popBackStack()
                    },
                    viewModel = addTxViewModel
                )
            }
            composable(
                route = FinoraRoutes.TRANSACTION_DETAIL,
                arguments = listOf(navArgument("transactionId") { type = NavType.StringType })
            ) {
                TransactionDetailScreen(
                    onBack = { navController.popBackStack() },
                    onTransactionChanged = { markBackStackRefresh(navController) }
                )
            }
            composable(FinoraRoutes.ACCOUNTS) {
                AccountsScreen(
                    onBack = { navController.popBackStack() },
                    onAccountChanged = { markBackStackRefresh(navController) }
                )
            }
            composable(FinoraRoutes.TRANSFER) { entry ->
                val transferViewModel: TransferViewModel = hiltViewModel()
                val needsRefresh by entry.savedStateHandle
                    .getStateFlow(KEY_NEEDS_REFRESH, false)
                    .collectAsStateWithLifecycle()

                LaunchedEffect(needsRefresh) {
                    if (needsRefresh) {
                        transferViewModel.reloadAccounts()
                        entry.savedStateHandle[KEY_NEEDS_REFRESH] = false
                    }
                }

                TransferScreen(
                    onBack = { navController.popBackStack() },
                    onNavigateCreateAccount = { navController.navigate(FinoraRoutes.ACCOUNTS) },
                    onTransferSuccess = {
                        markBackStackRefresh(navController)
                        navController.popBackStack()
                    },
                    viewModel = transferViewModel
                )
            }
            composable(FinoraRoutes.CATEGORIES) {
                CategoriesScreen(
                    onBack = {
                        markBackStackRefresh(navController)
                        navController.popBackStack()
                    }
                )
            }
            composable(FinoraRoutes.SAVINGS_GOALS) {
                SavingsGoalsScreen(
                    onBack = { navController.popBackStack() },
                    onGoalChanged = { markBackStackRefresh(navController) }
                )
            }
            composable(FinoraRoutes.ANALYTICS) {
                AnalyticsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenTransactionDetail = { id ->
                        navController.navigate(FinoraRoutes.transactionDetail(id))
                    }
                )
            }
            composable(FinoraRoutes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onDataChanged = { markBackStackRefresh(navController) }
                )
            }
        }
    }
}
