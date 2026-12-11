package com.nero.apkbuilder.ui.screens.home

import android.text.format.DateUtils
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.data.github.dto.RepoDto
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroSuccess
import com.nero.apkbuilder.ui.theme.NeroTextSecondary
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenRepo: (RepoDto) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            TopAppBar(
                title = { Text("NERO APK Builder", color = NeroNeonBlue) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = NeroNeonBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
            )
        },
        floatingActionButton = {
            IconButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .background(NeroPurple, RoundedCornerShape(50))
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create repo", tint = Color.White)
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(
                    color = NeroNeonBlue,
                    modifier = Modifier.align(Alignment.Center)
                )
                uiState.error != null -> Text(
                    uiState.error ?: "",
                    color = NeroError,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.repos) { repo ->
                        RepoCard(repo = repo, onClick = { onOpenRepo(repo) })
                    }
                }
            }
        }

        if (showCreateDialog) {
            CreateRepoDialog(
                isCreating = uiState.isCreatingRepo,
                onDismiss = { showCreateDialog = false },
                onCreate = { name, desc, private ->
                    viewModel.createRepo(name, desc, private) {
                        showCreateDialog = false
                    }
                }
            )
        }
    }
}

@Composable
private fun RepoCard(repo: RepoDto, onClick: () -> Unit) {
    NeonCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(repo.name, color = NeroNeonBlue, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (repo.private) "PRIVATE" else "PUBLIC",
                    color = if (repo.private) NeroPurple else NeroSuccess,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Text(
                repo.description ?: "No description",
                color = NeroTextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("branch: ${repo.defaultBranch}", color = NeroTextSecondary, style = MaterialTheme.typography.bodySmall)
                Text(relativeTime(repo.updatedAt), color = NeroTextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun relativeTime(isoTimestamp: String): String {
    return try {
        val millis = Instant.parse(isoTimestamp).toEpochMilli()
        DateUtils.getRelativeTimeSpanString(millis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    } catch (e: Exception) {
        isoTimestamp
    }
}

@Composable
private fun CreateRepoDialog(
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String?, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(true) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        NeonCard {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Create Repository", color = NeroNeonBlue, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Repository name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Private repository", color = NeroTextSecondary)
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(color = NeroNeonBlue)
                    } else {
                        GlowButton(text = "Create") {
                            onCreate(name.trim(), description.trim().ifBlank { null }, isPrivate)
                        }
                    }
                }
            }
        }
    }
}
