package com.finora.app.presentation.screens.transactions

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.TransactionType
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.FinoraDatePickerDialog
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.utils.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailScreen(
    onBack: () -> Unit,
    onTransactionChanged: () -> Unit,
    viewModel: TransactionDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "Edit Transaksi" else "Detail Transaksi") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (state.transaction != null && !state.isEditing) {
                        if (!state.isTransfer) {
                            IconButton(onClick = { viewModel.startEditing() }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                            }
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus", tint = FinoraDanger)
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> LoadingStateView("Memuat detail transaksi...")
                state.transaction == null -> ErrorStateView(
                    message = state.errorMessage ?: "Transaksi tidak ditemukan",
                    onRetry = { viewModel.reload() }
                )
                state.isEditing -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            val types = listOf("expense" to "Pengeluaran", "income" to "Pemasukan")
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                types.forEachIndexed { idx, (value, label) ->
                                    SegmentedButton(
                                        selected = state.editType == value,
                                        onClick = { viewModel.onEditTypeChange(value) },
                                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = types.size)
                                    ) {
                                        Text(label)
                                    }
                                }
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = state.editAmountDigits,
                                onValueChange = { viewModel.onEditAmountChange(it) },
                                label = { Text("Nominal (Rupiah)") },
                                prefix = { Text("Rp ") },
                                supportingText = {
                                    if (state.editAmountDigits.isNotEmpty()) {
                                        Text("Rp ${CurrencyFormatter.formatThousandGrouping(state.editAmountDigits)}")
                                    }
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Akun", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        state.accounts.filter { it.isActive || it.id == state.editAccountId }.forEach { acc ->
                                            FilterChip(
                                                selected = state.editAccountId == acc.id,
                                                onClick = { viewModel.onEditAccountChange(acc.id) },
                                                label = { Text(acc.name) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Kategori", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        state.editableCategories.forEach { cat ->
                                            FilterChip(
                                                selected = state.editCategoryId == cat.id,
                                                onClick = { viewModel.onEditCategoryChange(cat.id) },
                                                label = { Text(cat.name) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.DateRange, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tanggal: ${state.editDateYmd}")
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = state.editDescription,
                                onValueChange = { viewModel.onEditDescriptionChange(it) },
                                label = { Text("Catatan / Deskripsi") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.cancelEditing() },
                                    enabled = !state.isMutating,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Batal")
                                }
                                Button(
                                    onClick = {
                                        viewModel.saveEdit { onTransactionChanged() }
                                    },
                                    enabled = !state.isMutating,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (state.isMutating) "Menyimpan..." else "Simpan")
                                }
                            }
                        }
                    }
                }
                else -> {
                    val tx = state.transaction!!
                    val account = state.accounts.firstOrNull { it.id == tx.accountId }
                    val category = state.categories.firstOrNull { it.id == tx.categoryId }
                    val isPositive = tx.type == TransactionType.INCOME || tx.type == TransactionType.TRANSFER_IN
                    val amountColor = if (isPositive) FinoraSuccess else FinoraDanger
                    val typeLabel = when (tx.type) {
                        TransactionType.INCOME -> "Pemasukan"
                        TransactionType.EXPENSE -> "Pengeluaran"
                        TransactionType.TRANSFER_IN -> "Transfer Masuk"
                        TransactionType.TRANSFER_OUT -> "Transfer Keluar"
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = amountColor.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = typeLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = amountColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "${if (isPositive) "+" else "-"}${CurrencyFormatter.formatRupiah(tx.amount)}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = amountColor
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = tx.description.ifBlank { typeLabel },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }

                        if (state.isTransfer) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = FinoraSecondary.copy(alpha = 0.1f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Info, contentDescription = null, tint = FinoraSecondary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Transaksi transfer antar-akun tidak dapat diedit secara parsial untuk menjaga keseimbangan saldo kedua akun.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    DetailRow("Tanggal", tx.date)
                                    DetailRow("Akun", account?.name ?: tx.accountId)
                                    if (!state.isTransfer) {
                                        DetailRow("Kategori", category?.name ?: tx.categoryId)
                                    }
                                    DetailRow("Status", tx.status.uppercase())
                                    if (tx.referenceId.isNotBlank()) {
                                        DetailRow("Reference ID", tx.referenceId)
                                    }
                                    DetailRow("ID Transaksi", tx.id)
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!state.isTransfer) {
                                    OutlinedButton(
                                        onClick = { viewModel.startEditing() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit")
                                    }
                                }
                                Button(
                                    onClick = { showDeleteDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = FinoraDanger),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Hapus")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Transaksi akan dihapus dari Google Sheets dan saldo akun akan dihitung ulang secara otomatis.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTransaction {
                            showDeleteDialog = false
                            onTransactionChanged()
                            onBack()
                        }
                    },
                    enabled = !state.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = FinoraDanger)
                ) {
                    Text(if (state.isMutating) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showDatePicker) {
        FinoraDatePickerDialog(
            initialDateYmd = state.editDateYmd.ifBlank { CurrencyFormatter.todayYmd() },
            onDateSelected = { viewModel.onEditDateChange(it) },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
