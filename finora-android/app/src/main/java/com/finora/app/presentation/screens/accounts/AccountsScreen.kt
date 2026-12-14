package com.finora.app.presentation.screens.accounts

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.TrendingUp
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.Account
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraPrimary
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.utils.CurrencyFormatter

private val ACCOUNT_TYPES = listOf("Cash", "Bank", "E-Wallet", "Kartu Kredit", "Investasi")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    onBack: () -> Unit,
    onAccountChanged: () -> Unit = {},
    viewModel: AccountsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }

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
                title = { Text("Kelola Akun") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = FinoraSecondary
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah Akun")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.isLoading -> LoadingStateView("Memuat daftar akun...")
                state.accounts.isEmpty() && state.errorMessage != null -> ErrorStateView(
                    message = state.errorMessage ?: "Gagal memuat daftar akun",
                    onRetry = { viewModel.refresh() }
                )
                else -> {
                    val activeAccounts = state.accounts.filter { it.isActive }
                    val inactiveAccounts = state.accounts.filter { !it.isActive }
                    val totalActiveBalance = activeAccounts.sumOf { it.currentBalance }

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
                                            text = "Total Saldo Akun Aktif (${activeAccounts.size})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = CurrencyFormatter.formatRupiah(totalActiveBalance, hideBalance),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = androidx.compose.ui.graphics.Color.White
                                        )
                                    }
                                }
                            }

                            if (state.accounts.isEmpty()) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            EmptyStateView(
                                                title = "Belum ada akun keuangan",
                                                subtitle = "Tambahkan akun Cash, rekening bank, atau e-wallet sebelum mencatat transaksi."
                                            )
                                            Button(onClick = { showCreateDialog = true }) {
                                                Icon(Icons.Outlined.Add, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Tambah Akun Pertama")
                                            }
                                        }
                                    }
                                }
                            } else {
                                if (activeAccounts.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Akun Aktif",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    items(activeAccounts, key = { it.id }) { account ->
                                        AccountCard(
                                            account = account,
                                            hideBalance = hideBalance,
                                            onEdit = { editingAccount = account },
                                            onDelete = { deletingAccount = account }
                                        )
                                    }
                                }

                                if (inactiveAccounts.isNotEmpty()) {
                                    item {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Akun Nonaktif",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    items(inactiveAccounts, key = { it.id }) { account ->
                                        AccountCard(
                                            account = account,
                                            hideBalance = hideBalance,
                                            onEdit = { editingAccount = account },
                                            onDelete = { deletingAccount = account }
                                        )
                                    }
                                }
                            }

                            item { Spacer(modifier = Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AccountEditorDialog(
            title = "Tambah Akun Baru",
            initialName = "",
            initialType = "Bank",
            initialBalanceText = "",
            initialIsActive = true,
            isEdit = false,
            isSaving = state.isMutating,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, type, balanceDigits, _ ->
                viewModel.createAccount(name, type, balanceDigits) {
                    showCreateDialog = false
                    onAccountChanged()
                }
            }
        )
    }

    editingAccount?.let { account ->
        AccountEditorDialog(
            title = "Edit Akun",
            initialName = account.name,
            initialType = account.type,
            initialBalanceText = account.initialBalance.toString(),
            initialIsActive = account.isActive,
            isEdit = true,
            isSaving = state.isMutating,
            onDismiss = { editingAccount = null },
            onConfirm = { name, type, _, isActive ->
                viewModel.updateAccount(account.id, name, type, isActive) {
                    editingAccount = null
                    onAccountChanged()
                }
            }
        )
    }

    deletingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { deletingAccount = null },
            title = { Text("Hapus Akun?") },
            text = {
                Text(
                    "Yakin ingin menghapus akun \"${account.name}\"? Akun yang masih memiliki transaksi tidak bisa dihapus, namun dapat dinonaktifkan melalui menu Edit."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount(account.id) {
                            deletingAccount = null
                            onAccountChanged()
                        }
                    },
                    enabled = !state.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = FinoraDanger)
                ) {
                    Text(if (state.isMutating) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAccount = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun AccountCard(
    account: Account,
    hideBalance: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = if (account.isActive) FinoraSecondary else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = accountTypeIcon(account.type),
                    contentDescription = account.type,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!account.isActive) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Nonaktif",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${account.type} • Saldo awal ${CurrencyFormatter.formatRupiah(account.initialBalance, hideBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatRupiah(account.currentBalance, hideBalance),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (account.currentBalance >= 0) FinoraSuccess else FinoraDanger
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit Akun")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus Akun", tint = FinoraDanger)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountEditorDialog(
    title: String,
    initialName: String,
    initialType: String,
    initialBalanceText: String,
    initialIsActive: Boolean,
    isEdit: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: String, initialBalanceDigits: String, isActive: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType.ifBlank { "Bank" }) }
    var balanceDigits by remember { mutableStateOf(CurrencyFormatter.sanitizeDigits(initialBalanceText)) }
    var isActive by remember { mutableStateOf(initialIsActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Akun") },
                    placeholder = { Text("Contoh: BCA, Cash, DANA") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column {
                    Text(
                        text = "Tipe Akun",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ACCOUNT_TYPES.forEach { option ->
                            FilterChip(
                                selected = type.equals(option, ignoreCase = true),
                                onClick = { type = option },
                                label = { Text(option) }
                            )
                        }
                    }
                }
                if (!isEdit) {
                    OutlinedTextField(
                        value = balanceDigits,
                        onValueChange = { balanceDigits = CurrencyFormatter.sanitizeDigits(it) },
                        label = { Text("Saldo Awal (Rp)") },
                        placeholder = { Text("0") },
                        prefix = { Text("Rp ") },
                        supportingText = {
                            if (balanceDigits.isNotEmpty()) {
                                Text("Pratinjau: Rp ${CurrencyFormatter.formatThousandGrouping(balanceDigits)}")
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Akun Aktif", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, type, balanceDigits, isActive) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Batal")
            }
        }
    )
}

fun accountTypeIcon(type: String): ImageVector = when {
    type.contains("cash", ignoreCase = true) || type.contains("tunai", ignoreCase = true) -> Icons.Outlined.Payments
    type.contains("wallet", ignoreCase = true) || type.contains("ewallet", ignoreCase = true) -> Icons.Outlined.AccountBalanceWallet
    type.contains("kredit", ignoreCase = true) || type.contains("card", ignoreCase = true) -> Icons.Outlined.CreditCard
    type.contains("invest", ignoreCase = true) -> Icons.Outlined.TrendingUp
    else -> Icons.Outlined.AccountBalance
}
