package com.nero.apkbuilder.ui.screens.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.github.GitHubResult
import com.nero.apkbuilder.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AuthUiState {
    object Idle : AuthUiState()
    object Loading : AuthUiState()
    object Success : AuthUiState()
    data class Error(val message: String) : AuthUiState()
}

class GitHubAuthViewModel(app: Application) : AndroidViewModel(app) {

    private val gitHubRepository = ServiceLocator.gitHubRepository
    private val tokenStore = ServiceLocator.tokenStore

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun alreadyAuthenticated(): Boolean = tokenStore.hasToken()

    fun authenticate(personalAccessToken: String) {
        if (personalAccessToken.isBlank()) {
            _uiState.value = AuthUiState.Error("Enter a Personal Access Token")
            return
        }
        _uiState.value = AuthUiState.Loading
        viewModelScope.launch {
            // Temporarily store so AuthInterceptor picks it up for the validation call itself.
            tokenStore.saveToken(personalAccessToken.trim())
            when (val result = gitHubRepository.getAuthenticatedUser()) {
                is GitHubResult.Success -> {
                    tokenStore.saveUsername(result.data.login)
                    _uiState.value = AuthUiState.Success
                }
                is GitHubResult.ApiError -> {
                    tokenStore.clear()
                    _uiState.value = AuthUiState.Error("GitHub rejected the token (HTTP ${result.code}). Check scopes: repo, workflow.")
                }
                is GitHubResult.NetworkError -> {
                    tokenStore.clear()
                    _uiState.value = AuthUiState.Error("Network error: ${result.throwable.message}")
                }
            }
        }
    }
}
