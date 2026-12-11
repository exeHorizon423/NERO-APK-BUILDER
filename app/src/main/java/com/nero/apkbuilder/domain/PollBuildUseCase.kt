package com.nero.apkbuilder.domain

import com.nero.apkbuilder.data.github.GitHubRepository
import com.nero.apkbuilder.data.github.GitHubResult
import com.nero.apkbuilder.data.github.dto.WorkflowJobDto
import com.nero.apkbuilder.data.github.dto.WorkflowRunDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import java.time.Instant
import java.time.format.DateTimeParseException

data class BuildPollState(
    val run: WorkflowRunDto,
    val jobs: List<WorkflowJobDto>,
    val elapsedSeconds: Long
)

/**
 * Parses a GitHub ISO-8601 timestamp (e.g. "2026-12-11T10:15:30Z") into epoch millis.
 * Returns null for blank/unparseable input instead of fabricating a value.
 */
fun parseGitHubInstant(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return try {
        Instant.parse(raw).toEpochMilli()
    } catch (e: DateTimeParseException) {
        null
    }
}

/**
 * Polls a workflow run (and its jobs) until it reaches `completed`, emitting a [BuildPollState]
 * every tick. Elapsed time is computed strictly from `run_started_at`/`updated_at`, never
 * fabricated: before `run_started_at` exists we report elapsed = 0.
 */
class PollBuildUseCase(private val gitHubRepository: GitHubRepository) {

    fun poll(owner: String, repo: String, runId: Long, intervalMillis: Long = 5000L) = flow {
        while (true) {
            val runResult = gitHubRepository.getWorkflowRun(owner, repo, runId)
            val run = when (runResult) {
                is GitHubResult.Success -> runResult.data
                is GitHubResult.ApiError -> throw IllegalStateException("GitHub API error ${runResult.code}: ${runResult.message}")
                is GitHubResult.NetworkError -> throw runResult.throwable
            }

            val jobsResult = gitHubRepository.listRunJobs(owner, repo, runId)
            val jobs = when (jobsResult) {
                is GitHubResult.Success -> jobsResult.data
                else -> emptyList()
            }

            val startedAt = parseGitHubInstant(run.runStartedAt)
            val updatedAt = parseGitHubInstant(run.updatedAt)
            val elapsedSeconds = when {
                startedAt == null -> 0L
                run.status == "completed" && updatedAt != null -> ((updatedAt - startedAt) / 1000L).coerceAtLeast(0L)
                else -> ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
            }

            emit(BuildPollState(run, jobs, elapsedSeconds))

            if (run.status == "completed") break
            delay(intervalMillis)
        }
    }
}
