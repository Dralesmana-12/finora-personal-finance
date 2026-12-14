package com.finora.app.presentation.screens.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.BudgetAlertStatus
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.Category
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraPrimary
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.presentation.theme.FinoraWarning
import com.finora.app.utils.CurrencyFormatter
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetSummaryItem?>(null) }
    var deletingBudget by remember { mutableStateOf<BudgetSummaryItem?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val monthName = remember(state.month) {
        Month.of(state.month).getDisplayName(TextStyle.FULL, Locale("id", "ID"))
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = FinoraSecondary
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah Anggaran")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header & Period Stepper
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Anggaran Bulanan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.previousMonth() }) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Bulan sebelumnya")
                        }
                        Text(
                            text = "$monthName ${state.year}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { viewModel.nextMonth() }) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Bulan berikutnya")
                        }
                    }
                }

                when {
                    state.isLoading -> LoadingStateView("Memuat anggaran...")
                    state.budgets.isEmpty() && state.errorMessage != null -> ErrorStateView(
                        message = state.errorMessage ?: "Gagal memuat anggaran",
                        onRetry = { viewModel.refresh() }
                    )
                    else -> {
                        val totalBudget = state.budgets.sumOf { it.budgetAmount }
                        val totalSpent = state.budgets.sumOf { it.spentAmount }
                        val totalRemaining = totalBudget - totalSpent

                        PullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = { viewModel.refresh() },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = FinoraPrimary),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(18.dp)) {
                                            Text(
                                                text = "Total Anggaran ($monthName ${state.year})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.85f)
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = CurrencyFormatter.formatRupiah(totalBudget, hideBalance),
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Terpakai: ${CurrencyFormatter.formatCompactRupiah(totalSpent, hideBalance)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White.copy(alpha = 0.9f)
                                                )
                                                Text(
                                                    text = "Sisa: ${CurrencyFormatter.formatCompactRupiah(totalRemaining, hideBalance)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White.copy(alpha = 0.9f)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (state.budgets.isEmpty()) {
                                    item {
                                        EmptyStateView(
                                            title = "Belum ada anggaran di periode ini",
                                            subtitle = "Tekan tombol + di kanan bawah untuk menetapkan batas pengeluaran kategori."
                                        )
                                    }
                                } else {
                                    items(state.budgets, key = { it.budgetId }) { budget ->
                                        BudgetItemCard(
                                            budget = budget,
                                            hideBalance = hideBalance,
                                            onEdit = { editingBudget = budget },
                                            onDelete = { deletingBudget = budget }
                                        )
                                    }
                                }

                                item { Spacer(modifier = Modifier.height(76.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateBudgetDialog(
            categories = state.availableCategoriesForCreate,
            isSaving = state.isMutating,
            onDismiss = { showCreateDialog = false },
            onConfirm = { catId, amountDigits ->
                viewModel.createBudget(catId, amountDigits) {
                    showCreateDialog = false
                }
            }
        )
    }

    editingBudget?.let { budget ->
        EditBudgetDialog(
            budget = budget,
            isSaving = state.isMutating,
            onDismiss = { editingBudget = null },
            onConfirm = { amountDigits ->
                viewModel.updateBudget(budget.budgetId, amountDigits) {
                    editingBudget = null
                }
            }
        )
    }

    deletingBudget?.let { budget ->
        AlertDialog(
            onDismissRequest = { deletingBudget = null },
            title = { Text("Hapus Anggaran?") },
            text = { Text("Hapus batas anggaran untuk kategori \"${budget.categoryName}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteBudget(budget.budgetId) {
                            deletingBudget = null
                        }
                    },
                    enabled = !state.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = FinoraDanger)
                ) {
                    Text(if (state.isMutating) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBudget = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun BudgetItemCard(
    budget: BudgetSummaryItem,
    hideBalance: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (statusColor, statusLabel) = when (budget.alertStatus) {
        BudgetAlertStatus.EXCEEDED -> FinoraDanger to "Melebihi Batas"
        BudgetAlertStatus.WARNING -> FinoraWarning to "Mendekati Batas"
        BudgetAlertStatus.NORMAL -> FinoraSuccess to "Aman"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = budget.categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$statusLabel (${budget.usagePercentage}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit Anggaran")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus Anggaran", tint = FinoraDanger)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (budget.usagePercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Terpakai: ${CurrencyFormatter.formatRupiah(budget.spentAmount, hideBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Batas: ${CurrencyFormatter.formatRupiah(budget.budgetAmount, hideBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = if (budget.remainingAmount >= 0) {
                    "Sisa anggaran: ${CurrencyFormatter.formatRupiah(budget.remainingAmount, hideBalance)}"
                } else {
                    "Overbudget: ${CurrencyFormatter.formatRupiah(kotlin.math.abs(budget.remainingAmount), hideBalance)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = statusColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateBudgetDialog(
    categories: List<Category>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: String, amountDigits: String) -> Unit
) {
    var selectedCategoryId by remember(categories) { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
    var amountDigits by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Anggaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (categories.isEmpty()) {
                    Text(
                        "Semua kategori pengeluaran sudah memiliki anggaran pada periode ini.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text("Kategori Pengeluaran", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountDigits,
                        onValueChange = { amountDigits = CurrencyFormatter.sanitizeDigits(it) },
                        label = { Text("Batas Anggaran (Rp)") },
                        prefix = { Text("Rp ") },
                        supportingText = {
                            if (amountDigits.isNotEmpty()) {
                                Text("Rp ${CurrencyFormatter.formatThousandGrouping(amountDigits)}")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedCategoryId, amountDigits) },
                enabled = !isSaving && categories.isNotEmpty()
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Batal") }
        }
    )
}

@Composable
private fun EditBudgetDialog(
    budget: BudgetSummaryItem,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amountDigits: String) -> Unit
) {
    var amountDigits by remember(budget.budgetId) { mutableStateOf(budget.budgetAmount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Anggaran: ${budget.categoryName}") },
        text = {
            OutlinedTextField(
                value = amountDigits,
                onValueChange = { amountDigits = CurrencyFormatter.sanitizeDigits(it) },
                label = { Text("Batas Anggaran (Rp)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    if (amountDigits.isNotEmpty()) {
                        Text("Rp ${CurrencyFormatter.formatThousandGrouping(amountDigits)}")
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amountDigits) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Batal") }
        }
    )
}
