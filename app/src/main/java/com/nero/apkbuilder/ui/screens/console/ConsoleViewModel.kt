package com.nero.apkbuilder.ui.screens.console

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nero.apkbuilder.data.github.GitHubResult
import com.nero.apkbuilder.data.local.BuildRecord
import com.nero.apkbuilder.data.local.BuildVariant
import com.nero.apkbuilder.di.ServiceLocator
import com.nero.apkbuilder.domain.LogBucket
import com.nero.apkbuilder.domain.LogLine
import com.nero.apkbuilder.domain.LogParser
import com.nero.apkbuilder.domain.ParsedLogs
import com.nero.apkbuilder.domain.DownloadArtifactResult
import com.nero.apkbuilder.domain.RunAllStage
import com.nero.apkbuilder.domain.parseGitHubInstant
import com.nero.apkbuilder.service.BuildMonitorService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** One-shot events the Run screen reacts to (launching system UI that needs a Context). */
sealed class ConsoleEvent {
    data class LaunchInstall(val apkFile: File) : ConsoleEvent()
}

data class ConsoleUiState(
    val stageLabel: String = "Idle",
    val isRunning: Boolean = false,
    val elapsedSeconds: Long = 0,
    val status: String? = null,
    val conclusion: String? = null,
    val runId: Long? = null,
    val logs: ParsedLogs = ParsedLogs(emptyList(), emptyList(), emptyList()),
    val activeBucket: LogBucket? = null,
    val searchQuery: String = "",
    val errorMessage: String? = null,
    val recoverableByRerun: Boolean = false,
    val completedApkFile: File? = null,
    /** 0f..1f progress through the RUN ALL pipeline, for the progress bar in the Run screen. */
    val progress: Float = 0f
)

