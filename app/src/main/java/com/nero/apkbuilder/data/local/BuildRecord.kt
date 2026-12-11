package com.nero.apkbuilder.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "build_records")
data class BuildRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val repoFullName: String,
    val workflowRunId: Long,
    val buildNumber: Int,
    val apkFileName: String?,
    val localApkPath: String?,
    val startedAt: Long?,     // epoch millis, from run_started_at
    val finishedAt: Long?,    // epoch millis, from updated_at when completed
    val durationSeconds: Long?,
    val apkSizeBytes: Long?,
    val status: String,       // queued | in_progress | completed
    val conclusion: String?,  // success | failure | cancelled | null
    val buildVariant: String, // debug | release
    val createdAt: Long = System.currentTimeMillis()
)
