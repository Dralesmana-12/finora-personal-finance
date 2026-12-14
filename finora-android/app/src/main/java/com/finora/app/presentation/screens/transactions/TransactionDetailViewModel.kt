package com.finora.app.presentation.screens.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.CurrencyFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionDetailUiState(
    val isLoading: Boolean = true,
    val isMutating: Boolean = false,
    val isEditing: Boolean = false,
    val transaction: Transaction? = null,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val editType: String = "expense",
    val editAmountDigits: String = "",
    val editAccountId: String = "",
    val editCategoryId: String = "",
    val editDateYmd: String = "",
    val editDescription: String = "",
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
) {
    val isTransfer: Boolean
        get() = transaction?.type == TransactionType.TRANSFER_IN || transaction?.type == TransactionType.TRANSFER_OUT

    val editableCategories: List<Category>
        get() = categories.filter { it.type == editType && it.isActive }
}

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val transactionId: String = savedStateHandle["transactionId"] ?: ""

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    val uiState: StateFlow<TransactionDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun reload() {
        loadDetail()
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun startEditing() {
        val tx = _uiState.value.transaction ?: return
        if (_uiState.value.isTransfer) return
        _uiState.update {
            it.copy(
                isEditing = true,
                editType = tx.type.apiValue,
                editAmountDigits = tx.amount.toString(),
                editAccountId = tx.accountId,
                editCategoryId = tx.categoryId,
                editDateYmd = tx.date,
                editDescription = tx.description,
                feedbackMessage = null
            )
        }
    }

    fun cancelEditing() {
        _uiState.update { it.copy(isEditing = false, feedbackMessage = null) }
    }

    fun onEditTypeChange(type: String) {
        _uiState.update { state ->
            val cats = state.categories.filter { it.type == type && it.isActive }
            val nextCat = if (cats.any { it.id == state.editCategoryId }) state.editCategoryId else cats.firstOrNull()?.id.orEmpty()
            state.copy(editType = type, editCategoryId = nextCat)
        }
    }

    fun onEditAmountChange(raw: String) {
        _uiState.update { it.copy(editAmountDigits = CurrencyFormatter.sanitizeDigits(raw)) }
    }

    fun onEditAccountChange(accountId: String) {
        _uiState.update { it.copy(editAccountId = accountId) }
    }

    fun onEditCategoryChange(categoryId: String) {
        _uiState.update { it.copy(editCategoryId = categoryId) }
    }

    fun onEditDateChange(dateYmd: String) {
        _uiState.update { it.copy(editDateYmd = dateYmd) }
    }

    fun onEditDescriptionChange(desc: String) {
        _uiState.update { it.copy(editDescription = desc) }
    }

    fun saveEdit(onSaved: () -> Unit) {
        val state = _uiState.value
        val tx = state.transaction ?: return
        if (state.isMutating) return

        val amount = CurrencyFormatter.parseRupiahDigits(state.editAmountDigits)
        if (amount == null || amount <= 0L) {
            _uiState.update { it.copy(feedbackMessage = "Nominal harus lebih dari Rp 0") }
            return
        }
        if (state.editAccountId.isBlank() || state.editCategoryId.isBlank()) {
            _uiState.update { it.copy(feedbackMessage = "Akun dan kategori wajib dipilih") }
            return
        }
        if (!CurrencyFormatter.isValidYmd(state.editDateYmd)) {
            _uiState.update { it.copy(feedbackMessage = "Tanggal tidak valid") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.updateTransaction(
                transactionId = tx.id,
                date = state.editDateYmd.trim(),
                type = state.editType,
                categoryId = state.editCategoryId,
                accountId = state.editAccountId,
                amount = amount,
                description = state.editDescription.trim()
            )
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            isEditing = false,
                            transaction = updated,
                            feedbackMessage = "Transaksi berhasil diperbarui"
                        )
                    }
                    onSaved()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal memperbarui transaksi"
                        )
                    }
                }
        }
    }

    fun deleteTransaction(onDeleted: () -> Unit) {
        val tx = _uiState.value.transaction ?: return
        if (_uiState.value.isMutating) return

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.deleteTransaction(tx.id)
                .onSuccess {
                    _uiState.update { it.copy(isMutating = false) }
                    onDeleted()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menghapus transaksi"
                        )
                    }
                }
        }
    }

    private fun loadDetail() {
        if (transactionId.isBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "ID transaksi tidak ditemukan") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val txDeferred = async { financeRepository.getTransactionDetail(transactionId) }
            val accDeferred = async { financeRepository.getAccounts(includeInactive = true) }
            val catDeferred = async { financeRepository.getCategories(includeInactive = true) }

            val accounts = accDeferred.await().getOrDefault(emptyList())
            val categories = catDeferred.await().getOrDefault(emptyList())
            txDeferred.await()
                .onSuccess { tx ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            transaction = tx,
                            accounts = accounts,
                            categories = categories,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            accounts = accounts,
                            categories = categories,
                            errorMessage = err.localizedMessage ?: "Gagal memuat detail transaksi"
                        )
                    }
                }
        }
    }
}
