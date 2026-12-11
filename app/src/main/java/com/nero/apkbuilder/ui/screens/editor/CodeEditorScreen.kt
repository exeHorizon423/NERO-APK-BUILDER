package com.nero.apkbuilder.ui.screens.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.ui.components.CodeEditorField
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroSurfaceElevated
import com.nero.apkbuilder.ui.theme.NeroTextSecondary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorScreen(
    projectRoot: File,
    onRunAll: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: CodeEditorViewModel = viewModel(
        factory = CodeEditorViewModel.Factory(context.applicationContext as android.app.Application, projectRoot)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showFindReplace by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            TopAppBar(
                title = { Text(projectRoot.name, color = NeroNeonBlue) },
                actions = {
                    IconButton(onClick = { showFindReplace = !showFindReplace }) {
                        Icon(Icons.Filled.FindReplace, contentDescription = "Find & replace", tint = NeroTextSecondary)
                    }
                    IconButton(onClick = { viewModel.saveAllTabs() }) {
                        Icon(Icons.Filled.Save, contentDescription = "Save all", tint = NeroTextSecondary)
                    }
                    IconButton(onClick = { viewModel.saveAllTabs(); onRunAll() }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "RUN ALL", tint = NeroPurple)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
            )
        }
    ) { padding ->
        Row(modifier = Modifier.fillMaxSize().padding(padding)) {
            // File tree (left panel)
            Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                Text("FILES", color = NeroTextSecondary, style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        "+ New",
                        color = NeroNeonBlue,
                        modifier = Modifier.clickable { showNewFileDialog = true }
                    )
                    Text(
                        "  ↑ Up",
                        color = NeroTextSecondary,
                        modifier = Modifier.clickable {
                            uiState.currentDir.parentFile?.let { viewModel.refreshDirectory(it) }
                        }
                    )
                }
                LazyColumn {
                    items(uiState.entries) { node ->
                        Text(
                            text = (if (node.isDirectory) "📁 " else "📄 ") + node.name,
                            color = if (node.isDirectory) NeroPurple else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (node.isDirectory) viewModel.refreshDirectory(node.file)
                                    else viewModel.openFile(node.file)
                                }
                                .padding(vertical = 6.dp)
                        )
                    }
                }
            }

            // Editor area (right panel)
            Column(modifier = Modifier.fillMaxSize().background(NeroSurfaceElevated)) {
                LazyRow {
                    items(uiState.tabs.size) { index ->
                        val tab = uiState.tabs[index]
                        val isActive = index == uiState.activeTabIndex
                        Row(
                            modifier = Modifier
                                .background(if (isActive) NeroBlack else NeroSurfaceElevated)
                                .clickable { viewModel.selectTab(index) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                (if (tab.hasUnsavedChanges) "● " else "") + tab.file.name,
                                color = if (isActive) NeroNeonBlue else NeroTextSecondary
                            )
                            IconButton(onClick = { viewModel.closeTab(index) }, modifier = Modifier.padding(start = 4.dp)) {
                                Icon(Icons.Filled.Close, contentDescription = "Close tab", tint = NeroTextSecondary)
                            }
                        }
                    }
                }

                if (showFindReplace && uiState.activeTabIndex >= 0) {
                    FindReplaceBar(viewModel, uiState)
                }

                val activeTab = uiState.tabs.getOrNull(uiState.activeTabIndex)
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activeTab != null && !activeTab.isLoading) {
                        CodeEditorField(
                            value = activeTab.content,
                            onValueChange = { viewModel.updateActiveTabContent(it) },
                            language = activeTab.language,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            "Select a file to edit",
                            color = NeroTextSecondary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }

        if (showNewFileDialog) {
            NewFileDialog(
                onDismiss = { showNewFileDialog = false },
                onCreateFile = { viewModel.createFile(it); showNewFileDialog = false },
                onCreateFolder = { viewModel.createFolder(it); showNewFileDialog = false }
            )
        }
    }
}

@Composable
private fun FindReplaceBar(viewModel: CodeEditorViewModel, uiState: CodeEditorUiState) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = uiState.findQuery,
            onValueChange = { viewModel.setFindQuery(it) },
            label = { Text("Find") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = uiState.replaceQuery,
            onValueChange = { viewModel.setReplaceQuery(it) },
            label = { Text("Replace") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Text("◀", color = NeroNeonBlue, modifier = Modifier.clickable { viewModel.previousMatch() })
        Text(
            if (uiState.matchRanges.isEmpty()) "0/0" else "${uiState.currentMatchIndex + 1}/${uiState.matchRanges.size}",
            color = NeroTextSecondary
        )
        Text("▶", color = NeroNeonBlue, modifier = Modifier.clickable { viewModel.nextMatch() })
        Text("Replace", color = NeroPurple, modifier = Modifier.clickable { viewModel.replaceCurrent() })
        Text("All", color = NeroPurple, modifier = Modifier.clickable { viewModel.replaceAll() })
    }
}

@Composable
private fun NewFileDialog(onDismiss: () -> Unit, onCreateFile: (String) -> Unit, onCreateFolder: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .background(NeroSurfaceElevated)
                .padding(20.dp)
        ) {
            Text("New file or folder", color = NeroNeonBlue, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
            Row(modifier = Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Create File", color = NeroNeonBlue, modifier = Modifier.clickable { if (name.isNotBlank()) onCreateFile(name) })
                Text("Create Folder", color = NeroPurple, modifier = Modifier.clickable { if (name.isNotBlank()) onCreateFolder(name) })
            }
        }
    }
}
