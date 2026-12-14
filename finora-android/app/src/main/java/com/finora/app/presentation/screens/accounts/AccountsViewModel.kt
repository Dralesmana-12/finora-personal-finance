package com.finora.app.presentation.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.Account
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

data class AccountsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val isFeedbackError: Boolean = false
)

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository,
    preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountsUiState())
    val uiState: StateFlow<AccountsUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadAccounts()
    }

    fun refresh() {
        loadAccounts(isRefresh = true)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun createAccount(name: String, type: String, initialBalanceInput: String, onSuccess: () -> Unit) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update {
                it.copy(feedbackMessage = "Nama akun wajib diisi", isFeedbackError = true)
            }
            return
        }
        val initialBalance = if (initialBalanceInput.isBlank()) {
            0L
        } else {
            CurrencyFormatter.parseRupiahDigits(initialBalanceInput) ?: run {
                _uiState.update {
                    it.copy(feedbackMessage = "Saldo awal harus berupa angka valid", isFeedbackError = true)
                }
                return
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.createAccount(trimmedName, type, initialBalance)
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = "Akun \"${created.name}\" berhasil ditambahkan",
                            isFeedbackError = false
                        )
                    }
                    onSuccess()
                    loadAccounts(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal membuat akun",
                            isFeedbackError = true
                        )
                    }
                }
        }
    }

    fun updateAccount(
        accountId: String,
        name: String,
        type: String,
        isActive: Boolean,
        onSuccess: () -> Unit
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _uiState.update {
                it.copy(feedbackMessage = "Nama akun wajib diisi", isFeedbackError = true)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.updateAccount(accountId, trimmedName, type, isActive)
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = "Akun \"${updated.name}\" diperbarui",
                            isFeedbackError = false
                        )
                    }
                    onSuccess()
                    loadAccounts(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal memperbarui akun",
                            isFeedbackError = true
                        )
                    }
                }
        }
    }

    fun toggleAccountActive(account: Account) {
        updateAccount(
            accountId = account.id,
            name = account.name,
            type = account.type,
            isActive = !account.isActive,
            onSuccess = {}
        )
    }

    fun deleteAccount(accountId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.deleteAccount(accountId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = "Akun berhasil dihapus",
                            isFeedbackError = false
                        )
                    }
                    onSuccess()
                    loadAccounts(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menghapus akun",
                            isFeedbackError = true
                        )
                    }
                }
        }
    }

    private fun loadAccounts(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.accounts.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            financeRepository.getAccounts(includeInactive = true)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            accounts = list,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat daftar akun"
                        )
                    }
                }
        }
    }
}
