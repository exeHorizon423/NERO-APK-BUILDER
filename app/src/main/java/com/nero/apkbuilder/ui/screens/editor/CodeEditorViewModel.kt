package com.nero.apkbuilder.ui.screens.editor

import android.app.Application
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.files.FileNode
import com.nero.apkbuilder.di.ServiceLocator
import com.nero.apkbuilder.ui.editor.LanguageDetector
import com.nero.apkbuilder.ui.editor.LanguageKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

data class EditorTab(
    val file: File,
    val language: LanguageKind = LanguageDetector.detect(file.name),
    val content: TextFieldValue = TextFieldValue(""),
    val savedContent: String = "",
    val isLoading: Boolean = true
) {
    val hasUnsavedChanges: Boolean get() = content.text != savedContent
}

data class CodeEditorUiState(
    val projectRoot: File,
    val currentDir: File,
    val entries: List<FileNode> = emptyList(),
    val tabs: List<EditorTab> = emptyList(),
    val activeTabIndex: Int = -1,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val matchRanges: List<IntRange> = emptyList(),
    val currentMatchIndex: Int = -1
)

class CodeEditorViewModel(app: Application, projectRoot: File) : AndroidViewModel(app) {

    private val fileManagerRepository = ServiceLocator.fileManagerRepository
    private var autosaveJob: Job? = null

    private val _uiState = MutableStateFlow(CodeEditorUiState(projectRoot = projectRoot, currentDir = projectRoot))
    val uiState: StateFlow<CodeEditorUiState> = _uiState.asStateFlow()

    init {
        refreshDirectory(projectRoot)
    }

    fun refreshDirectory(dir: File) {
        viewModelScope.launch {
            val entries = fileManagerRepository.listDirectory(dir)
            _uiState.update { it.copy(currentDir = dir, entries = entries) }
        }
    }

    fun openFile(file: File) {
        val existingIndex = _uiState.value.tabs.indexOfFirst { it.file.absolutePath == file.absolutePath }
        if (existingIndex >= 0) {
            _uiState.update { it.copy(activeTabIndex = existingIndex) }
            return
        }
        val newTab = EditorTab(file = file)
        _uiState.update { it.copy(tabs = it.tabs + newTab, activeTabIndex = it.tabs.size) }

        viewModelScope.launch {
            val result = fileManagerRepository.readText(file)
            val text = result.getOrDefault("")
            _uiState.update { state ->
                val updatedTabs = state.tabs.map { tab ->
                    if (tab.file.absolutePath == file.absolutePath) {
                        tab.copy(content = TextFieldValue(text), savedContent = text, isLoading = false)
                    } else tab
                }
                state.copy(tabs = updatedTabs)
            }
        }
    }

    fun closeTab(index: Int) {
        _uiState.update { state ->
            val newTabs = state.tabs.toMutableList().also { it.removeAt(index) }
            val newActive = when {
                newTabs.isEmpty() -> -1
                state.activeTabIndex >= newTabs.size -> newTabs.size - 1
                else -> state.activeTabIndex
            }
            state.copy(tabs = newTabs, activeTabIndex = newActive)
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(activeTabIndex = index) }
    }

    fun updateActiveTabContent(newValue: TextFieldValue) {
        val index = _uiState.value.activeTabIndex
        if (index < 0) return
        _uiState.update { state ->
            val updatedTabs = state.tabs.toMutableList()
            updatedTabs[index] = updatedTabs[index].copy(content = newValue)
            state.copy(tabs = updatedTabs)
        }
        scheduleAutosave(index)
    }

