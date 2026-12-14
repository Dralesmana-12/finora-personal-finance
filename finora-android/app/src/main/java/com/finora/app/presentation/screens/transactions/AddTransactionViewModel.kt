package com.finora.app.presentation.screens.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.Category
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class AddTransactionUiState(
    val isLoadingMeta: Boolean = true,
    val isSubmitting: Boolean = false,
    val transactionType: String = "expense", // "expense" | "income"
    val amountDigits: String = "",
    val selectedAccountId: String = "",
    val selectedCategoryId: String = "",
    val dateYmd: String = CurrencyFormatter.todayYmd(),
    val description: String = "",
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val errorMessage: String? = null,
    val metaError: String? = null
) {
    val filteredCategories: List<Category>
        get() = categories.filter { it.type == transactionType && it.isActive }
}

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddTransactionUiState())
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    private var pendingIdempotencyKey: String = UUID.randomUUID().toString()

    init {
        loadFormMetadata()
    }

    fun reloadMetadata() {
        loadFormMetadata()
    }

    fun onTypeChange(type: String) {
        _uiState.update { state ->
            val matchingCategories = state.categories.filter { it.type == type && it.isActive }
            val nextCategoryId = matchingCategories.firstOrNull()?.id.orEmpty()
            state.copy(
                transactionType = type,
                selectedCategoryId = nextCategoryId,
                errorMessage = null
            )
        }
    }

    fun onAmountChange(raw: String) {
        _uiState.update {
            it.copy(
                amountDigits = CurrencyFormatter.sanitizeDigits(raw),
                errorMessage = null
            )
        }
    }

    fun onAddQuickAmount(delta: Long) {
        _uiState.update {
            val current = CurrencyFormatter.parseRupiahDigits(it.amountDigits) ?: 0L
            val next = (current + delta).coerceAtMost(99_999_999_999_999L)
            it.copy(amountDigits = next.toString(), errorMessage = null)
        }
    }

    fun onSelectAccount(accountId: String) {
        _uiState.update { it.copy(selectedAccountId = accountId, errorMessage = null) }
    }

    fun onSelectCategory(categoryId: String) {
        _uiState.update { it.copy(selectedCategoryId = categoryId, errorMessage = null) }
    }

    fun onDateChange(dateYmd: String) {
        _uiState.update { it.copy(dateYmd = dateYmd, errorMessage = null) }
    }

    fun onDescriptionChange(desc: String) {
        _uiState.update { it.copy(description = desc, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun submit(onSuccess: (isOfflinePending: Boolean) -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return

        val amount = CurrencyFormatter.parseRupiahDigits(state.amountDigits)
        if (amount == null || amount <= 0L) {
            _uiState.update { it.copy(errorMessage = "Nominal transaksi harus lebih dari Rp 0") }
            return
        }
        if (state.selectedAccountId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Pilih akun terlebih dahulu atau buat akun baru") }
            return
        }
        if (state.selectedCategoryId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Pilih kategori transaksi terlebih dahulu") }
            return
        }
        if (!CurrencyFormatter.isValidYmd(state.dateYmd)) {
            _uiState.update { it.copy(errorMessage = "Format tanggal harus YYYY-MM-DD") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            financeRepository.createTransaction(
                date = state.dateYmd.trim(),
                type = state.transactionType,
                categoryId = state.selectedCategoryId,
                accountId = state.selectedAccountId,
                amount = amount,
                description = state.description.trim(),
                idempotencyKey = pendingIdempotencyKey
            )
                .onSuccess { created ->
                    pendingIdempotencyKey = UUID.randomUUID().toString()
                    _uiState.update { it.copy(isSubmitting = false) }
                    onSuccess(created.status.equals("pending", ignoreCase = true))
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = err.localizedMessage ?: "Gagal menyimpan transaksi"
                        )
                    }
                }
        }
    }

    private fun loadFormMetadata() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMeta = true, metaError = null) }
            val accountsDeferred = async { financeRepository.getAccounts(includeInactive = false) }
            val categoriesDeferred = async { financeRepository.getCategories(includeInactive = false) }

            val accountsRes = accountsDeferred.await()
            val categoriesRes = categoriesDeferred.await()

            val accounts = accountsRes.getOrElse { emptyList() }.filter { it.isActive }
            val categories = categoriesRes.getOrElse { emptyList() }.filter { it.isActive }
            val failure = accountsRes.exceptionOrNull() ?: categoriesRes.exceptionOrNull()

            _uiState.update { state ->
                val activeAcc = if (accounts.any { it.id == state.selectedAccountId }) {
                    state.selectedAccountId
                } else {
                    accounts.firstOrNull()?.id.orEmpty()
                }
                val matchingCats = categories.filter { it.type == state.transactionType }
                val activeCat = if (matchingCats.any { it.id == state.selectedCategoryId }) {
                    state.selectedCategoryId
                } else {
                    matchingCats.firstOrNull()?.id.orEmpty()
                }
                state.copy(
                    isLoadingMeta = false,
                    accounts = accounts,
                    categories = categories,
                    selectedAccountId = activeAcc,
                    selectedCategoryId = activeCat,
                    metaError = if (accounts.isEmpty() && categories.isEmpty()) failure?.localizedMessage else null
                )
            }
        }
    }
}
