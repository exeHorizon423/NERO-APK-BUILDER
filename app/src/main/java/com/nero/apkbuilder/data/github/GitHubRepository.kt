package com.nero.apkbuilder.data.github

import com.nero.apkbuilder.data.github.dto.ArtifactDto
import com.nero.apkbuilder.data.github.dto.CreateBlobRequest
import com.nero.apkbuilder.data.github.dto.CreateCommitRequest
import com.nero.apkbuilder.data.github.dto.CreateRefRequest
import com.nero.apkbuilder.data.github.dto.CreateRepoRequest
import com.nero.apkbuilder.data.github.dto.CreateTreeRequest
import com.nero.apkbuilder.data.github.dto.GitHubUserDto
import com.nero.apkbuilder.data.github.dto.GitRefDto
import com.nero.apkbuilder.data.github.dto.RepoDto
import com.nero.apkbuilder.data.github.dto.TreeEntryDto
import com.nero.apkbuilder.data.github.dto.UpdateRefRequest
import com.nero.apkbuilder.data.github.dto.WorkflowDispatchRequest
import com.nero.apkbuilder.data.github.dto.WorkflowJobDto
import com.nero.apkbuilder.data.github.dto.WorkflowRunDto
import okhttp3.ResponseBody
import retrofit2.Response

/** Thin wrapper translating raw Retrofit [Response]s into typed [GitHubResult]s. */
sealed class GitHubResult<out T> {
    data class Success<T>(val data: T) : GitHubResult<T>()
    data class ApiError(val code: Int, val message: String) : GitHubResult<Nothing>()
    data class NetworkError(val throwable: Throwable) : GitHubResult<Nothing>()
}

class GitHubRepository(private val api: GitHubApi) {

    private suspend fun <T> safeCall(block: suspend () -> Response<T>): GitHubResult<T> {
        return try {
            val response = block()
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) GitHubResult.Success(body)
                else GitHubResult.Success(Unit as T)
            } else {
                val errorText = response.errorBody()?.string().orEmpty()
                GitHubResult.ApiError(response.code(), errorText.ifBlank { response.message() })
            }
        } catch (t: Throwable) {
            GitHubResult.NetworkError(t)
        }
    }

    suspend fun getAuthenticatedUser(): GitHubResult<GitHubUserDto> = safeCall { api.getAuthenticatedUser() }

    suspend fun listAllRepos(): GitHubResult<List<RepoDto>> {
        val all = mutableListOf<RepoDto>()
        var page = 1
        while (true) {
            val result = safeCall { api.listRepos(page = page) }
            when (result) {
                is GitHubResult.Success -> {
                    all += result.data
                    if (result.data.size < 50) break
                    page++
                }
                is GitHubResult.ApiError, is GitHubResult.NetworkError -> return result
            }
            if (page > 20) break // safety cap
        }
        return GitHubResult.Success(all)
    }

    suspend fun createRepo(name: String, description: String?, private: Boolean): GitHubResult<RepoDto> =
        safeCall { api.createRepo(CreateRepoRequest(name = name, description = description, private = private)) }

    suspend fun getRepo(owner: String, repo: String): GitHubResult<RepoDto> =
        safeCall { api.getRepo(owner, repo) }

    suspend fun getBranchRef(owner: String, repo: String, branch: String): GitHubResult<GitRefDto> =
        safeCall { api.getBranchRef(owner, repo, branch) }

    suspend fun createBlob(owner: String, repo: String, base64OrUtf8Content: String, isBase64: Boolean): GitHubResult<String> {
        val result = safeCall {
            api.createBlob(owner, repo, CreateBlobRequest(base64OrUtf8Content, if (isBase64) "base64" else "utf-8"))
        }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.sha)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun createTree(owner: String, repo: String, entries: List<TreeEntryDto>, baseTree: String?): GitHubResult<String> {
        val result = safeCall { api.createTree(owner, repo, CreateTreeRequest(entries, baseTree)) }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.sha)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun createCommit(owner: String, repo: String, message: String, treeSha: String, parents: List<String>): GitHubResult<String> {
        val result = safeCall { api.createCommit(owner, repo, CreateCommitRequest(message, treeSha, parents)) }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.sha)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun updateRef(owner: String, repo: String, branch: String, commitSha: String, force: Boolean = false): GitHubResult<GitRefDto> =
        safeCall { api.updateRef(owner, repo, branch, UpdateRefRequest(commitSha, force)) }

    suspend fun createRef(owner: String, repo: String, branch: String, commitSha: String): GitHubResult<GitRefDto> =
        safeCall { api.createRef(owner, repo, CreateRefRequest("refs/heads/$branch", commitSha)) }

    suspend fun getCommitTreeSha(owner: String, repo: String, commitSha: String): GitHubResult<String> {
        val result = safeCall { api.getCommit(owner, repo, commitSha) }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.commit.tree.sha)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun dispatchWorkflow(owner: String, repo: String, workflowFile: String, ref: String, inputs: Map<String, String>): GitHubResult<Unit> =
        safeCall { api.dispatchWorkflow(owner, repo, workflowFile, WorkflowDispatchRequest(ref, inputs)) }

    suspend fun listWorkflowRuns(owner: String, repo: String, branch: String?): GitHubResult<List<WorkflowRunDto>> {
        val result = safeCall { api.listWorkflowRuns(owner, repo, branch) }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.workflowRuns)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun getWorkflowRun(owner: String, repo: String, runId: Long): GitHubResult<WorkflowRunDto> =
        safeCall { api.getWorkflowRun(owner, repo, runId) }

    suspend fun listRunJobs(owner: String, repo: String, runId: Long): GitHubResult<List<WorkflowJobDto>> {
        val result = safeCall { api.listRunJobs(owner, repo, runId) }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.jobs)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun listArtifacts(owner: String, repo: String, runId: Long): GitHubResult<List<ArtifactDto>> {
        val result = safeCall { api.listRunArtifacts(owner, repo, runId) }
        return when (result) {
            is GitHubResult.Success -> GitHubResult.Success(result.data.artifacts)
            is GitHubResult.ApiError -> result
            is GitHubResult.NetworkError -> result
        }
    }

    suspend fun downloadArtifactZip(downloadUrl: String): GitHubResult<ResponseBody> =
        safeCall { api.downloadFromUrl(downloadUrl) }

    suspend fun getJobLogs(owner: String, repo: String, jobId: Long): GitHubResult<ResponseBody> =
        safeCall { api.getJobLogs(owner, repo, jobId) }

    suspend fun getRepoFileContent(owner: String, repo: String, path: String, ref: String?): GitHubResult<ResponseBody> =
        safeCall { api.getContents(owner, repo, path, ref) }
}
