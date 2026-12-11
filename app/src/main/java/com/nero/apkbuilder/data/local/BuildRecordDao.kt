package com.nero.apkbuilder.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BuildRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BuildRecord): Long

    @Update
    suspend fun update(record: BuildRecord)

    @Query("SELECT * FROM build_records ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BuildRecord>>

    @Query("SELECT * FROM build_records WHERE repoFullName = :repoFullName ORDER BY createdAt DESC")
    fun observeForRepo(repoFullName: String): Flow<List<BuildRecord>>

    @Query("SELECT * FROM build_records WHERE workflowRunId = :runId LIMIT 1")
    suspend fun findByRunId(runId: Long): BuildRecord?

    @Query("SELECT * FROM build_records WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): BuildRecord?

    @Query("SELECT * FROM build_records ORDER BY createdAt DESC LIMIT 1")
    suspend fun findLatest(): BuildRecord?

    @Query("DELETE FROM build_records")
    suspend fun clearAll()
}
