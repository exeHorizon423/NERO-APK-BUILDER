package com.nero.apkbuilder.ui.screens.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.github.GitHubResult
import com.nero.apkbuilder.data.github.dto.RepoDto
import com.nero.apkbuilder.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val repos: List<RepoDto> = emptyList(),
    val error: String? = null,
    val username: String? = null,
    val isCreatingRepo: Boolean = false
)

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val gitHubRepository = ServiceLocator.gitHubRepository
    private val tokenStore = ServiceLocator.tokenStore

    private val _uiState = MutableStateFlow(HomeUiState(username = tokenStore.getUsername()))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = gitHubRepository.listAllRepos()) {
                is GitHubResult.Success -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, repos = result.data)
                }
                is GitHubResult.ApiError -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = "GitHub error ${result.code}: ${result.message}")
                }
                is GitHubResult.NetworkError -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = "Network error: ${result.throwable.message}")
                }
            }
        }
    }

    fun createRepo(name: String, description: String?, private: Boolean, onCreated: (RepoDto) -> Unit) {
        _uiState.value = _uiState.value.copy(isCreatingRepo = true)
        viewModelScope.launch {
            when (val result = gitHubRepository.createRepo(name, description, private)) {
                is GitHubResult.Success -> {
                    _uiState.value = _uiState.value.copy(isCreatingRepo = false)
                    refresh()
                    onCreated(result.data)
                }
                is GitHubResult.ApiError -> {
                    _uiState.value = _uiState.value.copy(isCreatingRepo = false, error = "Failed to create repo: ${result.message}")
                }
                is GitHubResult.NetworkError -> {
                    _uiState.value = _uiState.value.copy(isCreatingRepo = false, error = "Network error: ${result.throwable.message}")
                }
            }
        }
    }

    fun disconnect() {
        tokenStore.clear()
    }
}
