package com.finora.app.presentation.screens.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinancialReport
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionFilter
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.CurrencyFormatter
import com.finora.app.utils.ExportFormat
import com.finora.app.utils.ReportExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReportsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isExporting: Boolean = false,
    val selectedPeriod: DateFilter = DateFilter.THIS_MONTH,
    val customStartDate: String = CurrencyFormatter.todayYmd(),
    val customEndDate: String = CurrencyFormatter.todayYmd(),
    val report: FinancialReport? = null,
    val transactions: List<Transaction> = emptyList(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository,
    preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadReport()
    }

    fun selectPeriod(period: DateFilter) {
        _uiState.update { it.copy(selectedPeriod = period) }
        loadReport(isRefresh = true)
    }

    fun applyCustomRange(startDate: String, endDate: String) {
        _uiState.update {
            it.copy(
                selectedPeriod = DateFilter.CUSTOM,
                customStartDate = startDate,
                customEndDate = endDate
            )
        }
        loadReport(isRefresh = true)
    }

    fun refresh() {
        loadReport(isRefresh = true)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun exportReport(context: Context, format: ExportFormat) {
        val report = _uiState.value.report ?: return
        if (_uiState.value.isExporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, feedbackMessage = null) }
            val txResult = financeRepository.getTransactionsFiltered(
                page = 1,
                pageSize = 100,
                filter = TransactionFilter(
                    startDate = report.startDate.ifBlank { null },
                    endDate = report.endDate.ifBlank { null }
                )
            )
            val txList = txResult.getOrNull()?.transactions ?: _uiState.value.transactions

            ReportExporter.exportAndShare(context, format, report, txList)
                .onSuccess { file ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            feedbackMessage = "File ${file.name} siap dibagikan"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal mengekspor laporan"
                        )
                    }
                }
        }
    }

    private fun loadReport(isRefresh: Boolean = false) {
        val state = _uiState.value
        val start = if (state.selectedPeriod == DateFilter.CUSTOM) state.customStartDate else null
        val end = if (state.selectedPeriod == DateFilter.CUSTOM) state.customEndDate else null

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.report == null,
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }

            val reportDeferred = async {
                financeRepository.getFinancialReports(state.selectedPeriod, start, end)
            }
            reportDeferred.await()
                .onSuccess { report ->
                    val txList = financeRepository.getTransactionsFiltered(
                        page = 1,
                        pageSize = 50,
                        filter = TransactionFilter(
                            startDate = report.startDate.ifBlank { null },
                            endDate = report.endDate.ifBlank { null }
                        )
                    ).getOrNull()?.transactions.orEmpty()

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            report = report,
                            transactions = txList,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat laporan keuangan"
                        )
                    }
                }
        }
    }
}
