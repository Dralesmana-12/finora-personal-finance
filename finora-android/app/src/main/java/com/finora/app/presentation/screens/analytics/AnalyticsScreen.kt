package com.finora.app.presentation.screens.analytics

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.BudgetAlertStatus
import com.finora.app.domain.model.DateFilter
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.components.parseHexColor
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.presentation.theme.FinoraWarning
import com.finora.app.utils.CurrencyFormatter

private val INSIGHT_PERIODS = listOf(
    DateFilter.THIS_MONTH,
    DateFilter.LAST_MONTH,
    DateFilter.THIS_YEAR
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    onBack: () -> Unit,
    onOpenTransactionDetail: (String) -> Unit,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Financial Insights") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> LoadingStateView("Menganalisis data keuangan...")
                state.report == null && state.errorMessage != null -> ErrorStateView(
                    message = state.errorMessage ?: "Gagal memuat insights",
                    onRetry = { viewModel.refresh() }
                )
                else -> {
                    val report = state.report ?: return@Box
                    val insights = report.insights
                    val positiveCashFlow = insights.cashFlowStatus == "POSITIVE"

                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    INSIGHT_PERIODS.forEach { period ->
                                        FilterChip(
                                            selected = state.selectedPeriod == period,
                                            onClick = { viewModel.selectPeriod(period) },
                                            label = { Text(period.label) }
                                        )
                                    }
                                }
                            }

                            // Kesehatan Arus Kas & Tingkat Tabungan
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (positiveCashFlow) Icons.Outlined.TrendingUp else Icons.Outlined.TrendingDown,
                                                contentDescription = null,
                                                tint = if (positiveCashFlow) FinoraSuccess else FinoraDanger
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (positiveCashFlow) "Arus Kas Sehat (Surplus)" else "Arus Kas Defisit",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (positiveCashFlow) FinoraSuccess else FinoraDanger
                                            )
                                        }
                                        Text(
                                            text = "Selisih pemasukan dan pengeluaran: ${CurrencyFormatter.formatRupiah(report.cashFlow, hideBalance)}",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Outlined.Savings, contentDescription = null, modifier = Modifier.size(16.dp), tint = FinoraSecondary)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Savings Rate", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "${insights.savingsRatePercentage}%",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Text("Rata-rata/Hari", style = MaterialTheme.typography.labelSmall)
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = CurrencyFormatter.formatCompactRupiah(insights.averageDailyExpense, hideBalance),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Pengeluaran Terbesar
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    onClick = {
                                        insights.largestExpense?.let { onOpenTransactionDetail(it.transactionId) }
                                    },
                                    enabled = insights.largestExpense != null
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Pengeluaran Terbesar", style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        val largest = insights.largestExpense
                                        if (largest == null) {
                                            EmptyStateView(
                                                title = "Belum ada pengeluaran",
                                                subtitle = "Catat transaksi pengeluaran untuk melihat analisis."
                                            )
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = largest.description.ifBlank { largest.categoryName },
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "${largest.categoryName} • ${largest.date}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = CurrencyFormatter.formatRupiah(largest.amount, hideBalance),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = FinoraDanger
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Peringatan Anggaran
                            val alertBudgets = report.budgetSummary.filter {
                                it.alertStatus == BudgetAlertStatus.WARNING || it.alertStatus == BudgetAlertStatus.EXCEEDED
                            }
                            if (alertBudgets.isNotEmpty()) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = FinoraWarning)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Perhatian Anggaran", style = MaterialTheme.typography.titleMedium)
                                            }
                                            alertBudgets.forEach { b ->
                                                val color = if (b.alertStatus == BudgetAlertStatus.EXCEEDED) FinoraDanger else FinoraWarning
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(b.categoryName, style = MaterialTheme.typography.bodyMedium)
                                                    Text(
                                                        text = "${b.usagePercentage}% terpakai",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = color
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Top Kategori Pengeluaran
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("Kategori Pengeluaran Teratas", style = MaterialTheme.typography.titleMedium)
                                        if (report.expenseDistribution.isEmpty()) {
                                            EmptyStateView(
                                                title = "Belum ada data",
                                                subtitle = "Kategori pengeluaran teratas akan tampil di sini."
                                            )
                                        } else {
                                            report.expenseDistribution.take(5).forEach { cat ->
                                                Column {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(cat.categoryName, style = MaterialTheme.typography.bodyMedium)
                                                        Text(
                                                            "${CurrencyFormatter.formatRupiah(cat.amount, hideBalance)} (${cat.percentage}%)",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    LinearProgressIndicator(
                                                        progress = { (cat.percentage / 100.0).toFloat().coerceIn(0f, 1f) },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(6.dp)
                                                            .clip(RoundedCornerShape(3.dp)),
                                                        color = parseHexColor(cat.colorHex, FinoraSecondary),
                                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item { Spacer(modifier = Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }
    }
}
