package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UploadDao {
    @Query("SELECT * FROM upload_history ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<UploadRecord>>

    @Query("SELECT * FROM upload_history WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: Long): UploadRecord?

    @Query("SELECT thumbnailPath FROM upload_history WHERE thumbnailPath IS NOT NULL")
    suspend fun getAllThumbnailPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: UploadRecord): Long

    @Query("DELETE FROM upload_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM upload_history")
    suspend fun clearAll()
}
