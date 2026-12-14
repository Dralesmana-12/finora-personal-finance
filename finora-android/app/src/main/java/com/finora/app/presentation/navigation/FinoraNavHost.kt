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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.finora.app.presentation.screens.dashboard.DashboardScreen
import com.finora.app.presentation.screens.profile.ProfileScreen
import com.finora.app.presentation.screens.secondary.PhaseFoundationScreen
import com.finora.app.presentation.screens.secondary.SubScreenWithBackBar
import com.finora.app.presentation.theme.FinoraSecondary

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
                            label = { Text(dest.label) }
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
            composable(FinoraRoutes.HOME) {
                DashboardScreen(
                    onOpenAccounts = { navController.navigate(FinoraRoutes.ACCOUNTS) },
                    onOpenTransfer = { navController.navigate(FinoraRoutes.TRANSFER) },
                    onOpenBudgets = { navController.navigate(FinoraRoutes.BUDGETS) },
                    onOpenSavings = { navController.navigate(FinoraRoutes.SAVINGS_GOALS) },
                    onOpenTransactions = { navController.navigate(FinoraRoutes.TRANSACTIONS) },
                    onOpenTransactionDetail = { id ->
                        navController.navigate(FinoraRoutes.transactionDetail(id))
                    }
                )
            }
            composable(FinoraRoutes.TRANSACTIONS) {
                PhaseFoundationScreen(
                    title = "Riwayat Transaksi",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 3",
                    description = "Daftar transaksi berpaginasi, pencarian, filter tanggal, kategori, akun, dan jenis transaksi terhubung ke TransactionService.gs."
                )
            }
            composable(FinoraRoutes.BUDGETS) {
                PhaseFoundationScreen(
                    title = "Manajemen Anggaran",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 4",
                    description = "Pengaturan anggaran bulanan per kategori dengan indikator Normal (<75%), Warning (75-99%), dan Exceeded (>=100%)."
                )
            }
            composable(FinoraRoutes.REPORTS) {
                PhaseFoundationScreen(
                    title = "Laporan Keuangan",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 4",
                    description = "Laporan pemasukan, pengeluaran, arus kas, grafik Vico, serta ekspor CSV/Excel/PDF dan Android Share Sheet."
                )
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
            composable(FinoraRoutes.ADD_TRANSACTION) {
                SubScreenWithBackBar(
                    title = "Tambah Transaksi",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 3",
                    description = "Form input pemasukan dan pengeluaran (nominal integer Rupiah, kategori, akun, tanggal, deskripsi, foto bukti opsional).",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = FinoraRoutes.TRANSACTION_DETAIL,
                arguments = listOf(navArgument("transactionId") { type = NavType.StringType })
            ) { entry ->
                val txId = entry.arguments?.getString("transactionId").orEmpty()
                SubScreenWithBackBar(
                    title = "Detail Transaksi",
                    phaseNote = "ID: $txId",
                    description = "Halaman detail, edit, dan hapus transaksi beserta rekalkulasi saldo otomatis.",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(FinoraRoutes.ACCOUNTS) {
                SubScreenWithBackBar(
                    title = "Kelola Akun",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 3",
                    description = "Manajemen akun Cash, Bank, dan E-Wallet dengan perhitungan saldo real-time dari saldo awal dan mutasi valid.",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(FinoraRoutes.TRANSFER) {
                SubScreenWithBackBar(
                    title = "Transfer Antar-Akun",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 3",
                    description = "Transfer dana antar-akun dengan reference_id, idempotency key, LockService, dan rekonsiliasi.",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(FinoraRoutes.CATEGORIES) {
                SubScreenWithBackBar(
                    title = "Kelola Kategori",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 3",
                    description = "Pengaturan kategori pemasukan dan pengeluaran beserta warna dan ikon.",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(FinoraRoutes.SAVINGS_GOALS) {
                SubScreenWithBackBar(
                    title = "Target Tabungan",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 4",
                    description = "Pelacakan target tabungan, progres persentase, penambahan dan penarikan dana.",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(FinoraRoutes.ANALYTICS) {
                SubScreenWithBackBar(
                    title = "Financial Insights",
                    phaseNote = "Phase 1 Foundation -> Implementasi penuh pada Phase 4",
                    description = "Analisis pengeluaran terbesar, rata-rata harian, tren bulanan, dan tingkat tabungan dari data aktual.",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(FinoraRoutes.SETTINGS) {
                SubScreenWithBackBar(
                    title = "Pengaturan",
                    phaseNote = "Phase 1 Foundation",
                    description = "Preferensi privasi saldo, sinkronisasi offline, dan konfigurasi backup Google Drive.",
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
