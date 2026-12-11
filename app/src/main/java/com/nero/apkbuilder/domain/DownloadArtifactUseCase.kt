package com.nero.apkbuilder.domain

import com.nero.apkbuilder.data.github.GitHubRepository
import com.nero.apkbuilder.data.github.GitHubResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

sealed class DownloadArtifactResult {
    data class Success(val apkFile: File, val sizeBytes: Long) : DownloadArtifactResult()
    data class Failed(val message: String) : DownloadArtifactResult()
}

/**
 * Downloads a GitHub Actions artifact zip (following the 302 redirect to blob storage — the
 * Authorization header is only re-attached by AuthInterceptor if the redirected host happens
 * to still be api.github.com, which it never is for artifact storage) and extracts the first
 * .apk entry found into app-private external files storage.
 */
class DownloadArtifactUseCase(
    private val gitHubRepository: GitHubRepository,
    private val outputDir: File
) {

    suspend fun execute(archiveDownloadUrl: String, destinationFileName: String): DownloadArtifactResult =
        withContext(Dispatchers.IO) {
            val result = gitHubRepository.downloadArtifactZip(archiveDownloadUrl)
            val body = when (result) {
                is GitHubResult.Success -> result.data
                is GitHubResult.ApiError -> return@withContext DownloadArtifactResult.Failed(
                    "Artifact download failed (HTTP ${result.code}): ${result.message}"
                )
                is GitHubResult.NetworkError -> return@withContext DownloadArtifactResult.Failed(
                    "Network error downloading artifact: ${result.throwable.message}"
                )
            }

            if (!outputDir.exists()) outputDir.mkdirs()
            val apkFile = File(outputDir, destinationFileName)

            try {
                ZipInputStream(body.byteStream()).use { zip ->
                    var entry = zip.nextEntry
                    var found = false
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                            apkFile.outputStream().use { out -> zip.copyTo(out) }
                            found = true
                            break
                        }
                        entry = zip.nextEntry
                    }
                    if (!found) {
                        return@withContext DownloadArtifactResult.Failed("Artifact zip did not contain an .apk file")
                    }
                }
            } catch (t: Throwable) {
                return@withContext DownloadArtifactResult.Failed("Failed to unzip artifact: ${t.message}")
            } finally {
                body.close()
            }

            DownloadArtifactResult.Success(apkFile, apkFile.length())
        }
}
