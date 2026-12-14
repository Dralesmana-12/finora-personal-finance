package com.finora.app.presentation.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WorkOutline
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finora.app.domain.model.Category
import com.finora.app.presentation.components.EmptyStateView
import com.finora.app.presentation.components.ErrorStateView
import com.finora.app.presentation.components.LoadingStateView
import com.finora.app.presentation.components.parseHexColor
import com.finora.app.presentation.theme.FinoraDanger
import com.finora.app.presentation.theme.FinoraSecondary

private val CATEGORY_COLORS = listOf(
    "#2563EB", "#16A34A", "#DC2626", "#D97706",
    "#9333EA", "#0D9488", "#EC4899", "#475569"
)

private val CATEGORY_ICONS = listOf(
    "restaurant" to "Makan",
    "directions_car" to "Transport",
    "shopping_bag" to "Belanja",
    "receipt" to "Tagihan",
    "home" to "Rumah",
    "payments" to "Gaji",
    "work" to "Kerja",
    "savings" to "Tabungan",
    "favorite" to "Kesehatan",
    "school" to "Edukasi",
    "movie" to "Hiburan",
    "category" to "Lainnya"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }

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
                title = { Text("Kelola Kategori") },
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
                Icon(Icons.Outlined.Add, contentDescription = "Tambah Kategori")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val selectedTabIndex = if (state.selectedType == "expense") 0 else 1
            TabRow(selectedTabIndex = selectedTabIndex) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { viewModel.selectType("expense") },
                    text = { Text("Pengeluaran") }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { viewModel.selectType("income") },
                    text = { Text("Pemasukan") }
                )
            }

            when {
                state.isLoading -> LoadingStateView("Memuat kategori...")
                state.categories.isEmpty() && state.errorMessage != null -> ErrorStateView(
                    message = state.errorMessage ?: "Gagal memuat kategori",
                    onRetry = { viewModel.refresh() }
                )
                else -> {
                    val filtered = state.categories.filter { it.type == state.selectedType }
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (filtered.isEmpty()) {
                                item {
                                    EmptyStateView(
                                        title = "Belum ada kategori",
                                        subtitle = "Tekan tombol + di kanan bawah untuk menambahkan kategori."
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { cat ->
                                    CategoryCard(
                                        category = cat,
                                        onEdit = { editingCategory = cat },
                                        onDelete = { deletingCategory = cat }
                                    )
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
        CategoryEditorDialog(
            title = "Tambah Kategori",
            initialName = "",
            initialType = state.selectedType,
            initialColor = "#2563EB",
            initialIcon = "category",
            initialIsActive = true,
            isEdit = false,
            isSaving = state.isMutating,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, type, color, icon, _ ->
                viewModel.createCategory(name, type, color, icon) {
                    showCreateDialog = false
                }
            }
        )
    }

    editingCategory?.let { cat ->
        CategoryEditorDialog(
            title = "Edit Kategori",
            initialName = cat.name,
            initialType = cat.type,
            initialColor = cat.colorHex,
            initialIcon = cat.icon,
            initialIsActive = cat.isActive,
            isEdit = true,
            isSaving = state.isMutating,
            onDismiss = { editingCategory = null },
            onConfirm = { name, _, color, icon, isActive ->
                viewModel.updateCategory(cat.id, name, color, icon, isActive) {
                    editingCategory = null
                }
            }
        )
    }

    deletingCategory?.let { cat ->
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            title = { Text("Hapus Kategori?") },
            text = {
                Text("Yakin ingin menghapus kategori \"${cat.name}\"? Kategori yang sudah dipakai pada transaksi atau anggaran tidak dapat dihapus.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCategory(cat.id) {
                            deletingCategory = null
                        }
                    },
                    enabled = !state.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = FinoraDanger)
                ) {
                    Text(if (state.isMutating) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = parseHexColor(category.colorHex, FinoraSecondary)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconVector(category.icon),
                    contentDescription = category.name,
                    tint = badgeColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (category.type == "income") "Pemasukan" else "Pengeluaran",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!category.isActive) {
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
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit Kategori")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus Kategori", tint = FinoraDanger)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorDialog(
    title: String,
    initialName: String,
    initialType: String,
    initialColor: String,
    initialIcon: String,
    initialIsActive: Boolean,
    isEdit: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: String, color: String, icon: String, isActive: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType) }
    var colorHex by remember { mutableStateOf(initialColor.ifBlank { "#2563EB" }) }
    var icon by remember { mutableStateOf(initialIcon.ifBlank { "category" }) }
    var isActive by remember { mutableStateOf(initialIsActive) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Kategori") },
                    placeholder = { Text("Contoh: Kopi & Camilan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!isEdit) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == "expense",
                            onClick = { type = "expense" },
                            label = { Text("Pengeluaran") }
                        )
                        FilterChip(
                            selected = type == "income",
                            onClick = { type = "income" },
                            label = { Text("Pemasukan") }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Kategori Aktif", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }

                Column {
                    Text(
                        text = "Warna",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CATEGORY_COLORS.forEach { hex ->
                            val selected = colorHex.equals(hex, ignoreCase = true)
                            val swatch = parseHexColor(hex)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 3.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                        } else Modifier
                                    )
                                    .clickable { colorHex = hex }
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = "Ikon",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CATEGORY_ICONS.forEach { (key, label) ->
                            FilterChip(
                                selected = icon == key,
                                onClick = { icon = key },
                                leadingIcon = {
                                    Icon(
                                        imageVector = categoryIconVector(key),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, type, colorHex, icon, isActive) },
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

fun categoryIconVector(iconName: String): ImageVector = when (iconName.lowercase()) {
    "restaurant", "food", "utensils" -> Icons.Outlined.Restaurant
    "directions_car", "transport", "car" -> Icons.Outlined.DirectionsCar
    "shopping_bag", "shopping" -> Icons.Outlined.ShoppingBag
    "receipt", "bill", "utilities" -> Icons.Outlined.ReceiptLong
    "home", "house" -> Icons.Outlined.Home
    "payments", "salary", "cash" -> Icons.Outlined.Payments
    "work", "briefcase", "business" -> Icons.Outlined.WorkOutline
    "savings", "investment" -> Icons.Outlined.Savings
    "favorite", "health" -> Icons.Outlined.FavoriteBorder
    "school", "education" -> Icons.Outlined.School
    "movie", "entertainment" -> Icons.Outlined.Movie
    else -> Icons.Outlined.Category
}
