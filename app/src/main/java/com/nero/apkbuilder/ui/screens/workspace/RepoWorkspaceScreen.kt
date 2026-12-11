package com.nero.apkbuilder.ui.screens.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.data.files.FileNode
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroTextSecondary
import java.io.File

/**
 * Lets the user pick/browse a local folder (direct java.io.File browsing, no SAF) as the
 * project root for a given repo, then proceed to the code editor. "Create Project" seeds a
 * fresh folder with a README so there's real content to push.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RepoWorkspaceScreen(
    owner: String,
    repo: String,
    branch: String,
    onOpenEditor: (File) -> Unit,
    viewModel: RepoWorkspaceViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (uiState.selectionMode) "${uiState.selectedPaths.size} selected" else "$owner/$repo",
                        color = NeroNeonBlue
                    )
                },
                navigationIcon = {
                    if (uiState.selectionMode) {
                        IconButton(onClick = { viewModel.exitSelectionMode() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel selection", tint = NeroNeonBlue)
                        }
                    } else {
                        IconButton(onClick = { viewModel.navigateUp() }) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Up", tint = NeroNeonBlue)
                        }
                    }
                },
                actions = {
                    if (uiState.selectionMode) {
                        IconButton(onClick = { viewModel.toggleSelectAll() }) {
                            Icon(
                                Icons.Filled.DoneAll,
                                contentDescription = if (uiState.allSelected) "Deselect all" else "Select all",
                                tint = if (uiState.allSelected) NeroNeonBlue else NeroTextSecondary
                            )
                        }
                        IconButton(
                            onClick = { viewModel.deleteSelected() },
                            enabled = uiState.selectedPaths.isNotEmpty()
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete selected", tint = NeroError)
                        }
                    } else {
                        IconButton(onClick = { viewModel.toggleHidden() }) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = "Toggle hidden", tint = NeroTextSecondary)
                        }
                        IconButton(onClick = { showNewFolderDialog = true }) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = "New folder", tint = NeroTextSecondary)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Text(
                uiState.currentDir.absolutePath,
                color = NeroTextSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (!uiState.selectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlowButton(text = "Use this folder", modifier = Modifier.weight(1f)) {
                        onOpenEditor(uiState.currentDir)
                    }
                    GlowButton(text = "Create Project", modifier = Modifier.weight(1f)) {
                        showNewProjectDialog = true
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        if (uiState.allSelected) "Deselect all" else "Select all",
                        color = NeroNeonBlue,
                        modifier = Modifier.clickable { viewModel.toggleSelectAll() }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.entries) { node ->
                    FileRow(
                        node = node,
                        selectionMode = uiState.selectionMode,
                        selected = node.file.absolutePath in uiState.selectedPaths,
                        onClick = {
                            if (uiState.selectionMode) {
                                viewModel.toggleSelected(node)
                            } else if (node.isDirectory) {
                                viewModel.navigateInto(node)
                            }
                        },
                        onLongClick = { if (!uiState.selectionMode) viewModel.enterSelectionMode(node) },
                        onDelete = { viewModel.delete(node) }
                    )
                }
            }
        }

        if (showNewFolderDialog) {
            SingleTextInputDialog(
                title = "New Folder",
                onDismiss = { showNewFolderDialog = false },
                onConfirm = { name ->
                    viewModel.createFolder(name)
                    showNewFolderDialog = false
                }
            )
        }

        if (showNewProjectDialog) {
            SingleTextInputDialog(
                title = "New Project Folder",
                onDismiss = { showNewProjectDialog = false },
                onConfirm = { name ->
                    viewModel.createNewProjectHere(name) { folder ->
                        showNewProjectDialog = false
                        onOpenEditor(folder)
                    }
                }
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    node: FileNode,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit
) {
    NeonCard(
        modifier = Modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(checkedColor = NeroNeonBlue)
                    )
                }
                Icon(
                    if (node.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                    contentDescription = null,
                    tint = if (node.isDirectory) NeroPurple else NeroNeonBlue
                )
                Text(node.name, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 10.dp))
            }
            if (!node.isDirectory) {
                Text("${node.sizeBytes / 1024} KB", color = NeroTextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SingleTextInputDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        NeonCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(title, color = NeroNeonBlue, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
                Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.End) {
                    GlowButton(text = "Create") { if (text.isNotBlank()) onConfirm(text.trim()) }
                }
            }
        }
    }
}
