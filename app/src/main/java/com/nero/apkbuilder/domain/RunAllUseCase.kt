package com.nero.apkbuilder.domain

import android.util.Base64
import com.nero.apkbuilder.data.github.GitHubRepository
import com.nero.apkbuilder.data.github.GitHubResult
import com.nero.apkbuilder.data.local.BuildVariant
import kotlinx.coroutines.delay
import java.io.File

sealed class RunAllStage {
    object SavingTabs : RunAllStage()
    object Pushing : RunAllStage()
    object VerifyingRepo : RunAllStage()
    object CheckingWorkflow : RunAllStage()
    object PushingWorkflow : RunAllStage()
    object Dispatching : RunAllStage()
    object LocatingRun : RunAllStage()
    data class Polling(val state: BuildPollState) : RunAllStage()
    data class DownloadingArtifact(val runId: Long, val progress: Float = 0f) : RunAllStage()
    data class Completed(val apkFile: File, val runId: Long) : RunAllStage()
    data class Failed(val message: String, val recoverableByRerun: Boolean = false) : RunAllStage()
}

private const val WORKFLOW_PATH = ".github/workflows/android-build.yml"
private const val WORKFLOW_FILE_ID = "android-build.yml"

/**
 * End-to-end "RUN ALL" pipeline:
 * save tabs -> push project -> verify repo/branch -> ensure workflow file exists (push a
 * default one if missing) -> dispatch workflow_dispatch -> locate the new run -> poll run/jobs
 * -> download+unzip the APK artifact once the run completes successfully.
 *
 * IMPORTANT: workflow_dispatch only works for a workflow file that already exists on the
 * default branch at the time GitHub indexes it — if we just pushed android-build.yml for the
 * first time, the dispatch call can 404 for a short period (or until the next push). We surface
 * that as a [RunAllStage.Failed] with recoverableByRerun = true so the UI can tell the user to
 * press RUN ALL again.
 */
