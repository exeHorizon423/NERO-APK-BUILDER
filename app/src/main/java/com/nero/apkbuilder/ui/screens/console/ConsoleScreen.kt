package com.nero.apkbuilder.ui.screens.console

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.data.local.BuildVariant
import com.nero.apkbuilder.domain.LogBucket
import com.nero.apkbuilder.ui.components.BuildTimer
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.LogConsoleView
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroSuccess
import com.nero.apkbuilder.ui.theme.NeroTextSecondary
import java.io.File

private enum class ConsoleTab { PIPELINE, GENERAL, ACTIONS, WORKFLOW, JOB, STEP, ERRORS, BUILD_ERRORS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleScreen(
    owner: String,
    repo: String,
    branch: String,
    projectRoot: File,
    existingRunId: Long?,
    onSaveAllTabs: suspend () -> Unit,
    onViewOutput: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ConsoleViewModel = viewModel(
        factory = ConsoleViewModel.Factory(context.applicationContext as android.app.Application, owner, repo, branch, projectRoot)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(ConsoleTab.PIPELINE) }

    androidx.compose.runtime.LaunchedEffect(existingRunId) {
        if (existingRunId != null && existingRunId > 0) viewModel.loadLogsForRun(existingRunId)
    }

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            TopAppBar(
                title = { Text("Console — $owner/$repo", color = NeroNeonBlue) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlowButton(text = if (uiState.isRunning) "Running…" else "RUN ALL", enabled = !uiState.isRunning) {
                    viewModel.runAll(BuildVariant.DEBUG) { onSaveAllTabs() }
                }
                BuildTimer(baseElapsedSeconds = uiState.elapsedSeconds, isRunning = uiState.isRunning)
            }

            Text(uiState.stageLabel, color = NeroPurple, modifier = Modifier.padding(top = 8.dp))

            uiState.errorMessage?.let { msg ->
                Text(msg, color = NeroError, modifier = Modifier.padding(top = 4.dp))
                if (uiState.recoverableByRerun) {
                    Text(
                        "Tip: press RUN ALL again — the workflow file was just added.",
                        color = NeroTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (uiState.completedApkFile != null) {
                Text(
                    "Build succeeded. View in Output tab.",
                    color = NeroSuccess,
                    modifier = Modifier.padding(top = 4.dp).clickable { onViewOutput() }
                )
            }

            LazyRow(modifier = Modifier.padding(vertical = 12.dp)) {
                items(ConsoleTab.entries.toList()) { tab ->
                    val isActive = tab == activeTab
                    Text(
                        tab.name.replace('_', ' '),
                        color = if (isActive) NeroNeonBlue else NeroTextSecondary,
                        modifier = Modifier
                            .clickable {
                                activeTab = tab
                                viewModel.setBucketFilter(
                                    when (tab) {
                                        ConsoleTab.GENERAL -> LogBucket.GENERAL
                                        ConsoleTab.ACTIONS -> LogBucket.ACTIONS
                                        ConsoleTab.WORKFLOW -> LogBucket.WORKFLOW
                                        ConsoleTab.JOB -> LogBucket.JOB
                                        ConsoleTab.STEP -> LogBucket.STEP
                                        else -> null
                                    }
                                )
                            }
                            .padding(horizontal = 10.dp)
                    )
                }
            }

            if (activeTab != ConsoleTab.PIPELINE) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    label = { Text("Search logs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Copy", color = NeroNeonBlue, modifier = Modifier.clickable {
                        copyLogsToClipboard(context, linesFor(activeTab, viewModel))
                    })
                    Text("Save to file", color = NeroPurple, modifier = Modifier.clickable {
                        saveLogsToFile(context, linesFor(activeTab, viewModel))
                    })
                }

                val lines = when (activeTab) {
                    ConsoleTab.ERRORS -> uiState.logs.errorLines
                    ConsoleTab.BUILD_ERRORS -> uiState.logs.buildErrorLines
                    else -> viewModel.filteredLines()
                }

                LogConsoleView(
                    lines = lines,
                    highlightQuery = uiState.searchQuery,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private fun linesFor(tab: ConsoleTab, viewModel: ConsoleViewModel): List<String> {
    val state = viewModel.uiState.value
    val lines = when (tab) {
        ConsoleTab.ERRORS -> state.logs.errorLines
        ConsoleTab.BUILD_ERRORS -> state.logs.buildErrorLines
        else -> viewModel.filteredLines()
    }
    return lines.map { it.raw }
}

private fun copyLogsToClipboard(context: Context, lines: List<String>) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("NERO build logs", lines.joinToString("\n")))
}

private fun saveLogsToFile(context: Context, lines: List<String>) {
    val dir = File(context.getExternalFilesDir(null), "logs").apply { mkdirs() }
    val file = File(dir, "nero-log-${System.currentTimeMillis()}.txt")
    file.writeText(lines.joinToString("\n"))
}
