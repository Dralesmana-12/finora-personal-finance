package com.finora.app.presentation.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.dao.PendingOperationDao
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.DashboardSummary
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.domain.usecase.GetDashboardUseCase
import com.finora.app.utils.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val selectedPeriod: DateFilter = DateFilter.THIS_MONTH,
    val summary: DashboardSummary? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getDashboardUseCase: GetDashboardUseCase,
    private val financeRepository: FinanceRepository,
    private val preferences: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    pendingOperationDao: PendingOperationDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val pendingSyncCount: StateFlow<Int> = pendingOperationDao.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        loadDashboard(DateFilter.THIS_MONTH)
    }

    fun onSelectPeriod(period: DateFilter) {
        if (period == DateFilter.CUSTOM) {
            return
        }
        _uiState.update { it.copy(selectedPeriod = period) }
        loadDashboard(period)
    }

    fun refresh() {
        loadDashboard(_uiState.value.selectedPeriod, isRefresh = true)
    }

    fun toggleHideBalance() {
        viewModelScope.launch {
            preferences.setHideBalance(!hideBalance.value)
        }
    }

    private fun loadDashboard(period: DateFilter, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.summary == null,
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            if (networkMonitor.isCurrentlyOnline()) {
                financeRepository.syncPendingTransactions()
            }
            getDashboardUseCase(period)
                .onSuccess { summary ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            summary = summary,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat data dashboard"
                        )
                    }
                }
        }
    }
}
