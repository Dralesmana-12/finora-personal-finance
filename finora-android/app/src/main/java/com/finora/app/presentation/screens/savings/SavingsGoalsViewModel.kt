package com.finora.app.presentation.screens.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SavingsGoalsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val goals: List<SavingsGoal> = emptyList(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class SavingsGoalsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository,
    preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SavingsGoalsUiState())
    val uiState: StateFlow<SavingsGoalsUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadGoals()
    }

    fun refresh() {
        loadGoals(isRefresh = true)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun createGoal(
        name: String,
        targetDigits: String,
        initialDigits: String,
        targetDate: String,
        description: String,
        onSuccess: () -> Unit
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(feedbackMessage = "Nama target tabungan wajib diisi") }
            return
        }
        val target = CurrencyFormatter.parseRupiahDigits(targetDigits)
        if (target == null || target <= 0L) {
            _uiState.update { it.copy(feedbackMessage = "Nominal target harus lebih dari Rp 0") }
            return
        }
        val initial = if (initialDigits.isBlank()) 0L else (CurrencyFormatter.parseRupiahDigits(initialDigits) ?: 0L)
        if (targetDate.isNotBlank() && !CurrencyFormatter.isValidYmd(targetDate)) {
            _uiState.update { it.copy(feedbackMessage = "Format tanggal target harus YYYY-MM-DD") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.createSavingsGoal(trimmedName, target, initial, targetDate.trim(), description.trim())
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = "Target \"$trimmedName\" dibuat") }
                    onSuccess()
                    loadGoals(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal membuat target tabungan"
                        )
                    }
                }
        }
    }

    fun updateGoal(
        goalId: String,
        name: String,
        targetDigits: String,
        targetDate: String,
        description: String,
        onSuccess: () -> Unit
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update { it.copy(feedbackMessage = "Nama target wajib diisi") }
            return
        }
        val target = CurrencyFormatter.parseRupiahDigits(targetDigits)
        if (target == null || target <= 0L) {
            _uiState.update { it.copy(feedbackMessage = "Nominal target harus lebih dari Rp 0") }
            return
        }
        if (targetDate.isNotBlank() && !CurrencyFormatter.isValidYmd(targetDate)) {
            _uiState.update { it.copy(feedbackMessage = "Tanggal target tidak valid") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.updateSavingsGoal(goalId, trimmedName, target, targetDate.trim(), description.trim())
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = "Target tabungan diperbarui") }
                    onSuccess()
                    loadGoals(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal memperbarui target tabungan"
                        )
                    }
                }
        }
    }

    fun contributeGoal(
        goalId: String,
        operation: String, // "deposit" | "withdraw"
        amountDigits: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        val amount = CurrencyFormatter.parseRupiahDigits(amountDigits)
        if (amount == null || amount <= 0L) {
            _uiState.update { it.copy(feedbackMessage = "Nominal harus lebih dari Rp 0") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.contributeSavingsGoal(goalId, operation, amount, note.trim())
                .onSuccess {
                    val label = if (operation == "deposit") "Dana ditambahkan" else "Dana ditarik"
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = label) }
                    onSuccess()
                    loadGoals(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal memperbarui dana tabungan"
                        )
                    }
                }
        }
    }

    fun deleteGoal(goalId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.deleteSavingsGoal(goalId)
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false, feedbackMessage = "Target tabungan dihapus") }
                    onSuccess()
                    loadGoals(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menghapus target tabungan"
                        )
                    }
                }
        }
    }

    private fun loadGoals(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.goals.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            financeRepository.getSavingsGoals()
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            goals = list,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat target tabungan"
                        )
                    }
                }
        }
    }
}
