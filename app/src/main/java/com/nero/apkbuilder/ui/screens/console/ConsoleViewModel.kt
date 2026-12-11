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
import com.nero.apkbuilder.domain.RunAllStage
import com.nero.apkbuilder.domain.parseGitHubInstant
import com.nero.apkbuilder.service.BuildMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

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
    private val buildRecordDao = ServiceLocator.database.buildRecordDao()

    private val _uiState = MutableStateFlow(ConsoleUiState())
    val uiState: StateFlow<ConsoleUiState> = _uiState.asStateFlow()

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
            is RunAllStage.DownloadingArtifact -> _uiState.update { it.copy(stageLabel = "Downloading APK artifact", progress = 0.95f) }
            is RunAllStage.Completed -> {
                _uiState.update { it.copy(stageLabel = "Completed", isRunning = false, completedApkFile = stage.apkFile, progress = 1f) }
                BuildMonitorService.stop(getApplication())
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
