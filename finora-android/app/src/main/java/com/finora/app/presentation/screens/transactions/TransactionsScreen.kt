package com.finora.app.presentation.screens.transactions

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.FinoraDatePickerDialog
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.components.OfflineStatusBanner
import com.finora.app.presentation.components.parseHexColor
import com.finora.app.presentation.screens.categories.categoryIconVector
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.presentation.theme.FinoraWarning
import com.finora.app.utils.CurrencyFormatter

private val TYPE_FILTER_OPTIONS = listOf(
    null to "Semua",
    "expense" to "Pengeluaran",
    "income" to "Pemasukan",
    "transfer_out" to "Transfer Keluar",
    "transfer_in" to "Transfer Masuk"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onOpenTransactionDetail: (String) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    var queryDraft by remember { mutableStateOf(state.filter.query) }
    var showAdvancedFilter by remember { mutableStateOf(false) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    val accountMap = remember(state.accounts) { state.accountMap }
    val categoryMap = remember(state.categories) { state.categoryMap }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search & Filter Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Riwayat Transaksi (${state.totalItems})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { showAdvancedFilter = !showAdvancedFilter }) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = "Filter Lanjutan",
                        tint = if (
                            state.filter.accountId != null ||
                            state.filter.categoryId != null ||
                            state.filter.startDate != null ||
                            state.filter.endDate != null
                        ) FinoraSecondary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            OutlinedTextField(
                value = queryDraft,
                onValueChange = {
                    queryDraft = it
                    viewModel.updateQuery(it)
                },
                placeholder = { Text("Cari deskripsi transaksi...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (queryDraft.isNotEmpty()) {
                        IconButton(onClick = {
                            queryDraft = ""
                            viewModel.updateQuery("")
                        }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Bersihkan")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TYPE_FILTER_OPTIONS.forEach { (apiVal, label) ->
                    FilterChip(
                        selected = state.filter.transactionType == apiVal,
                        onClick = { viewModel.selectTypeFilter(apiVal) },
                        label = { Text(label) }
                    )
                }
            }

            AnimatedVisibility(visible = showAdvancedFilter) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Filter Akun & Tanggal", style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = {
                                queryDraft = ""
                                viewModel.resetFilters()
                            }) {
                                Text("Reset")
                            }
                        }

                        if (state.accounts.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = state.filter.accountId == null,
                                    onClick = { viewModel.selectAccountFilter(null) },
                                    label = { Text("Semua Akun") }
                                )
                                state.accounts.forEach { acc ->
                                    FilterChip(
                                        selected = state.filter.accountId == acc.id,
                                        onClick = { viewModel.selectAccountFilter(acc.id) },
                                        label = { Text(acc.name) }
                                    )
                                }
                            }
                        }

                        if (state.categories.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = state.filter.categoryId == null,
                                    onClick = { viewModel.selectCategoryFilter(null) },
                                    label = { Text("Semua Kategori") }
                                )
                                state.categories.forEach { cat ->
                                    FilterChip(
                                        selected = state.filter.categoryId == cat.id,
                                        onClick = { viewModel.selectCategoryFilter(cat.id) },
                                        label = { Text(cat.name) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pickingStartDate = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(state.filter.startDate ?: "Dari Tanggal", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { pickingEndDate = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(state.filter.endDate ?: "Sampai Tanggal", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        when {
            state.isLoading -> LoadingStateView("Memuat riwayat transaksi...")
            state.transactions.isEmpty() && state.errorMessage != null -> ErrorStateView(
                message = state.errorMessage ?: "Gagal memuat transaksi",
                onRetry = { viewModel.refresh() }
            )
            else -> {
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!isOnline || state.isFromCache) {
                            item {
                                OfflineStatusBanner(
                                    isOffline = !isOnline,
                                    isFromCache = state.isFromCache,
                                    pendingSyncCount = 0
                                )
                            }
                        }

                        if (state.transactions.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = "Belum ada transaksi",
                                    subtitle = "Tekan tombol + di kanan bawah untuk mencatat transaksi baru atau ubah filter pencarian."
                                )
                            }
                        } else {
                            items(state.transactions, key = { it.id }) { tx ->
                                TransactionListItem(
                                    transaction = tx,
                                    account = accountMap[tx.accountId],
                                    category = categoryMap[tx.categoryId],
                                    hideBalance = hideBalance,
                                    onClick = { onOpenTransactionDetail(tx.id) }
                                )
                            }

                            if (state.hasMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (state.isLoadingMore) {
                                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                        } else {
                                            OutlinedButton(onClick = { viewModel.loadNextPage() }) {
                                                Text("Muat Lebih Banyak (${state.currentPage}/${state.totalPages})")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(76.dp)) }
                    }
                }
            }
        }
    }

    if (pickingStartDate) {
        FinoraDatePickerDialog(
            initialDateYmd = state.filter.startDate ?: CurrencyFormatter.todayYmd(),
            onDateSelected = { selected ->
                viewModel.setDateRange(selected, state.filter.endDate)
            },
            onDismiss = { pickingStartDate = false }
        )
    }

    if (pickingEndDate) {
        FinoraDatePickerDialog(
            initialDateYmd = state.filter.endDate ?: CurrencyFormatter.todayYmd(),
            onDateSelected = { selected ->
                viewModel.setDateRange(state.filter.startDate, selected)
            },
            onDismiss = { pickingEndDate = false }
        )
    }
}

@Composable
private fun TransactionListItem(
    transaction: Transaction,
    account: Account?,
    category: Category?,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val isTransfer = transaction.type == TransactionType.TRANSFER_IN || transaction.type == TransactionType.TRANSFER_OUT
    val isPositive = transaction.type == TransactionType.INCOME || transaction.type == TransactionType.TRANSFER_IN
    val amountColor = if (isPositive) FinoraSuccess else FinoraDanger
    val prefix = if (isPositive) "+" else "-"
    val badgeColor = when {
        isTransfer -> FinoraSecondary
        category != null -> parseHexColor(category.colorHex, FinoraSecondary)
        else -> FinoraSecondary
    }
    val typeLabel = when (transaction.type) {
        TransactionType.INCOME -> category?.name ?: "Pemasukan"
        TransactionType.EXPENSE -> category?.name ?: "Pengeluaran"
        TransactionType.TRANSFER_IN -> "Transfer Masuk"
        TransactionType.TRANSFER_OUT -> "Transfer Keluar"
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTransfer) Icons.Outlined.SwapHoriz else categoryIconVector(category?.icon ?: "category"),
                    contentDescription = typeLabel,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.description.ifBlank { typeLabel },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${transaction.date} • $typeLabel • ${account?.name ?: "Akun"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (transaction.status.equals("pending", ignoreCase = true)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = FinoraWarning.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = FinoraWarning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$prefix${CurrencyFormatter.formatRupiah(transaction.amount, hideBalance)}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
        }
    }
}
