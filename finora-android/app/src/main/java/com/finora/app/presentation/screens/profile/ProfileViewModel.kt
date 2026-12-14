package com.finora.app.presentation.screens.profile

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finora.app.data.local.preferences.ThemeMode
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.domain.model.ConnectionTestResult
import com.finora.app.domain.model.FinoraUser
import com.finora.app.domain.repository.AuthRepository
import com.finora.app.domain.repository.DashboardRepository
import com.finora.app.domain.usecase.SignInWithGoogleUseCase
import com.finora.app.domain.usecase.TestBackendConnectionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val isTestingConnection: Boolean = false,
    val isInitializingDb: Boolean = false,
    val isSigningIn: Boolean = false,
    val connectionResult: ConnectionTestResult? = null,
    val statusMessage: String? = null,
    val isStatusError: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val preferences: UserPreferencesDataStore,
    private val authRepository: AuthRepository,
    private val dashboardRepository: DashboardRepository,
    private val testBackendConnectionUseCase: TestBackendConnectionUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    val currentUser: StateFlow<FinoraUser?> = authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val gasUrl: StateFlow<String> = preferences.gasWebAppUrlFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val themeMode: StateFlow<ThemeMode> = preferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    fun saveGasUrl(url: String) {
        viewModelScope.launch {
            preferences.setGasWebAppUrl(url)
            _uiState.update { it.copy(statusMessage = "URL Web App tersimpan", isStatusError = false) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun testConnection(urlOverride: String? = null) {
        viewModelScope.launch {
            if (!urlOverride.isNullOrBlank()) {
                preferences.setGasWebAppUrl(urlOverride)
            }
            _uiState.update { it.copy(isTestingConnection = true, statusMessage = null, isStatusError = false) }
            val result = testBackendConnectionUseCase()
            _uiState.update {
                it.copy(
                    isTestingConnection = false,
                    connectionResult = result
                )
            }
        }
    }

    fun initializeRemoteDatabase(urlOverride: String? = null) {
        viewModelScope.launch {
            if (!urlOverride.isNullOrBlank()) {
                preferences.setGasWebAppUrl(urlOverride)
            }
            _uiState.update { it.copy(isInitializingDb = true, statusMessage = null, isStatusError = false) }
            dashboardRepository.initializeRemoteDatabase()
                .onSuccess { msg ->
                    _uiState.update {
                        it.copy(isInitializingDb = false, statusMessage = msg, isStatusError = false)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isInitializingDb = false,
                            statusMessage = err.localizedMessage ?: "Gagal inisialisasi spreadsheet",
                            isStatusError = true
                        )
                    }
                }
        }
    }

    fun signIn(activity: Activity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, statusMessage = null, isStatusError = false) }
            signInWithGoogleUseCase(activity)
                .onSuccess { user ->
                    _uiState.update {
                        it.copy(isSigningIn = false, statusMessage = "Masuk sebagai ${user.email}", isStatusError = false)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSigningIn = false,
                            statusMessage = err.localizedMessage ?: "Gagal masuk Google",
                            isStatusError = true
                        )
                    }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            _uiState.update {
                it.copy(
                    connectionResult = null,
                    statusMessage = "Berhasil keluar dari sesi Google",
                    isStatusError = false
                )
            }
        }
    }
}
