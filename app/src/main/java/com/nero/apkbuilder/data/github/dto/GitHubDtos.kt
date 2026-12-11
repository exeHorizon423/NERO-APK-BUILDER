package com.nero.apkbuilder.data.github.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// ---------- User / Auth ----------

@JsonClass(generateAdapter = true)
data class GitHubUserDto(
    val login: String,
    val id: Long,
    @Json(name = "avatar_url") val avatarUrl: String?,
    val name: String?,
    val email: String?,
    @Json(name = "html_url") val htmlUrl: String?
)

// ---------- Repositories ----------

@JsonClass(generateAdapter = true)
data class RepoOwnerDto(
    val login: String,
    @Json(name = "avatar_url") val avatarUrl: String?
)

@JsonClass(generateAdapter = true)
data class RepoDto(
    val id: Long,
    val name: String,
    @Json(name = "full_name") val fullName: String,
    val owner: RepoOwnerDto,
    val private: Boolean,
    @Json(name = "default_branch") val defaultBranch: String,
    @Json(name = "updated_at") val updatedAt: String,
    @Json(name = "html_url") val htmlUrl: String,
    val description: String?
)

@JsonClass(generateAdapter = true)
data class CreateRepoRequest(
    val name: String,
    val description: String? = null,
    val private: Boolean = true,
    @Json(name = "auto_init") val autoInit: Boolean = true
)

// ---------- Git Data API ----------

@JsonClass(generateAdapter = true)
data class RefObjectDto(
    val sha: String,
    val type: String,
    val url: String
)

@JsonClass(generateAdapter = true)
data class GitRefDto(
    val ref: String,
    @Json(name = "node_id") val nodeId: String?,
    val url: String?,
    val `object`: RefObjectDto
)

@JsonClass(generateAdapter = true)
data class CreateBlobRequest(
    val content: String,
    val encoding: String // "base64" or "utf-8"
)

@JsonClass(generateAdapter = true)
data class CreateBlobResponse(
    val sha: String,
    val url: String
)

@JsonClass(generateAdapter = true)
data class TreeEntryDto(
    val path: String,
    val mode: String, // "100644" normal file, "100755" executable
    val type: String, // "blob"
    val sha: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateTreeRequest(
    val tree: List<TreeEntryDto>,
    @Json(name = "base_tree") val baseTree: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateTreeResponse(
    val sha: String,
    val url: String
)

@JsonClass(generateAdapter = true)
data class CommitAuthorDto(
    val name: String,
    val email: String
)

@JsonClass(generateAdapter = true)
data class CreateCommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>,
    val author: CommitAuthorDto? = null
)

@JsonClass(generateAdapter = true)
data class CreateCommitResponse(
    val sha: String,
    val url: String
)

@JsonClass(generateAdapter = true)
data class CommitDto(
    val sha: String,
    val commit: CommitInfoDto
)

@JsonClass(generateAdapter = true)
data class CommitInfoDto(
    val tree: RefObjectDto
)

@JsonClass(generateAdapter = true)
data class UpdateRefRequest(
    val sha: String,
    val force: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CreateRefRequest(
    val ref: String, // e.g. "refs/heads/main"
    val sha: String
)

// ---------- Actions: workflows / runs / jobs / artifacts ----------

@JsonClass(generateAdapter = true)
data class WorkflowDispatchRequest(
    val ref: String,
    val inputs: Map<String, String> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class WorkflowRunsResponseDto(
    @Json(name = "total_count") val totalCount: Int,
    @Json(name = "workflow_runs") val workflowRuns: List<WorkflowRunDto>
)

@JsonClass(generateAdapter = true)
data class WorkflowRunDto(
    val id: Long,
    val name: String?,
    @Json(name = "head_branch") val headBranch: String?,
    @Json(name = "head_sha") val headSha: String?,
    val status: String?, // queued, in_progress, completed
    val conclusion: String?, // success, failure, cancelled, etc.
    @Json(name = "run_number") val runNumber: Int,
    @Json(name = "created_at") val createdAt: String,
    @Json(name = "updated_at") val updatedAt: String,
    @Json(name = "run_started_at") val runStartedAt: String?,
    @Json(name = "html_url") val htmlUrl: String?
)

@JsonClass(generateAdapter = true)
data class WorkflowJobsResponseDto(
    @Json(name = "total_count") val totalCount: Int,
    val jobs: List<WorkflowJobDto>
)

@JsonClass(generateAdapter = true)
data class WorkflowJobDto(
    val id: Long,
    @Json(name = "run_id") val runId: Long,
    val name: String,
    val status: String?,
    val conclusion: String?,
    @Json(name = "started_at") val startedAt: String?,
    @Json(name = "completed_at") val completedAt: String?,
    val steps: List<WorkflowStepDto>?
)

@JsonClass(generateAdapter = true)
data class WorkflowStepDto(
    val name: String,
    val status: String?,
    val conclusion: String?,
    val number: Int,
    @Json(name = "started_at") val startedAt: String?,
    @Json(name = "completed_at") val completedAt: String?
)

@JsonClass(generateAdapter = true)
data class ArtifactsResponseDto(
    @Json(name = "total_count") val totalCount: Int,
    val artifacts: List<ArtifactDto>
)

@JsonClass(generateAdapter = true)
data class ArtifactDto(
    val id: Long,
    val name: String,
    @Json(name = "size_in_bytes") val sizeInBytes: Long,
    val expired: Boolean,
    @Json(name = "archive_download_url") val archiveDownloadUrl: String
)

@JsonClass(generateAdapter = true)
data class GitHubApiErrorDto(
    val message: String?,
    @Json(name = "documentation_url") val documentationUrl: String?
)
