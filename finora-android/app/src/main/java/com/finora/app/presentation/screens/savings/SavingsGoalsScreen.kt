package com.finora.app.presentation.screens.savings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.FinoraDatePickerDialog
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraPrimary
import com.finora.app.presentation.theme.FinoraSecondary
import com.finora.app.presentation.theme.FinoraSuccess
import com.finora.app.utils.CurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalsScreen(
    onBack: () -> Unit,
    onGoalChanged: () -> Unit = {},
    viewModel: SavingsGoalsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var deletingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributeState by remember { mutableStateOf<Pair<SavingsGoal, String>?>(null) }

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
                title = { Text("Target Tabungan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = FinoraSecondary
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Tambah Target")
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
                state.isLoading -> LoadingStateView("Memuat target tabungan...")
                state.goals.isEmpty() && state.errorMessage != null -> ErrorStateView(
                    message = state.errorMessage ?: "Gagal memuat target tabungan",
                    onRetry = { viewModel.refresh() }
                )
                else -> {
                    val totalSaved = state.goals.sumOf { it.currentAmount }
                    val totalTarget = state.goals.sumOf { it.targetAmount }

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
                                            text = "Total Tabungan Terkumpul (${state.goals.size} Target)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = CurrencyFormatter.formatRupiah(totalSaved, hideBalance),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Dari total target ${CurrencyFormatter.formatRupiah(totalTarget, hideBalance)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }

                            if (state.goals.isEmpty()) {
                                item {
                                    EmptyStateView(
                                        title = "Belum ada target tabungan",
                                        subtitle = "Tekan tombol + di kanan bawah untuk membuat dana darurat, liburan, atau target lainnya."
                                    )
                                }
                            } else {
                                items(state.goals, key = { it.id }) { goal ->
                                    SavingsGoalCard(
                                        goal = goal,
                                        hideBalance = hideBalance,
                                        onDeposit = { contributeState = goal to "deposit" },
                                        onWithdraw = { contributeState = goal to "withdraw" },
                                        onEdit = { editingGoal = goal },
                                        onDelete = { deletingGoal = goal }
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

    if (showCreateDialog) {
        GoalEditorDialog(
            title = "Tambah Target Tabungan",
            initialName = "",
            initialTargetDigits = "",
            initialCurrentDigits = "",
            initialDate = "",
            initialDescription = "",
            isEdit = false,
            isSaving = state.isMutating,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, targetDigits, currentDigits, date, desc ->
                viewModel.createGoal(name, targetDigits, currentDigits, date, desc) {
                    showCreateDialog = false
                    onGoalChanged()
                }
            }
        )
    }

    editingGoal?.let { goal ->
        GoalEditorDialog(
            title = "Edit Target Tabungan",
            initialName = goal.name,
            initialTargetDigits = goal.targetAmount.toString(),
            initialCurrentDigits = goal.currentAmount.toString(),
            initialDate = goal.targetDate,
            initialDescription = goal.description,
            isEdit = true,
            isSaving = state.isMutating,
            onDismiss = { editingGoal = null },
            onConfirm = { name, targetDigits, _, date, desc ->
                viewModel.updateGoal(goal.id, name, targetDigits, date, desc) {
                    editingGoal = null
                    onGoalChanged()
                }
            }
        )
    }

    contributeState?.let { (goal, operation) ->
        ContributeGoalDialog(
            goal = goal,
            operation = operation,
            isSaving = state.isMutating,
            onDismiss = { contributeState = null },
            onConfirm = { amountDigits, note ->
                viewModel.contributeGoal(goal.id, operation, amountDigits, note) {
                    contributeState = null
                    onGoalChanged()
                }
            }
        )
    }

    deletingGoal?.let { goal ->
        AlertDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Hapus Target Tabungan?") },
            text = { Text("Yakin ingin menghapus target \"${goal.name}\"?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteGoal(goal.id) {
                            deletingGoal = null
                            onGoalChanged()
                        }
                    },
                    enabled = !state.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = FinoraDanger)
                ) {
                    Text(if (state.isMutating) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingGoal = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoal,
    hideBalance: Boolean,
    onDeposit: () -> Unit,
    onWithdraw: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isCompleted = goal.status.equals("completed", ignoreCase = true) || goal.currentAmount >= goal.targetAmount
    val accent = if (isCompleted) FinoraSuccess else FinoraSecondary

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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (isCompleted) "Tercapai" else "${goal.progressPercentage}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (goal.targetDate.isNotBlank()) {
                        Text(
                            text = "Target: ${goal.targetDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus", tint = FinoraDanger)
                    }
                }
            }

            if (goal.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = goal.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (goal.progressPercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = CurrencyFormatter.formatRupiah(goal.currentAmount, hideBalance),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = "dari ${CurrencyFormatter.formatRupiah(goal.targetAmount, hideBalance)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDeposit,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah Dana")
                }
                OutlinedButton(
                    onClick = onWithdraw,
                    enabled = goal.currentAmount > 0L,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tarik")
                }
            }
        }
    }
}

@Composable
private fun GoalEditorDialog(
    title: String,
    initialName: String,
    initialTargetDigits: String,
    initialCurrentDigits: String,
    initialDate: String,
    initialDescription: String,
    isEdit: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, targetDigits: String, currentDigits: String, date: String, desc: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var targetDigits by remember { mutableStateOf(CurrencyFormatter.sanitizeDigits(initialTargetDigits)) }
    var currentDigits by remember { mutableStateOf(CurrencyFormatter.sanitizeDigits(initialCurrentDigits)) }
    var targetDate by remember { mutableStateOf(initialDate) }
    var description by remember { mutableStateOf(initialDescription) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Target") },
                    placeholder = { Text("Contoh: Dana Darurat, Laptop Baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetDigits,
                    onValueChange = { targetDigits = CurrencyFormatter.sanitizeDigits(it) },
                    label = { Text("Nominal Target (Rp)") },
                    prefix = { Text("Rp ") },
                    supportingText = {
                        if (targetDigits.isNotEmpty()) {
                            Text("Rp ${CurrencyFormatter.formatThousandGrouping(targetDigits)}")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isEdit) {
                    OutlinedTextField(
                        value = currentDigits,
                        onValueChange = { currentDigits = CurrencyFormatter.sanitizeDigits(it) },
                        label = { Text("Dana Awal (Opsional)") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (targetDate.isBlank()) "Pilih Tanggal Target (Opsional)" else "Target: $targetDate")
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, targetDigits, currentDigits, targetDate, description) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Batal") }
        }
    )

    if (showDatePicker) {
        FinoraDatePickerDialog(
            initialDateYmd = targetDate.ifBlank { CurrencyFormatter.todayYmd() },
            onDateSelected = { targetDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoal,
    operation: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amountDigits: String, note: String) -> Unit
) {
    var amountDigits by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val isDeposit = operation == "deposit"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDeposit) "Tambah Dana: ${goal.name}" else "Tarik Dana: ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saldo saat ini: ${CurrencyFormatter.formatRupiah(goal.currentAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountDigits,
                    onValueChange = { amountDigits = CurrencyFormatter.sanitizeDigits(it) },
                    label = { Text("Nominal (Rp)") },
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
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Keterangan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amountDigits, note) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Memproses..." else if (isDeposit) "Tambah" else "Tarik")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSaving) { Text("Batal") }
        }
    )
}
