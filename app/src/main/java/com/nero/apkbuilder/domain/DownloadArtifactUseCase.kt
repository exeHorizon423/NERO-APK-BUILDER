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

    /**
     * @param onProgress optional callback invoked with 0f..1f as the zip downloads. Based on the
     * zip's Content-Length (close enough to the APK's own size since the zip wrapper adds only a
     * small amount of overhead); when the server doesn't send a length, progress is left at 0f
     * until completion so callers can still show an indeterminate indicator.
     */
    suspend fun execute(
        archiveDownloadUrl: String,
        destinationFileName: String,
        onProgress: (Float) -> Unit = {}
    ): DownloadArtifactResult =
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
            val totalBytes = body.contentLength()

            try {
                val countingStream = if (totalBytes > 0) {
                    ProgressCountingInputStream(body.byteStream(), totalBytes, onProgress)
                } else {
                    body.byteStream()
                }
                ZipInputStream(countingStream).use { zip ->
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
                onProgress(1f)
            } catch (t: Throwable) {
                return@withContext DownloadArtifactResult.Failed("Failed to unzip artifact: ${t.message}")
            } finally {
                body.close()
            }

            DownloadArtifactResult.Success(apkFile, apkFile.length())
        }
}

/** Wraps an InputStream, reporting read progress (0f..1f) against a known total size. */
private class ProgressCountingInputStream(
    private val delegate: java.io.InputStream,
    private val totalBytes: Long,
    private val onProgress: (Float) -> Unit
) : java.io.InputStream() {
    private var bytesRead = 0L

    private fun report() {
        if (totalBytes > 0) onProgress((bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
    }

    override fun read(): Int {
        val b = delegate.read()
        if (b != -1) { bytesRead += 1; report() }
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = delegate.read(b, off, len)
        if (n > 0) { bytesRead += n; report() }
        return n
    }

    override fun close() = delegate.close()
}
