package com.nero.apkbuilder.data.files

import java.io.File

data class FileNode(
    val file: File,
    val name: String = file.name,
    val isDirectory: Boolean = file.isDirectory,
    val sizeBytes: Long = if (file.isFile) file.length() else 0L,
    val lastModified: Long = file.lastModified(),
    val isHidden: Boolean = file.name.startsWith("."),
    val path: String = file.absolutePath
)
