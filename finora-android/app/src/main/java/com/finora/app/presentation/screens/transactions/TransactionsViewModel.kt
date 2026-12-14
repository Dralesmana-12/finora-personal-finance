package com.finora.app.presentation.screens.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionFilter
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.NetworkMonitor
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

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val filter: TransactionFilter = TransactionFilter(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val totalItems: Int = 0,
    val isFromCache: Boolean = false,
    val errorMessage: String? = null
) {
    val hasMore: Boolean get() = currentPage < totalPages
    val accountMap: Map<String, Account> get() = accounts.associateBy { it.id }
    val categoryMap: Map<String, Category> get() = categories.associateBy { it.id }
}

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository,
    preferences: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionsUiState())
    val uiState: StateFlow<TransactionsUiState> = _uiState.asStateFlow()

    val hideBalance: StateFlow<Boolean> = preferences.hideBalanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    init {
        refresh()
    }

    fun refresh() {
        loadMetadataAndFirstPage(isRefresh = _uiState.value.transactions.isNotEmpty())
    }

    fun updateQuery(query: String) {
        _uiState.update { it.copy(filter = it.filter.copy(query = query)) }
        loadPage(page = 1, append = false, isRefresh = true)
    }

    fun selectTypeFilter(type: String?) {
        _uiState.update { it.copy(filter = it.filter.copy(transactionType = type)) }
        loadPage(page = 1, append = false, isRefresh = true)
    }

    fun selectAccountFilter(accountId: String?) {
        _uiState.update { it.copy(filter = it.filter.copy(accountId = accountId)) }
        loadPage(page = 1, append = false, isRefresh = true)
    }

    fun selectCategoryFilter(categoryId: String?) {
        _uiState.update { it.copy(filter = it.filter.copy(categoryId = categoryId)) }
        loadPage(page = 1, append = false, isRefresh = true)
    }

    fun setDateRange(startDate: String?, endDate: String?) {
        _uiState.update { it.copy(filter = it.filter.copy(startDate = startDate, endDate = endDate)) }
        loadPage(page = 1, append = false, isRefresh = true)
    }

    fun resetFilters() {
        _uiState.update { it.copy(filter = TransactionFilter()) }
        loadPage(page = 1, append = false, isRefresh = true)
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoadingMore || !state.hasMore) return
        loadPage(page = state.currentPage + 1, append = true, isRefresh = false)
    }

    private fun loadMetadataAndFirstPage(isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.transactions.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            if (networkMonitor.isCurrentlyOnline()) {
                financeRepository.syncPendingTransactions()
            }
            val accDeferred = async { financeRepository.getAccounts(includeInactive = true) }
            val catDeferred = async { financeRepository.getCategories(includeInactive = true) }
            val txDeferred = async {
                financeRepository.getTransactionsFiltered(
                    page = 1,
                    pageSize = 25,
                    filter = _uiState.value.filter
                )
            }

            val accounts = accDeferred.await().getOrDefault(_uiState.value.accounts)
            val categories = catDeferred.await().getOrDefault(_uiState.value.categories)
            txDeferred.await()
                .onSuccess { pageData ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            transactions = pageData.transactions,
                            accounts = accounts,
                            categories = categories,
                            currentPage = pageData.page,
                            totalPages = pageData.totalPages,
                            totalItems = pageData.totalItems,
                            isFromCache = pageData.isFromCache,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            accounts = accounts,
                            categories = categories,
                            errorMessage = err.localizedMessage ?: "Gagal memuat transaksi"
                        )
                    }
                }
        }
    }

    private fun loadPage(page: Int, append: Boolean, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !append && !isRefresh && it.transactions.isEmpty(),
                    isRefreshing = isRefresh,
                    isLoadingMore = append,
                    errorMessage = null
                )
            }
            financeRepository.getTransactionsFiltered(
                page = page,
                pageSize = 25,
                filter = _uiState.value.filter
            )
                .onSuccess { pageData ->
                    _uiState.update {
                        val merged = if (append) {
                            (it.transactions + pageData.transactions).distinctBy { tx -> tx.id }
                        } else {
                            pageData.transactions
                        }
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            transactions = merged,
                            currentPage = pageData.page,
                            totalPages = pageData.totalPages,
                            totalItems = pageData.totalItems,
                            isFromCache = pageData.isFromCache,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat transaksi"
                        )
                    }
                }
        }
    }
}
