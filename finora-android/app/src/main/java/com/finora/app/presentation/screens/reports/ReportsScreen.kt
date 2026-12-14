package com.finora.app.presentation.screens.reports

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.CategoryDistributionItem
import com.finora.app.domain.model.DateFilter
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.FinoraDatePickerDialog
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.components.MetricCard
import com.finora.app.presentation.components.parseHexColor
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraPrimary
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.utils.CurrencyFormatter
import com.finora.app.utils.ExportFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showCustomRangeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> LoadingStateView("Menyusun laporan keuangan...")
                state.report == null && state.errorMessage != null -> ErrorStateView(
                    message = state.errorMessage ?: "Gagal memuat laporan",
                    onRetry = { viewModel.refresh() }
                )
                else -> {
                    val report = state.report ?: return@Box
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
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Laporan Keuangan",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Periode: ${report.startDate} s/d ${report.endDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        DateFilter.entries.forEach { filter ->
                                            FilterChip(
                                                selected = state.selectedPeriod == filter,
                                                onClick = {
                                                    if (filter == DateFilter.CUSTOM) {
                                                        showCustomRangeDialog = true
                                                    } else {
                                                        viewModel.selectPeriod(filter)
                                                    }
                                                },
                                                label = { Text(filter.label) }
                                            )
                                        }
                                    }
                                }
                            }

                            // Ekspor & Bagikan
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text("Ekspor & Bagikan Laporan", style = MaterialTheme.typography.titleMedium)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { viewModel.exportReport(context, ExportFormat.CSV) },
                                                enabled = !state.isExporting,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("CSV")
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.exportReport(context, ExportFormat.EXCEL) },
                                                enabled = !state.isExporting,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Outlined.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Excel")
                                            }
                                            Button(
                                                onClick = { viewModel.exportReport(context, ExportFormat.PDF) },
                                                enabled = !state.isExporting,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("PDF")
                                            }
                                        }
                                    }
                                }
                            }

                            // Ringkasan Arus Kas
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = FinoraPrimary),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Text(
                                            text = "Arus Kas Bersih (${state.selectedPeriod.label})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = CurrencyFormatter.formatRupiah(report.cashFlow, hideBalance),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Tingkat Tabungan: ${report.insights.savingsRatePercentage}% | Rata-rata Harian: ${CurrencyFormatter.formatCompactRupiah(report.insights.averageDailyExpense, hideBalance)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    MetricCard(
                                        title = "Pemasukan",
                                        amount = report.totalIncome,
                                        accentColor = FinoraSuccess,
                                        icon = Icons.Outlined.ArrowDownward,
                                        hideBalance = hideBalance,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricCard(
                                        title = "Pengeluaran",
                                        amount = report.totalExpense,
                                        accentColor = FinoraDanger,
                                        icon = Icons.Outlined.ArrowUpward,
                                        hideBalance = hideBalance,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Grafik Batang Pemasukan vs Pengeluaran vs Arus Kas
                            item {
                                CashFlowBarChartCard(
                                    income = report.totalIncome,
                                    expense = report.totalExpense,
                                    cashFlow = report.cashFlow,
                                    hideBalance = hideBalance
                                )
                            }

                            // Grafik Donut Pengeluaran per Kategori
                            item {
                                CategoryDonutChartCard(
                                    title = "Grafik Pengeluaran per Kategori",
                                    items = report.expenseDistribution,
                                    totalAmount = report.totalExpense,
                                    hideBalance = hideBalance,
                                    emptyMessage = "Belum ada pengeluaran pada periode ini."
                                )
                            }

                            // Grafik Donut Pemasukan per Kategori
                            item {
                                CategoryDonutChartCard(
                                    title = "Grafik Pemasukan per Kategori",
                                    items = report.incomeDistribution,
                                    totalAmount = report.totalIncome,
                                    hideBalance = hideBalance,
                                    emptyMessage = "Belum ada pemasukan pada periode ini."
                                )
                            }

                            item { Spacer(modifier = Modifier.height(76.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            initialStart = state.customStartDate,
            initialEnd = state.customEndDate,
            onDismiss = { showCustomRangeDialog = false },
            onApply = { start, end ->
                showCustomRangeDialog = false
                viewModel.applyCustomRange(start, end)
            }
        )
    }
}

@Composable
private fun CashFlowBarChartCard(
    income: Long,
    expense: Long,
    cashFlow: Long,
    hideBalance: Boolean
) {
    val maxValue = maxOf(income, expense, kotlin.math.abs(cashFlow), 1L).toFloat()
    val bars = listOf(
        Triple("Masuk", income, FinoraSuccess),
        Triple("Keluar", expense, FinoraDanger),
        Triple("Arus Kas", kotlin.math.abs(cashFlow), if (cashFlow >= 0) FinoraSecondary else FinoraDanger)
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Grafik Arus Kas", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(14.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val barCount = bars.size
                val slotWidth = size.width / barCount
                val barWidth = slotWidth * 0.42f
                val maxBarHeight = size.height - 16f

                bars.forEachIndexed { idx, (_, amount, color) ->
                    val ratio = (amount.toFloat() / maxValue).coerceIn(0.03f, 1f)
                    val barHeight = maxBarHeight * ratio
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = size.height - barHeight

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                bars.forEachIndexed { idx, (label, amount, color) ->
                    val displayAmount = if (idx == 2) cashFlow else amount
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.formatCompactRupiah(displayAmount, hideBalance),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDonutChartCard(
    title: String,
    items: List<CategoryDistributionItem>,
    totalAmount: Long,
    hideBalance: Boolean,
    emptyMessage: String
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            if (items.isEmpty() || totalAmount <= 0L) {
                EmptyStateView(title = "Belum ada data", subtitle = emptyMessage)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(130.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 24.dp.toPx()
                            var startAngle = -90f
                            items.forEach { item ->
                                val sweep = ((item.amount.toFloat() / totalAmount.toFloat()) * 360f).coerceAtLeast(2f)
                                drawArc(
                                    color = parseHexColor(item.colorHex, FinoraSecondary),
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Text(
                            text = CurrencyFormatter.formatCompactRupiah(totalAmount, hideBalance),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items.take(6).forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(item.colorHex, FinoraSecondary))
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = item.categoryName,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "${item.percentage}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomDateRangeDialog(
    initialStart: String,
    initialEnd: String,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit
) {
    var startDate by remember { mutableStateOf(initialStart) }
    var endDate by remember { mutableStateOf(initialEnd) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Rentang Tanggal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dari: $startDate")
                }
                OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sampai: $endDate")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val orderedStart = minOf(startDate, endDate)
                    val orderedEnd = maxOf(startDate, endDate)
                    onApply(orderedStart, orderedEnd)
                }
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (pickStart) {
        FinoraDatePickerDialog(
            initialDateYmd = startDate,
            onDateSelected = { startDate = it },
            onDismiss = { pickStart = false }
        )
    }
    if (pickEnd) {
        FinoraDatePickerDialog(
            initialDateYmd = endDate,
            onDateSelected = { endDate = it },
            onDismiss = { pickEnd = false }
        )
    }
}
