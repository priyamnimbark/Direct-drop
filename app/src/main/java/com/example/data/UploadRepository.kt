package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class UploadRepository(
    private val uploadService: UploadService,
    private val uploadDao: UploadDao
) {
    val historyRecords: Flow<List<UploadRecord>> = uploadDao.getAllRecords()

    suspend fun uploadAndSave(
        uri: Uri,
        provider: UploadProvider,
        compress: Boolean,
        onProviderAttempt: (UploadProvider) -> Unit = {},
        onProgress: (Float) -> Unit
    ): Result<UploadResult> {
        val result = uploadService.uploadImage(
            uri = uri,
            preferredProvider = provider,
            compress = compress,
            onProviderAttempt = onProviderAttempt,
            onProgress = onProgress
        )
        if (result.isSuccess) {
            val uploadData = result.getOrThrow()
            uploadDao.insertRecord(
                UploadRecord(
                    localUri = uri.toString(),
                    thumbnailPath = uploadData.thumbnailPath,
                    remoteUrl = uploadData.directUrl,
                    provider = uploadData.providerUsed.displayName,
                    fileName = uploadData.fileName,
                    fileSizeFormatted = uploadData.fileSizeFormatted
                )
            )
        }
        return result
    }

    fun getImageSizeBytes(uri: Uri): Long {
        return uploadService.getImageSizeBytes(uri)
    }

    fun formatBytes(bytes: Long): String {
        return uploadService.formatBytes(bytes)
    }

    fun clearCameraCaptures(exceptUri: Uri? = null) {
        uploadService.clearCameraCaptures(exceptUri)
    }

    suspend fun deleteRecord(id: Long) = withContext(Dispatchers.IO) {
        val record = uploadDao.getRecordById(id)
        uploadDao.deleteById(id)
        uploadService.deleteThumbnailSafely(record?.thumbnailPath)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        val paths = uploadDao.getAllThumbnailPaths()
        uploadDao.clearAll()
        paths.forEach { uploadService.deleteThumbnailSafely(it) }
        uploadService.clearAllThumbnails()
    }
}
