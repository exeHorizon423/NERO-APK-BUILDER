package com.nero.apkbuilder.domain

import android.util.Base64
import com.nero.apkbuilder.data.files.FileManagerRepository
import com.nero.apkbuilder.data.github.GitHubRepository
import com.nero.apkbuilder.data.github.GitHubResult
import com.nero.apkbuilder.data.github.dto.TreeEntryDto
import java.io.File

sealed class PushProgress {
    data class Stage(val label: String) : PushProgress()
    data class UploadingFile(val index: Int, val total: Int, val path: String) : PushProgress()
    data class Done(val commitSha: String) : PushProgress()
    data class Failed(val message: String) : PushProgress()
}

/**
 * Implements the GitHub Git Data API flow to push an entire local project folder without a
 * local git binary:
 *  1. Resolve current branch head (or detect an empty/new repo with no ref yet).
 *  2. Create a blob per file (base64 for binaries, utf-8 for text).
 *  3. Build a single tree referencing all blobs, layered on base_tree = current head tree.
 *  4. Create a commit pointing at the new tree, parent = current head commit (or no parents
 *     if the repo/branch is empty).
 *  5. Update (or create) the branch ref to point at the new commit.
 */
class PushProjectUseCase(
    private val gitHubRepository: GitHubRepository,
    private val fileManagerRepository: FileManagerRepository
) {

    suspend fun execute(
        owner: String,
        repo: String,
        branch: String,
        projectRoot: File,
        commitMessage: String,
        onProgress: (PushProgress) -> Unit
    ): PushProgress {
        onProgress(PushProgress.Stage("Resolving branch head"))

        var parentCommitSha: String? = null
        var baseTreeSha: String? = null

        val refResult = gitHubRepository.getBranchRef(owner, repo, branch)
        when (refResult) {
            is GitHubResult.Success -> {
                parentCommitSha = refResult.data.`object`.sha
                val treeResult = gitHubRepository.getCommitTreeSha(owner, repo, parentCommitSha)
                if (treeResult is GitHubResult.Success) {
                    baseTreeSha = treeResult.data
                }
            }
            is GitHubResult.ApiError -> {
                if (refResult.code != 404) {
                    val msg = "Failed to resolve branch ref: ${refResult.message}"
                    onProgress(PushProgress.Failed(msg))
                    return PushProgress.Failed(msg)
                }
                // 404 => empty/new repo, no ref yet. We'll create the first commit with no parents.
            }
            is GitHubResult.NetworkError -> {
                val msg = "Network error resolving branch: ${refResult.throwable.message}"
                onProgress(PushProgress.Failed(msg))
                return PushProgress.Failed(msg)
            }
        }

        onProgress(PushProgress.Stage("Scanning project files"))
        val files = fileManagerRepository.enumerateProjectFiles(projectRoot)
        if (files.isEmpty()) {
            val msg = "No files found under ${projectRoot.absolutePath}"
            onProgress(PushProgress.Failed(msg))
            return PushProgress.Failed(msg)
        }

        onProgress(PushProgress.Stage("Uploading ${files.size} files as blobs"))
        val treeEntries = mutableListOf<TreeEntryDto>()

        files.forEachIndexed { index, (relativePath, file) ->
            onProgress(PushProgress.UploadingFile(index + 1, files.size, relativePath))
            val isBinary = fileManagerRepository.isBinaryFile(file)
            val bytes = file.readBytes()
            val content = if (isBinary) {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            } else {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
            // We always send base64 to the blob endpoint regardless of text/binary — GitHub
            // accepts base64 for any content type, which sidesteps encoding edge cases for
            // text files containing unusual characters.
            val blobResult = gitHubRepository.createBlob(owner, repo, content, isBase64 = true)
            when (blobResult) {
                is GitHubResult.Success -> {
                    treeEntries.add(TreeEntryDto(path = relativePath, mode = "100644", type = "blob", sha = blobResult.data))
                }
                is GitHubResult.ApiError -> {
                    val msg = "Failed to upload $relativePath: ${blobResult.message}"
                    onProgress(PushProgress.Failed(msg))
                    return PushProgress.Failed(msg)
                }
                is GitHubResult.NetworkError -> {
                    val msg = "Network error uploading $relativePath: ${blobResult.throwable.message}"
                    onProgress(PushProgress.Failed(msg))
                    return PushProgress.Failed(msg)
                }
            }
        }

        onProgress(PushProgress.Stage("Creating tree"))
        val treeResult = gitHubRepository.createTree(owner, repo, treeEntries, baseTreeSha)
        val newTreeSha = when (treeResult) {
            is GitHubResult.Success -> treeResult.data
            is GitHubResult.ApiError -> {
                val msg = "Failed to create tree: ${treeResult.message}"
                onProgress(PushProgress.Failed(msg)); return PushProgress.Failed(msg)
            }
            is GitHubResult.NetworkError -> {
                val msg = "Network error creating tree: ${treeResult.throwable.message}"
                onProgress(PushProgress.Failed(msg)); return PushProgress.Failed(msg)
            }
        }

        onProgress(PushProgress.Stage("Creating commit"))
        val parents = if (parentCommitSha != null) listOf(parentCommitSha) else emptyList()
        val commitResult = gitHubRepository.createCommit(owner, repo, commitMessage, newTreeSha, parents)
        val newCommitSha = when (commitResult) {
            is GitHubResult.Success -> commitResult.data
            is GitHubResult.ApiError -> {
                val msg = "Failed to create commit: ${commitResult.message}"
                onProgress(PushProgress.Failed(msg)); return PushProgress.Failed(msg)
            }
            is GitHubResult.NetworkError -> {
                val msg = "Network error creating commit: ${commitResult.throwable.message}"
                onProgress(PushProgress.Failed(msg)); return PushProgress.Failed(msg)
            }
        }

        onProgress(PushProgress.Stage("Updating branch ref"))
        val refUpdateResult = if (parentCommitSha != null) {
            gitHubRepository.updateRef(owner, repo, branch, newCommitSha)
        } else {
            gitHubRepository.createRef(owner, repo, branch, newCommitSha)
        }

        return when (refUpdateResult) {
            is GitHubResult.Success -> {
                val done = PushProgress.Done(newCommitSha)
                onProgress(done)
                done
            }
            is GitHubResult.ApiError -> {
                val msg = "Failed to update ref: ${refUpdateResult.message}"
                onProgress(PushProgress.Failed(msg)); PushProgress.Failed(msg)
            }
            is GitHubResult.NetworkError -> {
                val msg = "Network error updating ref: ${refUpdateResult.throwable.message}"
                onProgress(PushProgress.Failed(msg)); PushProgress.Failed(msg)
            }
        }
    }
}
