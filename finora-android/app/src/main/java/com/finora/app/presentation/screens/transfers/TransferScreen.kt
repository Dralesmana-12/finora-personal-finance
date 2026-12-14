package com.finora.app.presentation.screens.transfers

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.FinoraDatePickerDialog
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.theme.FinoraWarning
import com.finora.app.utils.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransferScreen(
    onBack: () -> Unit,
    onNavigateCreateAccount: () -> Unit,
    onTransferSuccess: () -> Unit,
    viewModel: TransferViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.errorMessage) {
        val msg = state.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transfer Antar-Akun") },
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
                state.isLoadingAccounts -> LoadingStateView("Memuat daftar akun...")
                state.accounts.size < 2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        EmptyStateView(
                            title = "Minimal 2 Akun Aktif",
                            subtitle = "Saat ini ada ${state.accounts.size} akun aktif. Tambahkan akun lain untuk melakukan transfer antar-akun."
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = onNavigateCreateAccount) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kelola Akun")
                        }
                    }
                }
                else -> {
                    val parsedAmount = CurrencyFormatter.parseRupiahDigits(state.amountDigits) ?: 0L
                    val fromBalance = state.fromAccount?.currentBalance ?: 0L
                    val exceedsBalance = parsedAmount > 0L && parsedAmount > fromBalance

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Akun Asal
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Dari Akun", style = MaterialTheme.typography.titleMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        state.accounts.forEach { acc ->
                                            FilterChip(
                                                selected = state.fromAccountId == acc.id,
                                                onClick = { viewModel.selectFromAccount(acc.id) },
                                                label = {
                                                    Text("${acc.name} (${CurrencyFormatter.formatCompactRupiah(acc.currentBalance)})")
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Tombol Tukar
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(onClick = { viewModel.swapAccounts() }) {
                                    Icon(Icons.Outlined.SwapVert, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tukar Asal & Tujuan")
                                }
                            }
                        }

                        // Akun Tujuan
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Ke Akun", style = MaterialTheme.typography.titleMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        state.accounts.filter { it.id != state.fromAccountId }.forEach { acc ->
                                            FilterChip(
                                                selected = state.toAccountId == acc.id,
                                                onClick = { viewModel.selectToAccount(acc.id) },
                                                label = {
                                                    Text("${acc.name} (${CurrencyFormatter.formatCompactRupiah(acc.currentBalance)})")
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Nominal, Tanggal, Deskripsi
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = state.amountDigits,
                                        onValueChange = { viewModel.onAmountChange(it) },
                                        label = { Text("Nominal Transfer (Rp)") },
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

                                    if (exceedsBalance) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = FinoraWarning.copy(alpha = 0.12f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = FinoraWarning, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    "Nominal melebihi saldo akun asal (${CurrencyFormatter.formatRupiah(fromBalance)}).",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }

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
                                        label = { Text("Catatan") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    viewModel.submitTransfer {
                                        onTransferSuccess()
                                    }
                                },
                                enabled = !state.isSubmitting,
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
                                    Text("Memproses Transfer...")
                                } else {
                                    Text("Kirim Transfer", fontWeight = FontWeight.SemiBold)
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
