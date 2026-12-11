package com.nero.apkbuilder.data.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Direct java.io.File based file manager. No Storage Access Framework pickers are used:
 * the user explicitly wants raw filesystem access for a developer/sideload tool.
 *
 * Permission model:
 *  - API 28-29: legacy READ/WRITE_EXTERNAL_STORAGE runtime permissions
 *    (manifest also sets requestLegacyExternalStorage="true" to opt out of scoped storage).
 *  - API 30+: MANAGE_EXTERNAL_STORAGE ("All files access"), granted via the system settings
 *    screen (ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION), checked with
 *    Environment.isExternalStorageManager().
 *
 * NOTE: MANAGE_EXTERNAL_STORAGE is heavily restricted on the Play Store (only allowed for file
 * managers, backup, antivirus, etc). This app is intended for sideloaded/developer use; see the
 * comment in AndroidManifest.xml.
 */
class FileManagerRepository(private val context: Context) {

    fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val readGranted = context.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            val writeGranted = context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            readGranted && writeGranted
        }
    }

    fun legacyPermissionsNeeded(): Array<String> = arrayOf(
        android.Manifest.permission.READ_EXTERNAL_STORAGE,
        android.Manifest.permission.WRITE_EXTERNAL_STORAGE
    )

    /** Intent to request MANAGE_EXTERNAL_STORAGE on API 30+. */
    fun buildManageStorageIntent(): Intent {
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        intent.data = Uri.parse("package:${context.packageName}")
        return intent
    }

    fun rootDirectory(): File = Environment.getExternalStorageDirectory()

    suspend fun listDirectory(dir: File, showHidden: Boolean = true): List<FileNode> = withContext(Dispatchers.IO) {
        val files = dir.listFiles() ?: return@withContext emptyList()
        files
            .filter { showHidden || !it.name.startsWith(".") }
            .map { FileNode(it) }
            .sortedWith(compareByDescending<FileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    suspend fun search(dir: File, query: String, maxResults: Int = 200): List<FileNode> = withContext(Dispatchers.IO) {
        val results = mutableListOf<FileNode>()
        fun walk(current: File) {
            if (results.size >= maxResults) return
            val children = current.listFiles() ?: return
            for (child in children) {
                if (results.size >= maxResults) return
                if (child.name == ".git") continue
                if (child.name.contains(query, ignoreCase = true)) {
                    results.add(FileNode(child))
                }
                if (child.isDirectory) walk(child)
            }
        }
        walk(dir)
        results
    }

    suspend fun createFile(parent: File, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(parent, name)
            if (target.exists()) error("File already exists: $name")
            if (!target.createNewFile()) error("Failed to create file: $name")
            target
        }
    }

    suspend fun createFolder(parent: File, name: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(parent, name)
            if (target.exists()) error("Folder already exists: $name")
            if (!target.mkdirs()) error("Failed to create folder: $name")
            target
        }
    }

    suspend fun rename(file: File, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val target = File(file.parentFile, newName)
            if (target.exists()) error("Target already exists: $newName")
            if (!file.renameTo(target)) error("Rename failed for ${file.name}")
            target
        }
    }

    suspend fun delete(file: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!deleteRecursively(file)) error("Delete failed for ${file.name}")
        }
    }

    private fun deleteRecursively(file: File): Boolean {
        if (file.isDirectory) {
            file.listFiles()?.forEach { deleteRecursively(it) }
        }
        return file.delete()
    }

    suspend fun copy(source: File, destinationDir: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(destinationDir, source.name)
            copyRecursively(source, dest)
            dest
        }
    }

    private fun copyRecursively(source: File, dest: File) {
        if (source.isDirectory) {
            dest.mkdirs()
            source.listFiles()?.forEach { copyRecursively(it, File(dest, it.name)) }
        } else {
            FileInputStream(source).use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    suspend fun move(source: File, destinationDir: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(destinationDir, source.name)
            if (!source.renameTo(dest)) {
                copyRecursively(source, dest)
                deleteRecursively(source)
            }
            dest
        }
    }

    suspend fun readText(file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching { file.readText(Charsets.UTF_8) }
    }

    suspend fun writeText(file: File, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { file.writeText(content, Charsets.UTF_8) }
    }

    /**
     * Recursively enumerates every regular file under [projectRoot] for a GitHub push,
     * skipping the `.git` directory but including dotfiles and `.github/workflows`.
     * Returned paths are relative, using '/' separators as required by the Git Data API.
     */
    suspend fun enumerateProjectFiles(projectRoot: File): List<Pair<String, File>> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Pair<String, File>>()
        fun walk(dir: File) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (child.name == ".git") continue
                if (child.isDirectory) {
                    walk(child)
                } else {
                    val relativePath = child.relativeTo(projectRoot).path.replace(File.separatorChar, '/')
                    result.add(relativePath to child)
                }
            }
        }
        walk(projectRoot)
        result
    }

    /** Heuristic binary detection: look for a NUL byte in the first chunk of the file. */
    suspend fun isBinaryFile(file: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            FileInputStream(file).use { stream ->
                val buffer = ByteArray(8192)
                val read = stream.read(buffer)
                if (read <= 0) return@withContext false
                for (i in 0 until read) {
                    if (buffer[i].toInt() == 0) return@withContext true
                }
                false
            }
        }.getOrDefault(true)
    }
}
