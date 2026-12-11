package com.nero.apkbuilder.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.data.local.BuildVariant
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.screens.storage.StorageSetupViewModel
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroSuccess
import com.nero.apkbuilder.ui.theme.NeroTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onDisconnected: () -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
    storageViewModel: StorageSetupViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDisconnectConfirm by remember { mutableStateOf(false) }
    var isDisconnecting by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            TopAppBar(
                title = { Text("Settings", color = NeroNeonBlue) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = NeroNeonBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { SectionLabel("GitHub Account") }
            item {
                NeonCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            uiState.username?.let { "Signed in as @$it" } ?: "Not signed in",
                            color = com.nero.apkbuilder.ui.theme.NeroTextPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                            if (isDisconnecting) {
                                CircularProgressIndicator(color = NeroNeonBlue)
                            } else {
                                GlowButton(text = "Disconnect PAT") { showDisconnectConfirm = true }
                            }
                        }
                    }
                }
            }

            item { SectionLabel("Storage Permission") }
            item {
                val context = LocalContext.current
                NeonCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (uiState.hasStoragePermission) "Granted (direct file access)" else "Not granted",
                            color = if (uiState.hasStoragePermission) NeroSuccess else NeroError
                        )
                        GlowButton(text = if (uiState.hasStoragePermission) "Re-check" else "Grant") {
                            if (!uiState.hasStoragePermission) {
                                ContextCompat.startActivity(context, storageViewModel.buildManageStorageIntent(), null)
                            }
                            viewModel.refreshPermissionState()
                        }
                    }
                }
            }

            item { SectionLabel("Build Preferences") }
            item {
                NeonCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Default build variant", color = NeroTextSecondary, style = MaterialTheme.typography.bodyMedium)
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VariantChip("DEBUG", uiState.buildVariant == BuildVariant.DEBUG) {
                                viewModel.setBuildVariant(BuildVariant.DEBUG)
                            }
                            VariantChip("RELEASE", uiState.buildVariant == BuildVariant.RELEASE) {
                                viewModel.setBuildVariant(BuildVariant.RELEASE)
                            }
                        }
                        Text(
                            "Both variants assemble a single universal APK (armeabi-v7a + arm64-v8a) — no per-ABI splits.",
                            color = NeroTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }

            item { SectionLabel("Appearance & Feedback") }
            item {
                NeonCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        ToggleRow("Dark theme", uiState.isDarkTheme) { viewModel.setDarkTheme(it) }
                        ToggleRow("Intro / UI animations", uiState.animationsEnabled) { viewModel.setAnimationsEnabled(it) }
                        ToggleRow("Sound effects", uiState.soundEnabled) { viewModel.setSoundEnabled(it) }
                    }
                }
            }

            item { SectionLabel("Cache & History") }
            item {
                NeonCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "App cache: ${"%.2f".format(uiState.cacheSizeBytes / (1024.0 * 1024.0))} MB",
                            color = NeroTextSecondary
                        )
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlowButton(text = "Clear Cache") { viewModel.clearCache {} }
                            GlowButton(text = "Clear Build History") { viewModel.clearBuildHistory() }
                        }
                    }
                }
            }

            item { SectionLabel("About") }
            item {
                NeonCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("NERO APK Builder", color = NeroNeonBlue, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Version ${uiState.appVersionName} — NERO SERIES",
                            color = NeroTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            "Your mobile. Your code. Your APK.",
                            color = NeroPurple,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        if (showDisconnectConfirm) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showDisconnectConfirm = false }) {
                NeonCard {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Disconnect GitHub?", color = NeroNeonBlue, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "This removes your encrypted token and clears local build history. You'll need to re-authenticate to build again.",
                            color = NeroTextSecondary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            GlowButton(text = "Cancel") { showDisconnectConfirm = false }
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 8.dp))
                            GlowButton(text = "Disconnect") {
                                isDisconnecting = true
                                showDisconnectConfirm = false
                                viewModel.disconnect {
                                    isDisconnecting = false
                                    onDisconnected()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = NeroPurple, style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = NeroTextSecondary)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun VariantChip(label: String, selected: Boolean, onClick: () -> Unit) {
    NeonCard(
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            label,
            color = if (selected) NeroNeonBlue else NeroTextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
