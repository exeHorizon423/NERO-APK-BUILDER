package com.nero.apkbuilder.ui.screens.output

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nero.apkbuilder.data.local.BuildRecord
import com.nero.apkbuilder.ui.components.NeonCard
import com.nero.apkbuilder.ui.theme.NeroBlack
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroSuccess
import com.nero.apkbuilder.ui.theme.NeroTextSecondary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutputScreen(
    onViewLogs: (repo: String, runId: Long) -> Unit,
    viewModel: OutputViewModel = viewModel()
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        containerColor = NeroBlack,
        topBar = {
            TopAppBar(
                title = { Text("Output", color = NeroNeonBlue) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NeroBlack)
            )
        }
    ) { padding ->
        if (history.isEmpty()) {
            Text(
                "No builds yet. Run RUN ALL from the Code Editor to produce an APK.",
                color = NeroTextSecondary,
                modifier = Modifier.padding(padding).padding(24.dp)
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(history) { record ->
                BuildRecordCard(
                    record = record,
                    onInstall = { installApk(context, record) },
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
                Text("Install", color = NeroNeonBlue, modifier = Modifier.clickableSafe(onInstall))
                Text("Share", color = NeroNeonBlue, modifier = Modifier.clickableSafe(onShare))
                Text("Logs", color = NeroNeonBlue, modifier = Modifier.clickableSafe(onViewLogs))
            }
        }
    }
}

private fun Modifier.clickableSafe(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)

/** Installing requires REQUEST_INSTALL_PACKAGES (declared in the manifest) and a FileProvider URI. */
private fun installApk(context: android.content.Context, record: BuildRecord) {
    val path = record.localApkPath ?: return
    val file = File(path)
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun shareApk(context: android.content.Context, record: BuildRecord) {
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
