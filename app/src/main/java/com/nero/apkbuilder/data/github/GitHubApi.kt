package com.nero.apkbuilder.data.github

import com.nero.apkbuilder.data.github.dto.ArtifactsResponseDto
import com.nero.apkbuilder.data.github.dto.CommitDto
import com.nero.apkbuilder.data.github.dto.CreateBlobRequest
import com.nero.apkbuilder.data.github.dto.CreateBlobResponse
import com.nero.apkbuilder.data.github.dto.CreateCommitRequest
import com.nero.apkbuilder.data.github.dto.CreateCommitResponse
import com.nero.apkbuilder.data.github.dto.CreateRefRequest
import com.nero.apkbuilder.data.github.dto.CreateRepoRequest
import com.nero.apkbuilder.data.github.dto.CreateTreeRequest
import com.nero.apkbuilder.data.github.dto.CreateTreeResponse
import com.nero.apkbuilder.data.github.dto.GitHubUserDto
import com.nero.apkbuilder.data.github.dto.GitRefDto
import com.nero.apkbuilder.data.github.dto.RepoDto
import com.nero.apkbuilder.data.github.dto.UpdateRefRequest
import com.nero.apkbuilder.data.github.dto.WorkflowDispatchRequest
import com.nero.apkbuilder.data.github.dto.WorkflowJobsResponseDto
import com.nero.apkbuilder.data.github.dto.WorkflowRunDto
import com.nero.apkbuilder.data.github.dto.WorkflowRunsResponseDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

/**
 * Retrofit interface for the GitHub REST + Git Data API.
 * All calls go through [AuthInterceptor], which attaches `Authorization: token <PAT>` only
 * when the request host is api.github.com (see AuthInterceptor for the redirect-safety reasoning).
 */
interface GitHubApi {

    // ---- Auth / user ----
    @GET("user")
    suspend fun getAuthenticatedUser(): Response<GitHubUserDto>

    // ---- Repositories ----
    @GET("user/repos")
    suspend fun listRepos(
        @Query("sort") sort: String = "updated",
        @Query("direction") direction: String = "desc",
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1,
        @Query("affiliation") affiliation: String = "owner,collaborator,organization_member"
    ): Response<List<RepoDto>>

    @POST("user/repos")
    suspend fun createRepo(@Body body: CreateRepoRequest): Response<RepoDto>

    @GET("repos/{owner}/{repo}")
    suspend fun getRepo(@Path("owner") owner: String, @Path("repo") repo: String): Response<RepoDto>

    // ---- Git refs ----
    @GET("repos/{owner}/{repo}/git/ref/heads/{branch}")
    suspend fun getBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch") branch: String
    ): Response<GitRefDto>

    @POST("repos/{owner}/{repo}/git/refs")
    suspend fun createRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateRefRequest
    ): Response<GitRefDto>

    @PATCH("repos/{owner}/{repo}/git/refs/heads/{branch}")
    suspend fun updateRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch") branch: String,
        @Body body: UpdateRefRequest
    ): Response<GitRefDto>

    // ---- Git commits / trees / blobs ----
    @GET("repos/{owner}/{repo}/git/commits/{sha}")
    suspend fun getCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("sha") sha: String
    ): Response<CommitDto>

    @POST("repos/{owner}/{repo}/git/blobs")
    suspend fun createBlob(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateBlobRequest
    ): Response<CreateBlobResponse>

    @POST("repos/{owner}/{repo}/git/trees")
    suspend fun createTree(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateTreeRequest
    ): Response<CreateTreeResponse>

    @POST("repos/{owner}/{repo}/git/commits")
    suspend fun createCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateCommitRequest
    ): Response<CreateCommitResponse>

    // ---- Actions: workflows ----
    @POST("repos/{owner}/{repo}/actions/workflows/{workflowFile}/dispatches")
    suspend fun dispatchWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflowFile") workflowFile: String,
        @Body body: WorkflowDispatchRequest
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun listWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("branch") branch: String? = null,
        @Query("per_page") perPage: Int = 10,
        @Query("page") page: Int = 1
    ): Response<WorkflowRunsResponseDto>

    @GET("repos/{owner}/{repo}/actions/runs/{runId}")
    suspend fun getWorkflowRun(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<WorkflowRunDto>

    @GET("repos/{owner}/{repo}/actions/runs/{runId}/jobs")
    suspend fun listRunJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<WorkflowJobsResponseDto>

    @GET("repos/{owner}/{repo}/actions/runs/{runId}/artifacts")
    suspend fun listRunArtifacts(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long
    ): Response<ArtifactsResponseDto>

    @Streaming
    @GET
    suspend fun downloadFromUrl(@Url url: String): Response<ResponseBody>

    @Streaming
    @GET("repos/{owner}/{repo}/actions/jobs/{jobId}/logs")
    suspend fun getJobLogs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("jobId") jobId: Long
    ): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getContents(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path") path: String,
        @Query("ref") ref: String? = null
    ): Response<ResponseBody>
}
