package com.nero.apkbuilder.ui.screens.workspace

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.files.FileNode
import com.nero.apkbuilder.di.ServiceLocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class WorkspaceUiState(
    val currentDir: File = ServiceLocator.fileManagerRepository.rootDirectory(),
    val entries: List<FileNode> = emptyList(),
    val showHidden: Boolean = true,
    val selectedProjectRoot: File? = null,
    val error: String? = null,
    val selectionMode: Boolean = false,
    val selectedPaths: Set<String> = emptySet()
) {
    val allSelected: Boolean
        get() = entries.isNotEmpty() && selectedPaths.size == entries.size
}

class RepoWorkspaceViewModel(app: Application) : AndroidViewModel(app) {

    private val fileManagerRepository = ServiceLocator.fileManagerRepository

    private val _uiState = MutableStateFlow(WorkspaceUiState())
    val uiState: StateFlow<WorkspaceUiState> = _uiState.asStateFlow()

    init {
        loadDirectory(_uiState.value.currentDir)
    }

    fun loadDirectory(dir: File) {
        viewModelScope.launch {
            val entries = fileManagerRepository.listDirectory(dir, _uiState.value.showHidden)
            _uiState.value = _uiState.value.copy(currentDir = dir, entries = entries)
        }
    }

    fun navigateInto(node: FileNode) {
        if (node.isDirectory) loadDirectory(node.file)
    }

    fun navigateUp() {
        _uiState.value.currentDir.parentFile?.let { loadDirectory(it) }
    }

    fun toggleHidden() {
        _uiState.value = _uiState.value.copy(showHidden = !_uiState.value.showHidden)
        loadDirectory(_uiState.value.currentDir)
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            fileManagerRepository.createFolder(_uiState.value.currentDir, name)
                .onFailure { _uiState.value = _uiState.value.copy(error = it.message) }
            loadDirectory(_uiState.value.currentDir)
        }
    }

    fun createNewProjectHere(projectName: String, onReady: (File) -> Unit) {
        viewModelScope.launch {
            val result = fileManagerRepository.createFolder(_uiState.value.currentDir, projectName)
            result.onSuccess { folder ->
                // Seed a minimal scaffold so there is something real to push.
                File(folder, "README.md").writeText("# $projectName\n\nCreated with NERO APK Builder.\n")
                loadDirectory(_uiState.value.currentDir)
                onReady(folder)
            }.onFailure {
                _uiState.value = _uiState.value.copy(error = it.message)
            }
        }
    }

    fun selectAsProjectRoot(dir: File) {
        _uiState.value = _uiState.value.copy(selectedProjectRoot = dir)
    }

    fun delete(node: FileNode) {
        viewModelScope.launch {
            fileManagerRepository.delete(node.file)
            loadDirectory(_uiState.value.currentDir)
        }
    }

    fun rename(node: FileNode, newName: String) {
        viewModelScope.launch {
            fileManagerRepository.rename(node.file, newName)
            loadDirectory(_uiState.value.currentDir)
        }
    }

    /** Enters multi-select mode, seeding the selection with the node that was long-pressed. */
    fun enterSelectionMode(node: FileNode) {
        _uiState.value = _uiState.value.copy(
            selectionMode = true,
            selectedPaths = setOf(node.file.absolutePath)
        )
    }

    fun toggleSelected(node: FileNode) {
        val current = _uiState.value.selectedPaths
        val path = node.file.absolutePath
        val next = if (path in current) current - path else current + path
        _uiState.value = _uiState.value.copy(selectedPaths = next)
    }

    /** Selects every entry in the current directory, or clears the selection if all are already selected. */
    fun toggleSelectAll() {
        val state = _uiState.value
        _uiState.value = if (state.allSelected) {
            state.copy(selectedPaths = emptySet())
        } else {
            state.copy(selectedPaths = state.entries.map { it.file.absolutePath }.toSet())
        }
    }

    fun exitSelectionMode() {
        _uiState.value = _uiState.value.copy(selectionMode = false, selectedPaths = emptySet())
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val state = _uiState.value
            val targets = state.entries.filter { it.file.absolutePath in state.selectedPaths }
            targets.forEach { fileManagerRepository.delete(it.file) }
            _uiState.value = _uiState.value.copy(selectionMode = false, selectedPaths = emptySet())
            loadDirectory(_uiState.value.currentDir)
        }
    }
}