class ConsoleViewModel(
    app: Application,
    private val owner: String,
    private val repo: String,
    private val branch: String,
    private val projectRoot: File
) : AndroidViewModel(app) {

    private val gitHubRepository = ServiceLocator.gitHubRepository
    private val runAllUseCase = ServiceLocator.runAllUseCase
    private val downloadArtifactUseCase = ServiceLocator.downloadArtifactUseCase
    private val buildRecordDao = ServiceLocator.database.buildRecordDao()

    private val _uiState = MutableStateFlow(ConsoleUiState())
    val uiState: StateFlow<ConsoleUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ConsoleEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<ConsoleEvent> = _events.asSharedFlow()

    /**
     * Ensures [record]'s APK is present on local storage, downloading the GitHub Actions
     * artifact (and persisting the resulting path) if it isn't already there, then emits a
     * [ConsoleEvent.LaunchInstall] for the UI to hand off to the system package installer.
     * Reuses the shared RUN ALL progress bar / stage label / error surface.
     */
    fun installApk(record: BuildRecord) {
        val existingPath = record.localApkPath
        if (!existingPath.isNullOrBlank() && File(existingPath).let { it.exists() && it.length() > 0L }) {
            viewModelScope.launch { _events.emit(ConsoleEvent.LaunchInstall(File(existingPath))) }
            return
        }

        if (uiState.value.isRunning) {
            _uiState.update { it.copy(errorMessage = "A build/download is already in progress — try again once it finishes.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRunning = true,
                    stageLabel = "Locating APK artifact for install",
                    progress = 0.1f,
                    errorMessage = null
                )
            }

            val parts = record.repoFullName.split("/", limit = 2)
            val recordOwner = parts.getOrElse(0) { owner }
            val recordRepo = parts.getOrElse(1) { repo }

            val artifactsResult = gitHubRepository.listArtifacts(recordOwner, recordRepo, record.workflowRunId)
            val artifact = when (artifactsResult) {
                is GitHubResult.Success -> artifactsResult.data.firstOrNull()
                is GitHubResult.ApiError -> {
                    failInstall("Could not look up the build artifact (HTTP ${artifactsResult.code}): ${artifactsResult.message}")
                    return@launch
                }
                is GitHubResult.NetworkError -> {
                    failInstall("Network error looking up the build artifact: ${artifactsResult.throwable.message}")
                    return@launch
                }
            }

            if (artifact == null) {
                failInstall("No APK artifact found for this build on GitHub — it may have expired or been deleted.")
                return@launch
            }
            if (artifact.expired) {
                failInstall("The APK artifact for this build has expired on GitHub and can no longer be downloaded. Run the build again.")
                return@launch
            }

            _uiState.update { it.copy(stageLabel = "Downloading APK for install (0%)", progress = 0.2f) }

            val fileName = record.apkFileName
                ?: "${recordRepo}-${record.buildVariant}-run${record.workflowRunId}.apk"

            when (
                val downloadResult = downloadArtifactUseCase.execute(artifact.archiveDownloadUrl, fileName) { pct ->
                    _uiState.update {
                        it.copy(
                            stageLabel = "Downloading APK for install (${(pct * 100).toInt()}%)",
                            progress = 0.2f + pct * 0.8f
                        )
                    }
                }
            ) {
                is DownloadArtifactResult.Success -> {
                    buildRecordDao.update(
                        record.copy(
                            localApkPath = downloadResult.apkFile.absolutePath,
                            apkFileName = fileName,
                            apkSizeBytes = downloadResult.sizeBytes
                        )
                    )
                    _uiState.update { it.copy(isRunning = false, stageLabel = "Idle", progress = 1f, errorMessage = null) }
                    _events.emit(ConsoleEvent.LaunchInstall(downloadResult.apkFile))
                }
                is DownloadArtifactResult.Failed -> {
                    failInstall(downloadResult.message)
                }
            }
        }
    }

    private fun failInstall(message: String) {
        _uiState.update { it.copy(isRunning = false, stageLabel = "Idle", errorMessage = message) }
    }

    fun runAll(buildVariant: BuildVariant, saveAllTabs: suspend () -> Unit) {
        _uiState.update { ConsoleUiState(stageLabel = "Starting", isRunning = true, progress = 0.02f) }
        viewModelScope.launch {
            runAllUseCase.execute(
                owner = owner, repo = repo, branch = branch, projectRoot = projectRoot,
                buildVariant = buildVariant, saveAllTabs = saveAllTabs
            ) { stage -> handleStage(stage, buildVariant) }
        }
    }

    private fun handleStage(stage: RunAllStage, buildVariant: BuildVariant) {
        when (stage) {
            is RunAllStage.SavingTabs -> _uiState.update { it.copy(stageLabel = "Saving open tabs", progress = 0.05f) }
            is RunAllStage.Pushing -> _uiState.update { it.copy(stageLabel = "Pushing project to GitHub", progress = 0.15f) }
            is RunAllStage.VerifyingRepo -> _uiState.update { it.copy(stageLabel = "Verifying repository", progress = 0.22f) }
            is RunAllStage.CheckingWorkflow -> _uiState.update { it.copy(stageLabel = "Checking workflow file", progress = 0.28f) }
            is RunAllStage.PushingWorkflow -> _uiState.update { it.copy(stageLabel = "Pushing default workflow", progress = 0.34f) }
            is RunAllStage.Dispatching -> _uiState.update { it.copy(stageLabel = "Triggering GitHub Actions", progress = 0.40f) }
            is RunAllStage.LocatingRun -> _uiState.update { it.copy(stageLabel = "Locating new workflow run", progress = 0.45f) }
            is RunAllStage.Polling -> {
                val pollProgress = when (stage.state.run.status) {
                    "completed" -> 0.9f
                    "in_progress" -> 0.70f
                    "queued" -> 0.50f
                    else -> 0.50f
                }
                _uiState.update {
                    it.copy(
                        stageLabel = "Build ${stage.state.run.status}",
                        status = stage.state.run.status,
                        conclusion = stage.state.run.conclusion,
                        runId = stage.state.run.id,
                        elapsedSeconds = stage.state.elapsedSeconds,
                        isRunning = stage.state.run.status != "completed",
                        progress = pollProgress
                    )
                }
                if (stage.state.run.status == "completed") {
                    persistBuildRecord(stage.state.run.id, buildVariant, stage.state)
                    loadLogsForRun(stage.state.run.id)
                } else {
                    BuildMonitorService.start(getApplication(), owner, repo, stage.state.run.id)
                }
            }
            is RunAllStage.DownloadingArtifact -> _uiState.update {
                it.copy(
                    stageLabel = "Downloading APK artifact (${(stage.progress * 100).toInt()}%)",
                    progress = 0.9f + stage.progress * 0.1f
                )
            }
            is RunAllStage.Completed -> {
                _uiState.update { it.copy(stageLabel = "Completed", isRunning = false, completedApkFile = stage.apkFile, progress = 1f) }
                BuildMonitorService.stop(getApplication())
                viewModelScope.launch {
                    val existing = buildRecordDao.findByRunId(stage.runId)
                    if (existing != null) {
                        buildRecordDao.update(
                            existing.copy(
                                localApkPath = stage.apkFile.absolutePath,
                                apkFileName = stage.apkFile.name,
                                apkSizeBytes = stage.apkFile.length()
                            )
                        )
                    }
                }
            }
            is RunAllStage.Failed -> {
                _uiState.update {
                    it.copy(
                        stageLabel = "Failed",
                        isRunning = false,
                        errorMessage = stage.message,
                        recoverableByRerun = stage.recoverableByRerun
                    )
                }
                BuildMonitorService.stop(getApplication())
            }
        }
    }

    private fun persistBuildRecord(runId: Long, buildVariant: BuildVariant, pollState: com.nero.apkbuilder.domain.BuildPollState) {
        viewModelScope.launch {
            val startedAt = parseGitHubInstant(pollState.run.runStartedAt)
            val finishedAt = parseGitHubInstant(pollState.run.updatedAt)
            buildRecordDao.insert(
                BuildRecord(
                    repoFullName = "$owner/$repo",
                    workflowRunId = runId,
                    buildNumber = pollState.run.runNumber,
                    apkFileName = null,
                    localApkPath = null,
                    startedAt = startedAt,
                    finishedAt = finishedAt,
                    durationSeconds = pollState.elapsedSeconds,
                    apkSizeBytes = null,
                    status = pollState.run.status ?: "unknown",
                    conclusion = pollState.run.conclusion,
                    buildVariant = buildVariant.name.lowercase()
                )
            )
        }
    }

    fun loadLogsForRun(runId: Long) {
        viewModelScope.launch {
            val jobsResult = gitHubRepository.listRunJobs(owner, repo, runId)
            val jobs = (jobsResult as? GitHubResult.Success)?.data ?: emptyList()

            val allLines = mutableListOf<LogLine>()
            for (job in jobs) {
                val logResult = gitHubRepository.getJobLogs(owner, repo, job.id)
                if (logResult is GitHubResult.Success) {
                    val bytes = logResult.data.bytes()
                    val parsed = LogParser.parse(bytes)
                    allLines += parsed.lines
                }
            }
            val errorLines = allLines.filter { it.isError }
            val buildErrorLines = allLines.filter { it.isError } // BUILD ERRORS tab reuses the compiler-focused matcher inside LogParser per-job
            _uiState.update { it.copy(logs = ParsedLogs(allLines, errorLines, buildErrorLines)) }
        }
    }

    fun setBucketFilter(bucket: LogBucket?) {
        _uiState.update { it.copy(activeBucket = bucket) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun filteredLines(): List<LogLine> {
        val state = _uiState.value
        return state.logs.lines
            .filter { state.activeBucket == null || it.bucket == state.activeBucket }
            .filter { state.searchQuery.isBlank() || it.raw.contains(state.searchQuery, ignoreCase = true) }
    }

    class Factory(
        private val app: Application,
        private val owner: String,
        private val repo: String,
        private val branch: String,
        private val projectRoot: File
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ConsoleViewModel(app, owner, repo, branch, projectRoot) as T
        }
    }
}
