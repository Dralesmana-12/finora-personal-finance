package com.finora.app.presentation.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.dao.PendingOperationDao
import com.finora.app.data.local.preferences.ThemeMode
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinoraUser
import com.finora.app.domain.model.TransactionFilter
import com.finora.app.domain.repository.AuthRepository
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.ExportFormat
import com.finora.app.utils.ReportExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val isSyncing: Boolean = false,
    val isReconciling: Boolean = false,
    val isBackingUp: Boolean = false,
    val isClearingCache: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferencesDataStore,
    private val financeRepository: FinanceRepository,
    authRepository: AuthRepository,
    pendingOperationDao: PendingOperationDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val themeMode: StateFlow<ThemeMode> = preferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val lastSyncEpochMs: StateFlow<Long> = preferences.lastSyncEpochMsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val pendingSyncCount: StateFlow<Int> = pendingOperationDao.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val currentUser: StateFlow<FinoraUser?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setHideBalance(hide: Boolean) {
        viewModelScope.launch {
            preferences.setHideBalance(hide)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun syncNow(onSynced: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, statusMessage = null) }
            financeRepository.syncPendingTransactions()
                .onSuccess { count ->
                    preferences.updateLastSync(System.currentTimeMillis())
                    val msg = if (count > 0) {
                        "$count transaksi offline berhasil disinkronkan"
                    } else {
                        "Semua data sudah sinkron dengan Google Sheets"
                    }
                    _uiState.update { it.copy(isSyncing = false, statusMessage = msg) }
                    onSynced()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = err.localizedMessage ?: "Sinkronisasi gagal"
                        )
                    }
                }
        }
    }

    fun reconcileTransfers(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isReconciling = true, statusMessage = null) }
            financeRepository.reconcilePendingTransfers()
                .onSuccess { count ->
                    val msg = if (count > 0) {
                        "$count entri transfer menggantung direkonsiliasi (void)"
                    } else {
                        "Tidak ada transfer menggantung yang perlu direkonsiliasi"
                    }
                    _uiState.update { it.copy(isReconciling = false, statusMessage = msg) }
                    onDone()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isReconciling = false,
                            statusMessage = err.localizedMessage ?: "Rekonsiliasi gagal"
                        )
                    }
                }
        }
    }

    fun exportFullBackup(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBackingUp = true, statusMessage = null) }
            val reportRes = financeRepository.getFinancialReports(DateFilter.THIS_YEAR)
            val txRes = financeRepository.getTransactionsFiltered(
                page = 1,
                pageSize = 100,
                filter = TransactionFilter()
            )
            reportRes.onSuccess { report ->
                val txs = txRes.getOrNull()?.transactions.orEmpty()
                ReportExporter.exportAndShare(context, ExportFormat.CSV, report, txs)
                    .onSuccess { file ->
                        _uiState.update {
                            it.copy(isBackingUp = false, statusMessage = "Backup ${file.name} siap disimpan/dibagikan")
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(isBackingUp = false, statusMessage = err.localizedMessage ?: "Gagal membuat backup")
                        }
                    }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBackingUp = false, statusMessage = err.localizedMessage ?: "Gagal mengambil data backup")
                }
            }
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearingCache = true, statusMessage = null) }
            financeRepository.clearLocalCache()
            _uiState.update {
                it.copy(
                    isClearingCache = false,
                    statusMessage = "Cache lokal dibersihkan. Tarik layar Home untuk memuat ulang."
                )
            }
        }
    }
}
