package com.finora.app.presentation.screens.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.domain.model.Account
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class TransferUiState(
    val isLoadingAccounts: Boolean = true,
    val isSubmitting: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val fromAccountId: String = "",
    val toAccountId: String = "",
    val amountDigits: String = "",
    val dateYmd: String = CurrencyFormatter.todayYmd(),
    val description: String = "Transfer antar akun",
    val errorMessage: String? = null,
    val successRefId: String? = null
) {
    val fromAccount: Account? get() = accounts.firstOrNull { it.id == fromAccountId }
    val toAccount: Account? get() = accounts.firstOrNull { it.id == toAccountId }
}

@HiltViewModel
class TransferViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransferUiState())
    val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

    private var pendingIdempotencyKey: String = UUID.randomUUID().toString()

    init {
        loadAccounts()
    }

    fun reloadAccounts() {
        loadAccounts()
    }

    fun selectFromAccount(accountId: String) {
        _uiState.update { state ->
            val nextTo = if (state.toAccountId == accountId) {
                state.accounts.firstOrNull { it.id != accountId }?.id.orEmpty()
            } else {
                state.toAccountId
            }
            state.copy(fromAccountId = accountId, toAccountId = nextTo, errorMessage = null)
        }
    }

    fun selectToAccount(accountId: String) {
        _uiState.update { it.copy(toAccountId = accountId, errorMessage = null) }
    }

    fun swapAccounts() {
        _uiState.update { state ->
            state.copy(
                fromAccountId = state.toAccountId,
                toAccountId = state.fromAccountId,
                errorMessage = null
            )
        }
    }

    fun onAmountChange(raw: String) {
        _uiState.update {
            it.copy(amountDigits = CurrencyFormatter.sanitizeDigits(raw), errorMessage = null)
        }
    }

    fun onDateChange(dateYmd: String) {
        _uiState.update { it.copy(dateYmd = dateYmd, errorMessage = null) }
    }

    fun onDescriptionChange(desc: String) {
        _uiState.update { it.copy(description = desc, errorMessage = null) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, successRefId = null) }
    }

    fun submitTransfer(onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return

        if (state.accounts.size < 2) {
            _uiState.update { it.copy(errorMessage = "Minimal dibutuhkan 2 akun aktif untuk transfer") }
            return
        }
        if (state.fromAccountId.isBlank() || state.toAccountId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Pilih akun asal dan akun tujuan") }
            return
        }
        if (state.fromAccountId == state.toAccountId) {
            _uiState.update { it.copy(errorMessage = "Akun asal dan tujuan tidak boleh sama") }
            return
        }
        val amount = CurrencyFormatter.parseRupiahDigits(state.amountDigits)
        if (amount == null || amount <= 0L) {
            _uiState.update { it.copy(errorMessage = "Nominal transfer harus lebih dari Rp 0") }
            return
        }
        if (!CurrencyFormatter.isValidYmd(state.dateYmd)) {
            _uiState.update { it.copy(errorMessage = "Format tanggal harus YYYY-MM-DD") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            financeRepository.transferFunds(
                fromAccountId = state.fromAccountId,
                toAccountId = state.toAccountId,
                amount = amount,
                date = state.dateYmd.trim(),
                description = state.description.trim().ifBlank { "Transfer antar akun" },
                idempotencyKey = pendingIdempotencyKey
            )
                .onSuccess { refId ->
                    pendingIdempotencyKey = UUID.randomUUID().toString()
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            amountDigits = "",
                            successRefId = refId
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage ?: "Transfer gagal diproses"
                        )
                    }
                }
        }
    }

    private fun loadAccounts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAccounts = true, errorMessage = null) }
            financeRepository.getAccounts(includeInactive = false)
                .onSuccess { list ->
                    val active = list.filter { it.isActive }
                    _uiState.update { state ->
                        val fromId = if (active.any { it.id == state.fromAccountId }) {
                            state.fromAccountId
                        } else {
                            active.firstOrNull()?.id.orEmpty()
                        }
                        val toId = if (active.any { it.id == state.toAccountId && it.id != fromId }) {
                            state.toAccountId
                        } else {
                            active.firstOrNull { it.id != fromId }?.id.orEmpty()
                        }
                        state.copy(
                            isLoadingAccounts = false,
                            accounts = active,
                            fromAccountId = fromId,
                            toAccountId = toId
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAccounts = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat akun"
                        )
                    }
                }
        }
    }
}
