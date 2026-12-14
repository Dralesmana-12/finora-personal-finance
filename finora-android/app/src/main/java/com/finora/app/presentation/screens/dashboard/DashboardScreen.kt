package com.finora.app.presentation.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.BudgetAlertStatus
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.CategoryDistributionItem
import com.finora.app.domain.model.DashboardSummary
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import com.finora.app.presentation.components.BalanceSummaryCard
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.components.MetricCard
import com.finora.app.presentation.components.OfflineStatusBanner
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.presentation.theme.FinoraWarning
import com.finora.app.utils.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenAccounts: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenTransactionDetail: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

    if (state.isLoading) {
        LoadingStateView()
        return
    }

    if (state.summary == null && state.errorMessage != null) {
        ErrorStateView(
            message = state.errorMessage ?: "Gagal memuat dashboard",
            onRetry = { viewModel.refresh() }
        )
        return
    }

    val summary = state.summary ?: return

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OfflineStatusBanner(
                    isOffline = !isOnline,
                    isFromCache = summary.isFromCache,
                    pendingSyncCount = pendingSyncCount
                )
            }

            // 1. Filter Periode
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFilter.entries.filter { it != DateFilter.CUSTOM }.forEach { filter ->
                        FilterChip(
                            selected = state.selectedPeriod == filter,
                            onClick = { viewModel.onSelectPeriod(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            // 2. Total Saldo & Cash Flow
            item {
                BalanceSummaryCard(
                    totalBalance = summary.totalBalance,
                    cashFlow = summary.cashFlow,
                    hideBalance = hideBalance,
                    onToggleHideBalance = { viewModel.toggleHideBalance() },
                    periodLabel = state.selectedPeriod.label
                )
            }

            // 3. Pemasukan & Pengeluaran
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = "Pemasukan",
                        amount = summary.totalIncome,
                        accentColor = FinoraSuccess,
                        icon = Icons.Outlined.ArrowDownward,
                        hideBalance = hideBalance,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Pengeluaran",
                        amount = summary.totalExpense,
                        accentColor = FinoraDanger,
                        icon = Icons.Outlined.ArrowUpward,
                        hideBalance = hideBalance,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Grafik Perbandingan Pemasukan vs Pengeluaran
            item {
                IncomeExpenseComparisonCard(
                    income = summary.totalIncome,
                    expense = summary.totalExpense,
                    hideBalance = hideBalance
                )
            }

            // 5. Saldo Setiap Akun + Quick Transfer
            item {
                AccountsSummarySection(
                    accounts = summary.accounts,
                    hideBalance = hideBalance,
                    onSeeAll = onOpenAccounts,
                    onQuickTransfer = onOpenTransfer
                )
            }

            // 6. Distribusi Pengeluaran per Kategori
            item {
                CategoryDistributionSection(
                    items = summary.categoryDistribution,
                    hideBalance = hideBalance
                )
            }

            // 7. Ringkasan Anggaran
            item {
                BudgetSummarySection(
                    budgets = summary.budgetSummary,
                    hideBalance = hideBalance,
                    onSeeAll = onOpenBudgets
                )
            }

            // 8. Target Tabungan
            item {
                SavingsGoalsSection(
                    goals = summary.savingsGoals,
                    hideBalance = hideBalance,
                    onSeeAll = onOpenSavings
                )
            }

            // 9. Transaksi Terbaru
            item {
                RecentTransactionsSection(
                    transactions = summary.recentTransactions,
                    hideBalance = hideBalance,
                    onSeeAll = onOpenTransactions,
                    onClickTransaction = onOpenTransactionDetail
                )
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun IncomeExpenseComparisonCard(
    income: Long,
    expense: Long,
    hideBalance: Boolean
) {
    val maxVal = maxOf(income, expense, 1L).toFloat()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Pemasukan vs Pengeluaran",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            BarRow(
                label = "Pemasukan",
                amount = income,
                fraction = (income / maxVal).coerceIn(0f, 1f),
                barColor = FinoraSuccess,
                hideBalance = hideBalance
            )
            Spacer(modifier = Modifier.height(10.dp))
            BarRow(
                label = "Pengeluaran",
                amount = expense,
                fraction = (expense / maxVal).coerceIn(0f, 1f),
                barColor = FinoraDanger,
                hideBalance = hideBalance
            )
        }
    }
}

@Composable
private fun BarRow(
    label: String,
    amount: Long,
    fraction: Float,
    barColor: Color,
    hideBalance: Boolean
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                CurrencyFormatter.formatRupiah(amount, hideBalance),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun AccountsSummarySection(
    accounts: List<Account>,
    hideBalance: Boolean,
    onSeeAll: () -> Unit,
    onQuickTransfer: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saldo Akun", style = MaterialTheme.typography.titleMedium)
                Row {
                    TextButton(onClick = onQuickTransfer) {
                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Transfer")
                    }
                    TextButton(onClick = onSeeAll) { Text("Kelola") }
                }
            }
            if (accounts.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada akun",
                    subtitle = "Tambahkan Cash, rekening bank, atau e-wallet di menu Kelola Akun."
                )
            } else {
                accounts.forEach { acc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalance,
                                contentDescription = null,
                                tint = FinoraSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(acc.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(acc.type, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = CurrencyFormatter.formatRupiah(acc.currentBalance, hideBalance),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDistributionSection(
    items: List<CategoryDistributionItem>,
    hideBalance: Boolean
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Distribusi Pengeluaran", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(10.dp))
            if (items.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada pengeluaran",
                    subtitle = "Distribusi kategori akan muncul otomatis setelah transaksi dicatat."
                )
            } else {
                items.take(5).forEach { item ->
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.categoryName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${CurrencyFormatter.formatRupiah(item.amount, hideBalance)} (${item.percentage}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (item.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = FinoraSecondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetSummarySection(
    budgets: List<BudgetSummaryItem>,
    hideBalance: Boolean,
    onSeeAll: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ringkasan Anggaran", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onSeeAll) { Text("Detail") }
            }
            if (budgets.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada anggaran",
                    subtitle = "Tetapkan batas pengeluaran bulanan di tab Budget."
                )
            } else {
                budgets.take(3).forEach { budget ->
                    val statusColor = when (budget.alertStatus) {
                        BudgetAlertStatus.EXCEEDED -> FinoraDanger
                        BudgetAlertStatus.WARNING -> FinoraWarning
                        BudgetAlertStatus.NORMAL -> FinoraSuccess
                    }
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(budget.categoryName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${CurrencyFormatter.formatCompactRupiah(budget.spentAmount, hideBalance)} / ${CurrencyFormatter.formatCompactRupiah(budget.budgetAmount, hideBalance)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (budget.usagePercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = statusColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalsSection(
    goals: List<SavingsGoal>,
    hideBalance: Boolean,
    onSeeAll: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Target Tabungan", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onSeeAll) { Text("Semua") }
            }
            if (goals.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada target tabungan",
                    subtitle = "Buat target tabungan untuk memantau progres dana Anda."
                )
            } else {
                goals.take(3).forEach { goal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(FinoraSecondary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Savings, contentDescription = null, tint = FinoraSecondary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(goal.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${goal.progressPercentage}%", style = MaterialTheme.typography.labelMedium, color = FinoraSecondary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (goal.progressPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = FinoraSecondary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "${CurrencyFormatter.formatRupiah(goal.currentAmount, hideBalance)} / ${CurrencyFormatter.formatRupiah(goal.targetAmount, hideBalance)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTransactionsSection(
    transactions: List<Transaction>,
    hideBalance: Boolean,
    onSeeAll: () -> Unit,
    onClickTransaction: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transaksi Terbaru", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onSeeAll) { Text("Lihat Semua") }
            }
            if (transactions.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada transaksi",
                    subtitle = "Tekan tombol + di kanan bawah untuk mencatat transaksi pertama."
                )
            } else {
                transactions.take(5).forEach { tx ->
                    val amountColor = when (tx.type) {
                        TransactionType.INCOME, TransactionType.TRANSFER_IN -> FinoraSuccess
                        TransactionType.EXPENSE, TransactionType.TRANSFER_OUT -> FinoraDanger
                    }
                    val prefix = when (tx.type) {
                        TransactionType.INCOME, TransactionType.TRANSFER_IN -> "+"
                        TransactionType.EXPENSE, TransactionType.TRANSFER_OUT -> "-"
                    }
                    androidx.compose.material3.Surface(
                        onClick = { onClickTransaction(tx.id) },
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { tx.type.apiValue },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = tx.date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "$prefix${CurrencyFormatter.formatRupiah(tx.amount, hideBalance)}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = amountColor
                            )
                        }
                    }
                }
            }
        }
    }
}
