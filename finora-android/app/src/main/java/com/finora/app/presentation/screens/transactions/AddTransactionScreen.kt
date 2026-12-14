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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.FinoraDatePickerDialog
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.screens.categories.categoryIconVector
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraWarning
import com.finora.app.utils.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    onBack: () -> Unit,
    onNavigateCreateAccount: () -> Unit,
    onNavigateManageCategories: () -> Unit,
    onTransactionSaved: () -> Unit,
    viewModel: AddTransactionViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.errorMessage) {
        val msg = state.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tambah Transaksi") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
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
                state.isLoadingMeta -> LoadingStateView("Memuat akun & kategori...")
                state.metaError != null -> ErrorStateView(
                    message = state.metaError ?: "Gagal memuat akun dan kategori",
                    onRetry = { viewModel.reloadMetadata() }
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 1. Jenis Transaksi
                        item {
                            val types = listOf("expense" to "Pengeluaran", "income" to "Pemasukan")
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                types.forEachIndexed { idx, (value, label) ->
                                    SegmentedButton(
                                        selected = state.transactionType == value,
                                        onClick = { viewModel.onTypeChange(value) },
                                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = types.size)
                                    ) {
                                        Text(label)
                                    }
                                }
                            }
                        }

                        // 2. Nominal
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = state.amountDigits,
                                        onValueChange = { viewModel.onAmountChange(it) },
                                        label = { Text("Nominal (Rupiah)") },
                                        placeholder = { Text("0") },
                                        prefix = { Text("Rp ") },
                                        supportingText = {
                                            if (state.amountDigits.isNotEmpty()) {
                                                Text("Rp ${CurrencyFormatter.formatThousandGrouping(state.amountDigits)}")
                                            }
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            10_000L to "+10rb",
                                            50_000L to "+50rb",
                                            100_000L to "+100rb",
                                            500_000L to "+500rb"
                                        ).forEach { (delta, label) ->
                                            AssistChip(
                                                onClick = { viewModel.onAddQuickAmount(delta) },
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Akun
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Akun Sumber / Tujuan", style = MaterialTheme.typography.titleMedium)
                                        TextButton(onClick = onNavigateCreateAccount) {
                                            Text("Kelola Akun")
                                        }
                                    }

                                    if (state.accounts.isEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = FinoraWarning.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Outlined.WarningAmber,
                                                        contentDescription = null,
                                                        tint = FinoraWarning,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        "Belum ada akun aktif. Tambahkan akun (Cash / Bank / E-Wallet) terlebih dahulu.",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                                OutlinedButton(onClick = onNavigateCreateAccount) {
                                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Tambah Akun")
                                                }
                                            }
                                        }
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            state.accounts.forEach { acc ->
                                                FilterChip(
                                                    selected = state.selectedAccountId == acc.id,
                                                    onClick = { viewModel.onSelectAccount(acc.id) },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Outlined.AccountBalance,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text("${acc.name} (${CurrencyFormatter.formatCompactRupiah(acc.currentBalance)})")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Kategori
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Kategori", style = MaterialTheme.typography.titleMedium)
                                        TextButton(onClick = onNavigateManageCategories) {
                                            Text("Kelola")
                                        }
                                    }

                                    if (state.filteredCategories.isEmpty()) {
                                        Text(
                                            "Belum ada kategori untuk tipe ini.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = FinoraDanger
                                        )
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            state.filteredCategories.forEach { cat ->
                                                FilterChip(
                                                    selected = state.selectedCategoryId == cat.id,
                                                    onClick = { viewModel.onSelectCategory(cat.id) },
                                                    leadingIcon = {
                                                        Icon(
                                                            categoryIconVector(cat.icon),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = { Text(cat.name) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Tanggal & Deskripsi
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showDatePicker = true },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Outlined.DateRange, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Tanggal: ${state.dateYmd}")
                                    }

                                    OutlinedTextField(
                                        value = state.description,
                                        onValueChange = { viewModel.onDescriptionChange(it) },
                                        label = { Text("Catatan / Deskripsi") },
                                        placeholder = { Text("Contoh: Makan siang, Gaji bulanan, Beli pulsa") },
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        // 6. Tombol Simpan
                        item {
                            Button(
                                onClick = {
                                    viewModel.submit {
                                        onTransactionSaved()
                                    }
                                },
                                enabled = !state.isSubmitting && state.accounts.isNotEmpty() && state.filteredCategories.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (state.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Menyimpan...")
                                } else {
                                    Text("Simpan Transaksi", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        FinoraDatePickerDialog(
            initialDateYmd = state.dateYmd,
            onDateSelected = { viewModel.onDateChange(it) },
            onDismiss = { showDatePicker = false }
        )
    }
}