class RunAllUseCase(
    private val gitHubRepository: GitHubRepository,
    private val pushProjectUseCase: PushProjectUseCase,
    private val pollBuildUseCase: PollBuildUseCase,
    private val downloadArtifactUseCase: DownloadArtifactUseCase,
    private val defaultWorkflowYaml: String
) {

    suspend fun execute(
        owner: String,
        repo: String,
        branch: String,
        projectRoot: File,
        buildVariant: BuildVariant,
        saveAllTabs: suspend () -> Unit,
        onStage: (RunAllStage) -> Unit
    ) {
        onStage(RunAllStage.SavingTabs)
        saveAllTabs()

        onStage(RunAllStage.Pushing)
        val pushOutcome = pushProjectUseCase.execute(
            owner, repo, branch, projectRoot,
            commitMessage = "NERO APK Builder: project sync"
        ) { /* fine-grained progress surfaced via Console screen's own collector */ }

        if (pushOutcome is PushProgress.Failed) {
            onStage(RunAllStage.Failed(pushOutcome.message))
            return
        }

        onStage(RunAllStage.VerifyingRepo)
        val repoResult = gitHubRepository.getRepo(owner, repo)
        if (repoResult is GitHubResult.ApiError) {
            onStage(RunAllStage.Failed("Could not verify repository: ${repoResult.message}"))
            return
        }
        if (repoResult is GitHubResult.NetworkError) {
            onStage(RunAllStage.Failed("Network error verifying repository: ${repoResult.throwable.message}"))
            return
        }

        onStage(RunAllStage.CheckingWorkflow)
        val workflowExists = checkWorkflowExists(owner, repo, branch)
        var justCreatedWorkflow = false

        if (!workflowExists) {
            onStage(RunAllStage.PushingWorkflow)
            val workflowFile = File(projectRoot, WORKFLOW_PATH)
            workflowFile.parentFile?.mkdirs()
            workflowFile.writeText(defaultWorkflowYaml)

            val pushWorkflowOutcome = pushProjectUseCase.execute(
                owner, repo, branch, projectRoot,
                commitMessage = "NERO APK Builder: add default Android build workflow"
            ) { }
            if (pushWorkflowOutcome is PushProgress.Failed) {
                onStage(RunAllStage.Failed("Failed to push default workflow: ${pushWorkflowOutcome.message}"))
                return
            }
            justCreatedWorkflow = true
        }

        onStage(RunAllStage.Dispatching)
        val dispatchResult = gitHubRepository.dispatchWorkflow(
            owner, repo, WORKFLOW_FILE_ID, branch,
            mapOf("build_variant" to buildVariant.name.lowercase())
        )

        if (dispatchResult is GitHubResult.ApiError) {
            if (dispatchResult.code == 404) {
                val msg = if (justCreatedWorkflow) {
                    "Workflow file was just added to the repo — GitHub hasn't indexed it for " +
                        "workflow_dispatch yet. Press RUN ALL again in a few seconds."
                } else {
                    "Workflow dispatch endpoint not found (404): ${dispatchResult.message}"
                }
                onStage(RunAllStage.Failed(msg, recoverableByRerun = true))
                return
            }
            onStage(RunAllStage.Failed("Failed to dispatch workflow: ${dispatchResult.message}"))
            return
        }
        if (dispatchResult is GitHubResult.NetworkError) {
            onStage(RunAllStage.Failed("Network error dispatching workflow: ${dispatchResult.throwable.message}"))
            return
        }

        onStage(RunAllStage.LocatingRun)
        // GitHub needs a moment to register the dispatched run before it shows up in the list.
        val dispatchedAt = System.currentTimeMillis()
        var runId: Long? = null
        for (attempt in 1..10) {
            delay(2000L)
            val runsResult = gitHubRepository.listWorkflowRuns(owner, repo, branch)
            if (runsResult is GitHubResult.Success) {
                val candidate = runsResult.data
                    .filter { (parseGitHubInstant(it.createdAt) ?: 0L) >= dispatchedAt - 15_000L }
                    .maxByOrNull { parseGitHubInstant(it.createdAt) ?: 0L }
                if (candidate != null) {
                    runId = candidate.id
                    break
                }
            }
        }

        val resolvedRunId = runId
        if (resolvedRunId == null) {
            onStage(RunAllStage.Failed("Dispatched workflow but could not locate the new run. Check the Console tab manually."))
            return
        }

        var finalStatus: String? = null
        var finalConclusion: String? = null
        pollBuildUseCase.poll(owner, repo, resolvedRunId).collect { state ->
            onStage(RunAllStage.Polling(state))
            finalStatus = state.run.status
            finalConclusion = state.run.conclusion
        }

        if (finalStatus != "completed" || finalConclusion != "success") {
            onStage(RunAllStage.Failed("Build finished with status=$finalStatus conclusion=$finalConclusion"))
            return
        }

        onStage(RunAllStage.DownloadingArtifact(resolvedRunId))
        val artifactsResult = gitHubRepository.listArtifacts(owner, repo, resolvedRunId)
        val artifacts = when (artifactsResult) {
            is GitHubResult.Success -> artifactsResult.data
            else -> emptyList()
        }
        val apkArtifact = artifacts.firstOrNull()
        if (apkArtifact == null) {
            onStage(RunAllStage.Failed("Build succeeded but no artifact was found to download"))
            return
        }

        val fileName = "${repo}-${buildVariant.name.lowercase()}-run$resolvedRunId.apk"
        when (
            val downloadResult = downloadArtifactUseCase.execute(apkArtifact.archiveDownloadUrl, fileName) { pct ->
                onStage(RunAllStage.DownloadingArtifact(resolvedRunId, pct))
            }
        ) {
            is DownloadArtifactResult.Success -> onStage(RunAllStage.Completed(downloadResult.apkFile, resolvedRunId))
            is DownloadArtifactResult.Failed -> onStage(RunAllStage.Failed(downloadResult.message))
        }
    }

    private suspend fun checkWorkflowExists(owner: String, repo: String, branch: String): Boolean {
        val result = gitHubRepository.getRepoFileContent(owner, repo, WORKFLOW_PATH, branch)
        return result is GitHubResult.Success
    }
}

/** Minimal base64 helper kept here so domain layer doesn't need an Android import elsewhere. */
internal fun encodeBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