    /** Debounced autosave: waits 800ms of inactivity on this tab before writing to disk. */
    private fun scheduleAutosave(tabIndex: Int) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(800L)
            val tab = _uiState.value.tabs.getOrNull(tabIndex) ?: return@launch
            if (!tab.hasUnsavedChanges) return@launch
            saveTab(tabIndex)
        }
    }

    fun saveTab(index: Int) {
        viewModelScope.launch {
            val tab = _uiState.value.tabs.getOrNull(index) ?: return@launch
            fileManagerRepository.writeText(tab.file, tab.content.text).onSuccess {
                _uiState.update { state ->
                    val updatedTabs = state.tabs.toMutableList()
                    if (index < updatedTabs.size) {
                        updatedTabs[index] = updatedTabs[index].copy(savedContent = tab.content.text)
                    }
                    state.copy(tabs = updatedTabs)
                }
            }
        }
    }

    fun saveAllTabs() {
        _uiState.value.tabs.indices.forEach { saveTab(it) }
    }

    // ---- New / rename / delete within current directory ----

    fun createFile(name: String) {
        viewModelScope.launch {
            fileManagerRepository.createFile(_uiState.value.currentDir, name)
            refreshDirectory(_uiState.value.currentDir)
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            fileManagerRepository.createFolder(_uiState.value.currentDir, name)
            refreshDirectory(_uiState.value.currentDir)
        }
    }

    fun renameNode(node: FileNode, newName: String) {
        viewModelScope.launch {
            fileManagerRepository.rename(node.file, newName)
            refreshDirectory(_uiState.value.currentDir)
        }
    }

    fun deleteNode(node: FileNode) {
        viewModelScope.launch {
            fileManagerRepository.delete(node.file)
            refreshDirectory(_uiState.value.currentDir)
            // Close any open tab pointing at the deleted file.
            _uiState.update { state ->
                val index = state.tabs.indexOfFirst { it.file.absolutePath == node.file.absolutePath }
                if (index >= 0) {
                    val newTabs = state.tabs.toMutableList().also { it.removeAt(index) }
                    state.copy(tabs = newTabs, activeTabIndex = newTabs.size - 1)
                } else state
            }
        }
    }

    // ---- Find & replace within the active tab ----

    fun setFindQuery(query: String) {
        val index = _uiState.value.activeTabIndex
        val tab = _uiState.value.tabs.getOrNull(index)
        val ranges = if (tab != null && query.isNotEmpty()) {
            Regex(Regex.escape(query), RegexOption.IGNORE_CASE).findAll(tab.content.text).map { it.range }.toList()
        } else emptyList()
        _uiState.update { it.copy(findQuery = query, matchRanges = ranges, currentMatchIndex = if (ranges.isEmpty()) -1 else 0) }
    }

    fun setReplaceQuery(query: String) {
        _uiState.update { it.copy(replaceQuery = query) }
    }

    fun nextMatch() {
        val state = _uiState.value
        if (state.matchRanges.isEmpty()) return
        _uiState.update { it.copy(currentMatchIndex = (it.currentMatchIndex + 1) % state.matchRanges.size) }
    }

    fun previousMatch() {
        val state = _uiState.value
        if (state.matchRanges.isEmpty()) return
        _uiState.update { it.copy(currentMatchIndex = (it.currentMatchIndex - 1 + state.matchRanges.size) % state.matchRanges.size) }
    }

    fun replaceCurrent() {
        val state = _uiState.value
        val index = state.activeTabIndex
        val tab = state.tabs.getOrNull(index) ?: return
        val range = state.matchRanges.getOrNull(state.currentMatchIndex) ?: return
        val newText = tab.content.text.replaceRange(range, state.replaceQuery)
        updateActiveTabContent(TextFieldValue(newText))
        setFindQuery(state.findQuery)
    }

    fun replaceAll() {
        val state = _uiState.value
        val index = state.activeTabIndex
        val tab = state.tabs.getOrNull(index) ?: return
        if (state.findQuery.isEmpty()) return
        val newText = tab.content.text.replace(Regex(Regex.escape(state.findQuery), RegexOption.IGNORE_CASE), state.replaceQuery)
        updateActiveTabContent(TextFieldValue(newText))
        setFindQuery(state.findQuery)
    }

    class Factory(private val app: Application, private val projectRoot: File) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CodeEditorViewModel(app, projectRoot) as T
        }
    }
}
