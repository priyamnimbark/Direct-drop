package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "upload_history",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["provider"])
    ]
)
data class UploadRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val localUri: String,
    val thumbnailPath: String? = null,
    val remoteUrl: String,
    val provider: String,
    val fileName: String,
    val fileSizeFormatted: String,
    val timestamp: Long = System.currentTimeMillis()
)
