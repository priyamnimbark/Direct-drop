package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UploadResult(
    val directUrl: String,
    val providerUsed: UploadProvider,
    val fileName: String,
    val fileSizeFormatted: String,
    val thumbnailPath: String?
)

class UploadService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val thumbnailsDir: File
        get() = File(context.filesDir, "thumbnails").apply { mkdirs() }

    suspend fun uploadImage(
        uri: Uri,
        preferredProvider: UploadProvider,
        compress: Boolean,
        onProviderAttempt: (UploadProvider) -> Unit = {},
        onProgress: (Float) -> Unit
    ): Result<UploadResult> = withContext(Dispatchers.IO) {
        val rawMimeType = context.contentResolver.getType(uri)
        if (!SecurityUtils.isAllowedImageMimeType(rawMimeType)) {
            return@withContext Result.failure(
                IllegalArgumentException("Unsupported file type. Please choose a JPG, PNG, GIF, or WebP image.")
            )
        }

        val fileToUpload = if (compress) {
            compressImage(uri) ?: createTempFileFromUri(uri)
        } else {
            createTempFileFromUri(uri)
        } ?: return@withContext Result.failure(IOException("Failed to read selected image"))

        if (fileToUpload.length() <= 0L) {
            fileToUpload.delete()
            return@withContext Result.failure(IOException("Failed to read selected image"))
        }

        try {
            val rawFileName = getFileName(uri)
            val sanitizedBaseName = SecurityUtils.sanitizeFileName(rawFileName)
            val fileName = if (compress && !sanitizedBaseName.endsWith(".jpg", ignoreCase = true)) {
                "${sanitizedBaseName.substringBeforeLast('.')}.jpg"
            } else {
                sanitizedBaseName
            }
            val mimeType = if (compress) "image/jpeg" else (rawMimeType ?: "image/jpeg")
            val fileSizeFormatted = formatBytes(fileToUpload.length())

            val providerOrder = listOf(preferredProvider) +
                UploadProvider.entries.filter { it != preferredProvider }

            var lastError: Throwable? = null
            for (provider in providerOrder) {
                if (fileToUpload.length() > provider.maxSizeBytes) {
                    lastError = IOException("Image exceeds ${provider.displayName} file size limit")
                    continue
                }
                onProviderAttempt(provider)
                val attempt = uploadToProvider(fileToUpload, fileName, mimeType, provider, onProgress)
                if (attempt.isSuccess) {
                    // Generate and persist the 200x200 JPEG thumbnail only after upload succeeds
                    // so failed uploads never leave orphaned files in internal storage.
                    val localThumbPath = generateAndSaveThumbnail(uri)
                    return@withContext Result.success(
                        UploadResult(
                            directUrl = attempt.getOrThrow(),
                            providerUsed = provider,
                            fileName = fileName,
                            fileSizeFormatted = fileSizeFormatted,
                            thumbnailPath = localThumbPath
                        )
                    )
                } else {
                    lastError = attempt.exceptionOrNull()
                }
            }

            return@withContext Result.failure(
                lastError ?: IOException("All upload services failed to respond")
            )
        } finally {
            fileToUpload.delete()
        }
    }

    private fun uploadToProvider(
        file: File,
        fileName: String,
        mimeType: String,
        provider: UploadProvider,
        onProgress: (Float) -> Unit
    ): Result<String> {
        return try {
            val mediaType = mimeType.toMediaTypeOrNull() ?: "application/octet-stream".toMediaTypeOrNull()
            val rawFileBody = file.asRequestBody(mediaType)
            val totalBytes = file.length()

            val progressBody = ProgressRequestBody(rawFileBody) { bytesWritten ->
                if (totalBytes > 0) {
                    val progress = (bytesWritten.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    onProgress(progress)
                }
            }

            val request = when (provider) {
                UploadProvider.CATBOX -> {
                    val multipart = MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("reqtype", "fileupload")
                        .addFormDataPart("fileToUpload", fileName, progressBody)
                        .build()

                    Request.Builder()
                        .url("https://catbox.moe/user/api.php")
                        .header("User-Agent", "DirectDrop-Android/1.0")
                        .post(multipart)
                        .build()
                }

                UploadProvider.LITTERBOX -> {
                    val multipart = MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("reqtype", "fileupload")
                        .addFormDataPart("time", "72h")
                        .addFormDataPart("fileToUpload", fileName, progressBody)
                        .build()

                    Request.Builder()
                        .url("https://litterbox.catbox.moe/resources/internals/api.php")
                        .header("User-Agent", "DirectDrop-Android/1.0")
                        .post(multipart)
                        .build()
                }

                UploadProvider.UGUU -> {
                    val multipart = MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("files[]", fileName, progressBody)
                        .build()

                    Request.Builder()
                        .url("https://uguu.se/upload")
                        .header("User-Agent", "DirectDrop-Android/1.0")
                        .post(multipart)
                        .build()
                }
            }

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(IOException("Upload host rejected request (${response.code})"))
                }

                val bodyString = response.body?.string()?.trim()
                    ?: return Result.failure(IOException("Empty response from hosting service"))

                val directUrl = when (provider) {
                    UploadProvider.CATBOX, UploadProvider.LITTERBOX -> bodyString
                    UploadProvider.UGUU -> {
                        val json = JSONObject(bodyString)
                        val filesArray = json.optJSONArray("files")
                        if (filesArray != null && filesArray.length() > 0) {
                            filesArray.getJSONObject(0).optString("url", "").trim()
                        } else {
                            ""
                        }
                    }
                }

                if (!SecurityUtils.isValidHttpsUrl(directUrl)) {
                    return Result.failure(IOException("Hosting service returned an invalid URL"))
                }

                Result.success(directUrl)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Decodes a sampled bitmap safely using two-pass bounds inspection to avoid OutOfMemoryError
     * on high-resolution photos.
     */
    private fun decodeSampledBitmap(uri: Uri, targetMaxDimension: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        var sampleSize = 1
        while ((srcWidth / (sampleSize * 2)) >= targetMaxDimension &&
            (srcHeight / (sampleSize * 2)) >= targetMaxDimension
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    /**
     * Saves a 200x200 JPEG thumbnail to the app's private internal storage directory
     * so history previews remain accessible even if the user deletes the original gallery photo.
     */
    private fun generateAndSaveThumbnail(uri: Uri): String? {
        return try {
            val decoded = decodeSampledBitmap(uri, 200) ?: return null
            val maxDim = maxOf(decoded.width, decoded.height)
            val scale = if (maxDim > 200) 200f / maxDim else 1f
            val scaledWidth = (decoded.width * scale).toInt().coerceAtLeast(1)
            val scaledHeight = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(decoded, scaledWidth, scaledHeight, true)
            } else {
                decoded
            }

            val thumbFile = File(thumbnailsDir, "thumb_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
            FileOutputStream(thumbFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            if (scaled != decoded) scaled.recycle()
            decoded.recycle()
            thumbFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Safely deletes a cached thumbnail file only if its canonical path resides inside filesDir/thumbnails.
     */
    fun deleteThumbnailSafely(thumbnailPath: String?) {
        if (thumbnailPath.isNullOrBlank()) return
        val file = File(thumbnailPath)
        if (file.exists() && SecurityUtils.isPathWithinDirectory(file, thumbnailsDir)) {
            file.delete()
        }
    }

    /**
     * Removes all cached thumbnail files inside private internal storage.
     */
    fun clearAllThumbnails() {
        val dir = thumbnailsDir
        dir.listFiles()?.forEach { file ->
            if (file.isFile && SecurityUtils.isPathWithinDirectory(file, dir)) {
                file.delete()
            }
        }
    }

    /**
     * Compresses the image to max ~1MB starting at 85% JPEG quality (downscaling dimensions if > 1920px).
     */
    private fun compressImage(uri: Uri): File? {
        return try {
            val decoded = decodeSampledBitmap(uri, 1920) ?: return null
            val tempFile = File.createTempFile("compressed_", ".jpg", context.cacheDir)

            val maxDim = maxOf(decoded.width, decoded.height)
            val targetMaxDim = 1920
            val scale = if (maxDim > targetMaxDim) targetMaxDim.toFloat() / maxDim else 1f
            val width = (decoded.width * scale).toInt().coerceAtLeast(1)
            val height = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(decoded, width, height, true) else decoded

            var quality = 85
            var buffer = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
            val maxTargetBytes = 1024 * 1024 // 1 MB

            while (buffer.size() > maxTargetBytes && quality > 40) {
                quality -= 15
                buffer = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, buffer)
            }

            FileOutputStream(tempFile).use { fos ->
                fos.write(buffer.toByteArray())
            }

            if (scaled != decoded) scaled.recycle()
            decoded.recycle()
            tempFile
        } catch (_: Exception) {
            null
        }
    }

    fun getImageSizeBytes(uri: Uri): Long {
        var size = 0L
        try {
            if (uri.scheme == "file") {
                val fileSize = uri.path?.let { File(it).length() } ?: 0L
                if (fileSize > 0L) return fileSize
            }
            if (uri.scheme == "content") {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (index != -1 && !cursor.isNull(index)) {
                            size = cursor.getLong(index)
                        }
                    }
                }
            }
            if (size <= 0L) {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) {
                        size = afd.length
                    }
                }
            }
            if (size <= 0L) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    size = stream.available().toLong()
                }
            }
        } catch (_: Exception) {
            // Keep size = 0L if metadata is unavailable
        }
        return size
    }

    /**
     * Deletes previous camera capture temp files in cacheDir/camera_captures while optionally
     * keeping the currently previewed file.
     */
    fun clearCameraCaptures(exceptUri: Uri? = null) {
        val captureDir = File(context.cacheDir, "camera_captures")
        if (!captureDir.exists()) return
        val keepPath = exceptUri?.takeIf { it.scheme == "file" }?.path
        captureDir.listFiles()?.forEach { file ->
            if (file.isFile &&
                SecurityUtils.isPathWithinDirectory(file, captureDir) &&
                file.absolutePath != keepPath
            ) {
                file.delete()
            }
        }
    }

    private fun createTempFileFromUri(uri: Uri): File? {
        return try {
            val extension = getExtension(uri)
            val tempFile = File.createTempFile("upload_", ".$extension", context.cacheDir)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            } ?: run {
                tempFile.delete()
                return null
            }
            tempFile
        } catch (_: Exception) {
            null
        }
    }

    private fun getFileName(uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && !cursor.isNull(index)) {
                        result = cursor.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path?.substringAfterLast('/')
        }
        return result
    }

    private fun getExtension(uri: Uri): String {
        val mimeType = context.contentResolver.getType(uri)
        val rawExt = if (mimeType != null) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        } else {
            MimeTypeMap.getFileExtensionFromUrl(uri.toString())
        }
        return SecurityUtils.sanitizeImageExtension(rawExt)
    }

    fun formatBytes(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        val kb = safeBytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$safeBytes B"
        }
    }

    private class ProgressRequestBody(
        private val delegate: RequestBody,
        private val onBytesWritten: (Long) -> Unit
    ) : RequestBody() {
        override fun contentType() = delegate.contentType()
        override fun contentLength() = delegate.contentLength()

        override fun writeTo(sink: BufferedSink) {
            val countingSink = object : ForwardingSink(sink) {
                private var bytesWritten = 0L

                override fun write(source: Buffer, byteCount: Long) {
                    super.write(source, byteCount)
                    bytesWritten += byteCount
                    onBytesWritten(bytesWritten)
                }
            }
            val bufferedSink = countingSink.buffer()
            delegate.writeTo(bufferedSink)
            bufferedSink.flush()
        }
    }
}
