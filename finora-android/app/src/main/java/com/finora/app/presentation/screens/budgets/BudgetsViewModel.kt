package com.finora.app.presentation.screens.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.Category
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class BudgetsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val month: Int = LocalDate.now().monthValue,
    val year: Int = LocalDate.now().year,
    val budgets: List<BudgetSummaryItem> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    val availableCategoriesForCreate: List<Category>
        get() {
            val usedIds = budgets.map { it.categoryId }.toSet()
            return expenseCategories.filter { it.isActive && !usedIds.contains(it.id) }
        }
}

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository,
    preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(BudgetsUiState())
    val uiState: StateFlow<BudgetsUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadBudgets()
    }

    fun previousMonth() {
        _uiState.update {
            if (it.month == 1) it.copy(month = 12, year = it.year - 1)
            else it.copy(month = it.month - 1)
        }
        loadBudgets(isRefresh = true)
    }

    fun nextMonth() {
        _uiState.update {
            if (it.month == 12) it.copy(month = 1, year = it.year + 1)
            else it.copy(month = it.month + 1)
        }
        loadBudgets(isRefresh = true)
    }

    fun refresh() {
        loadBudgets(isRefresh = true)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun createBudget(categoryId: String, amountInput: String, onSuccess: () -> Unit) {
        if (categoryId.isBlank()) {
            _uiState.update { it.copy(feedbackMessage = "Pilih kategori terlebih dahulu") }
            return
        }
        val amount = CurrencyFormatter.parseRupiahDigits(amountInput)
        if (amount == null || amount <= 0L) {
            _uiState.update { it.copy(feedbackMessage = "Nominal anggaran harus lebih dari Rp 0") }
            return
        }
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.createBudget(categoryId, amount, state.month, state.year)
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = "Anggaran berhasil disimpan") }
                    onSuccess()
                    loadBudgets(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menyimpan anggaran"
                        )
                    }
                }
        }
    }

    fun updateBudget(budgetId: String, amountInput: String, onSuccess: () -> Unit) {
        val amount = CurrencyFormatter.parseRupiahDigits(amountInput)
        if (amount == null || amount <= 0L) {
            _uiState.update { it.copy(feedbackMessage = "Nominal anggaran harus lebih dari Rp 0") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.updateBudget(budgetId, amount)
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = "Anggaran diperbarui") }
                    onSuccess()
                    loadBudgets(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal memperbarui anggaran"
                        )
                    }
                }
        }
    }

    fun deleteBudget(budgetId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.deleteBudget(budgetId)
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = "Anggaran dihapus") }
                    onSuccess()
                    loadBudgets(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menghapus anggaran"
                        )
                    }
                }
        }
    }

    private fun loadBudgets(isRefresh: Boolean = false) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.budgets.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            val budgetsDeferred = async { financeRepository.getBudgets(state.month, state.year) }
            val catsDeferred = async { financeRepository.getCategories(type = "expense", includeInactive = false) }

            val categories = catsDeferred.await().getOrDefault(_uiState.value.expenseCategories)
            budgetsDeferred.await()
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            budgets = list,
                            expenseCategories = categories,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            expenseCategories = categories,
                            errorMessage = err.localizedMessage ?: "Gagal memuat anggaran"
                        )
                    }
                }
        }
    }
}
