package com.nero.apkbuilder.ui.screens.run

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.data.local.BuildRecord
import com.nero.apkbuilder.data.local.BuildVariant
import com.nero.apkbuilder.domain.LogBucket
import com.nero.apkbuilder.ui.components.BuildTimer
import com.nero.apkbuilder.ui.components.GlowButton
import com.nero.apkbuilder.ui.components.LogConsoleView
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.screens.console.ConsoleEvent
import com.nero.apkbuilder.ui.screens.console.ConsoleUiState
import com.nero.apkbuilder.ui.screens.console.ConsoleViewModel
import com.nero.apkbuilder.ui.screens.output.OutputViewModel
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroPurple
import com.nero.apkbuilder.ui.theme.NeroSuccess
import com.nero.apkbuilder.ui.theme.NeroTextSecondary
import java.io.File

private enum class RunTopTab(val label: String) { CONSOLE("Console"), BUILD_LOG("Build Log"), OUTPUT("Output") }

private enum class LogSubTab { PIPELINE, GENERAL, ACTIONS, WORKFLOW, JOB, STEP, ERRORS, BUILD_ERRORS }

/**
 * Single consolidated "Run" screen that replaces the previously separate Console, Output and
 * Build Log screens with 3 tabs sharing one top bar, one progress bar and one RUN ALL action:
 *  - Console: pipeline status, RUN ALL button, timer, progress bar, errors.
 *  - Build Log: the detailed/filterable raw log viewer (general/actions/workflow/job/step/errors).
 *  - Output: build history (install/share/view logs for past builds).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RunScreen(
    owner: String,
    repo: String,
    branch: String,
    projectRoot: File,
    existingRunId: Long?,
    onSaveAllTabs: suspend () -> Unit
) {
    val context = LocalContext.current
    val consoleViewModel: ConsoleViewModel = viewModel(
        factory = ConsoleViewModel.Factory(context.applicationContext as android.app.Application, owner, repo, branch, projectRoot)
    )
    val outputViewModel: OutputViewModel = viewModel()

    val uiState by consoleViewModel.uiState.collectAsStateWithLifecycle()
    val history by outputViewModel.history.collectAsStateWithLifecycle()

    var topTab by remember { mutableStateOf(RunTopTab.CONSOLE) }

    androidx.compose.runtime.LaunchedEffect(existingRunId) {
        if (existingRunId != null && existingRunId > 0) consoleViewModel.loadLogsForRun(existingRunId)
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        consoleViewModel.events.collect { event ->
            when (event) {
                is ConsoleEvent.LaunchInstall -> launchInstallIntent(context, event.apkFile)
            }
        }
    }

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Run — $owner/$repo", color = NeroNeonBlue) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
                )
                // Always-visible build progress bar, animating through the RUN ALL pipeline.
                val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = uiState.progress,
                    label = "run-progress"
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (uiState.errorMessage != null) NeroError else NeroNeonBlue,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                TabRow(
                    selectedTabIndex = topTab.ordinal,
                    containerColor = NeroBlack,
                    contentColor = NeroNeonBlue
                ) {
                    RunTopTab.entries.forEach { tab ->
                        Tab(
                            selected = topTab == tab,
                            onClick = { topTab = tab },
                            text = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (topTab) {
                RunTopTab.CONSOLE -> ConsoleTabContent(
                    uiState = uiState,
                    onRunAll = { consoleViewModel.runAll(BuildVariant.DEBUG) { onSaveAllTabs() } },
                    onViewOutput = { topTab = RunTopTab.OUTPUT }
                )
                RunTopTab.BUILD_LOG -> BuildLogTabContent(context = context, viewModel = consoleViewModel)
                RunTopTab.OUTPUT -> OutputTabContent(
                    history = history,
                    uiState = uiState,
                    onInstall = { record -> consoleViewModel.installApk(record) },
                    onViewLogs = { _, _ -> topTab = RunTopTab.BUILD_LOG }
                )
            }
        }
    }
}

@Composable
private fun ConsoleTabContent(
    uiState: ConsoleUiState,
    onRunAll: () -> Unit,
    onViewOutput: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlowButton(text = if (uiState.isRunning) "Running…" else "RUN ALL", enabled = !uiState.isRunning) {
                onRunAll()
            }
            BuildTimer(baseElapsedSeconds = uiState.elapsedSeconds, isRunning = uiState.isRunning)
        }

        Text(uiState.stageLabel, color = NeroPurple, modifier = Modifier.padding(top = 8.dp))
        Text(
            "${(uiState.progress * 100).toInt()}% complete",
            color = NeroTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )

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
    }
}

@Composable
private fun BuildLogTabContent(context: Context, viewModel: ConsoleViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(LogSubTab.PIPELINE) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        LazyRow(modifier = Modifier.padding(bottom = 12.dp)) {
            items(LogSubTab.entries.toList()) { tab ->
                val isActive = tab == activeTab
                Text(
                    tab.name.replace('_', ' '),
                    color = if (isActive) NeroNeonBlue else NeroTextSecondary,
                    modifier = Modifier
                        .clickable {
                            activeTab = tab
                            viewModel.setBucketFilter(
                                when (tab) {
                                    LogSubTab.GENERAL -> LogBucket.GENERAL
                                    LogSubTab.ACTIONS -> LogBucket.ACTIONS
                                    LogSubTab.WORKFLOW -> LogBucket.WORKFLOW
                                    LogSubTab.JOB -> LogBucket.JOB
                                    LogSubTab.STEP -> LogBucket.STEP
                                    else -> null
                                }
                            )
                        }
                        .padding(horizontal = 10.dp)
                )
            }
        }

        if (activeTab != LogSubTab.PIPELINE) {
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
                LogSubTab.ERRORS -> uiState.logs.errorLines
                LogSubTab.BUILD_ERRORS -> uiState.logs.buildErrorLines
                else -> viewModel.filteredLines()
            }

            LogConsoleView(
                lines = lines,
                highlightQuery = uiState.searchQuery,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                "Switch to a sub-tab above (General, Actions, Workflow, Job, Step, Errors, Build Errors) to see raw logs.",
                color = NeroTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun linesFor(tab: LogSubTab, viewModel: ConsoleViewModel): List<String> {
    val state = viewModel.uiState.value
    val lines = when (tab) {
        LogSubTab.ERRORS -> state.logs.errorLines
        LogSubTab.BUILD_ERRORS -> state.logs.buildErrorLines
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

@Composable
private fun OutputTabContent(
    history: List<BuildRecord>,
    uiState: ConsoleUiState,
    onInstall: (BuildRecord) -> Unit,
    onViewLogs: (repo: String, runId: Long) -> Unit
) {
    val context = LocalContext.current
    if (history.isEmpty()) {
        Text(
            "No builds yet. Press RUN ALL in the Console tab to produce an APK.",
            color = NeroTextSecondary,
            modifier = Modifier.padding(24.dp)
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.isRunning) {
            Text(uiState.stageLabel, color = NeroPurple, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        uiState.errorMessage?.let { msg ->
            Text(msg, color = NeroError, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(history) { record ->
                BuildRecordCard(
                    record = record,
                    onInstall = { onInstall(record) },
                    onShare = { shareApk(context, record) },
                    onViewLogs = { onViewLogs(record.repoFullName, record.workflowRunId) }
                )
            }
        }
    }
}

@Composable
private fun BuildRecordCard(
    record: BuildRecord,
    onInstall: () -> Unit,
    onShare: () -> Unit,
    onViewLogs: () -> Unit
) {
    NeonCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(record.repoFullName, color = NeroNeonBlue, style = MaterialTheme.typography.titleMedium)
                Text(
                    record.conclusion ?: record.status,
                    color = if (record.conclusion == "success") NeroSuccess else NeroError
                )
            }
            Text("Build #${record.buildNumber} • ${record.buildVariant}", color = NeroTextSecondary, style = MaterialTheme.typography.bodySmall)
            Text(
                "Duration: ${record.durationSeconds ?: 0}s" + (record.apkSizeBytes?.let { " • ${it / 1024} KB" } ?: ""),
                color = NeroTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Install", color = NeroNeonBlue, modifier = Modifier.clickable(onClick = onInstall))
                Text("Share", color = NeroNeonBlue, modifier = Modifier.clickable(onClick = onShare))
                Text("Logs", color = NeroNeonBlue, modifier = Modifier.clickable(onClick = onViewLogs))
            }
        }
    }
}

/**
 * Launches the system package installer for [apkFile]. On API 26+ a user must explicitly grant
 * "install unknown apps" for this app before ACTION_INSTALL_PACKAGE/ACTION_VIEW will work; if
 * that hasn't happened yet we send them straight to the per-app settings screen that grants it
 * instead of silently failing.
 */
private fun launchInstallIntent(context: Context, apkFile: File) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        !context.packageManager.canRequestPackageInstalls()
    ) {
        val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(settingsIntent)
        return
    }

    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (t: Throwable) {
        android.widget.Toast.makeText(
            context,
            "Couldn't launch the installer: ${t.message}",
            android.widget.Toast.LENGTH_LONG
        ).show()
    }
}

private fun shareApk(context: Context, record: BuildRecord) {
    val path = record.localApkPath ?: return
    val file = File(path)
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.android.package-archive"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share APK"))
}
