package com.finora.app.presentation.screens.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.domain.model.Category
import com.finora.app.domain.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoriesUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val selectedType: String = "expense", // "expense" | "income"
    val categories: List<Category> = emptyList(),
    val errorMessage: String? = null,
    val feedbackMessage: String? = null
)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoriesUiState())
    val uiState: StateFlow<CategoriesUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
    }

    fun selectType(type: String) {
        _uiState.update { it.copy(selectedType = type) }
    }

    fun refresh() {
        loadCategories(isRefresh = true)
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun createCategory(
        name: String,
        type: String,
        colorHex: String,
        icon: String,
        onSuccess: () -> Unit
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(feedbackMessage = "Nama kategori wajib diisi") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.createCategory(trimmed, type, colorHex, icon)
                .onSuccess { created ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = "Kategori \"${created.name}\" ditambahkan"
                        )
                    }
                    onSuccess()
                    loadCategories(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menambah kategori"
                        )
                    }
                }
        }
    }

    fun updateCategory(
        categoryId: String,
        name: String,
        colorHex: String,
        icon: String,
        isActive: Boolean,
        onSuccess: () -> Unit
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(feedbackMessage = "Nama kategori wajib diisi") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.updateCategory(categoryId, trimmed, colorHex, icon, isActive)
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = "Kategori \"${updated.name}\" diperbarui"
                        )
                    }
                    onSuccess()
                    loadCategories(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal memperbarui kategori"
                        )
                    }
                }
        }
    }

    fun deleteCategory(categoryId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, feedbackMessage = null) }
            financeRepository.deleteCategory(categoryId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isMutating = false, feedbackMessage = "Kategori dihapus")
                    }
                    onSuccess()
                    loadCategories(isRefresh = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            feedbackMessage = err.localizedMessage ?: "Gagal menghapus kategori"
                        )
                    }
                }
        }
    }

    private fun loadCategories(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.categories.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            financeRepository.getCategories(type = null, includeInactive = true)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            categories = list,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.localizedMessage ?: "Gagal memuat kategori"
                        )
                    }
                }
        }
    }
}
