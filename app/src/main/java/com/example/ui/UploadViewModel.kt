package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.SecurityUtils
import com.example.data.UploadProvider
import com.example.data.UploadRecord
import com.example.data.UploadRepository
import com.example.data.UploadResult
import com.example.data.UploadService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LinkFormat(val label: String, val badge: String) {
    RAW("Raw URL", "URL"),
    MARKDOWN("Markdown", "![image](url)")
}

data class UploadUiState(
    val selectedUri: Uri? = null,
    val selectedImageSizeBytes: Long = 0L,
    val selectedProvider: UploadProvider = UploadProvider.CATBOX,
    val compressImage: Boolean = false, // default OFF per requirement
    val sizeWarningMessage: String? = null,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val statusText: String = "",
    val latestResult: UploadResult? = null,
    val linkFormat: LinkFormat = LinkFormat.RAW,
    val errorMessage: String? = null,
    val copyFeedbackMessage: String? = null
)

class UploadViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: UploadRepository
    private var lastUploadStartElapsedMs: Long = 0L
    private var feedbackJob: Job? = null

    init {
        val database = AppDatabase.getDatabase(application)
        val service = UploadService(application)
        repository = UploadRepository(service, database.uploadDao())
    }

    private val _uiState = MutableStateFlow(UploadUiState())
    val uiState: StateFlow<UploadUiState> = _uiState.asStateFlow()

    val historyRecords: StateFlow<List<UploadRecord>> = repository.historyRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onImageSelected(uri: Uri?) {
        if (uri == null || _uiState.value.isUploading) return
        repository.clearCameraCaptures(exceptUri = uri)
        val sizeBytes = repository.getImageSizeBytes(uri)
        val warning = calculateSizeWarning(sizeBytes, _uiState.value.selectedProvider, _uiState.value.compressImage)

        _uiState.update {
            it.copy(
                selectedUri = uri,
                selectedImageSizeBytes = sizeBytes,
                sizeWarningMessage = warning,
                errorMessage = null,
                uploadProgress = 0f,
                statusText = "Image selected. Starting upload..."
            )
        }
        startUpload(uri)
    }

    fun onProviderSelected(provider: UploadProvider) {
        if (_uiState.value.isUploading) return
        val sizeBytes = _uiState.value.selectedImageSizeBytes
        val warning = calculateSizeWarning(sizeBytes, provider, _uiState.value.compressImage)
        _uiState.update {
            it.copy(
                selectedProvider = provider,
                sizeWarningMessage = warning
            )
        }
    }

    fun onCompressionToggled(enabled: Boolean) {
        if (_uiState.value.isUploading) return
        val warning = calculateSizeWarning(
            _uiState.value.selectedImageSizeBytes,
            _uiState.value.selectedProvider,
            enabled
        )
        _uiState.update {
            it.copy(
                compressImage = enabled,
                sizeWarningMessage = warning
            )
        }
    }

    private fun calculateSizeWarning(sizeBytes: Long, provider: UploadProvider, compressEnabled: Boolean): String? {
        if (sizeBytes <= 0) return null
        if (!compressEnabled && sizeBytes > provider.maxSizeBytes) {
            val formattedSize = repository.formatBytes(sizeBytes)
            return "Image ($formattedSize) exceeds ${provider.displayName}'s ${provider.maxFileSizeLabel} limit. Enable compression below to upload."
        }
        return null
    }

    fun onLinkFormatToggled(format: LinkFormat) {
        _uiState.update { it.copy(linkFormat = format) }
    }

    fun retryUpload() {
        val uri = _uiState.value.selectedUri ?: return
        startUpload(uri)
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun startUpload(uri: Uri) {
        if (_uiState.value.isUploading) return

        // Client-side rate limit guard to prevent rapid duplicate submissions
        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastUploadStartElapsedMs < MIN_UPLOAD_INTERVAL_MS) {
            return
        }
        lastUploadStartElapsedMs = nowElapsed

        val preferredProvider = _uiState.value.selectedProvider
        val shouldCompress = _uiState.value.compressImage

        viewModelScope.launch {
            var activeProvider = preferredProvider
            _uiState.update {
                it.copy(
                    isUploading = true,
                    uploadProgress = 0.05f,
                    statusText = if (shouldCompress) {
                        "Compressing and connecting to ${preferredProvider.displayName}..."
                    } else {
                        "Connecting to ${preferredProvider.displayName}..."
                    },
                    errorMessage = null
                )
            }

            val result = repository.uploadAndSave(
                uri = uri,
                provider = preferredProvider,
                compress = shouldCompress,
                onProviderAttempt = { providerAttempted ->
                    activeProvider = providerAttempted
                    val attemptMsg = if (providerAttempted == preferredProvider) {
                        "Connecting to ${providerAttempted.displayName}..."
                    } else {
                        "Falling back to ${providerAttempted.displayName}..."
                    }
                    _uiState.update {
                        it.copy(
                            uploadProgress = 0.08f,
                            statusText = attemptMsg
                        )
                    }
                },
                onProgress = { progress ->
                    val percentage = (progress * 100).toInt()
                    _uiState.update {
                        it.copy(
                            uploadProgress = progress,
                            statusText = "Uploading to ${activeProvider.displayName} ($percentage%)..."
                        )
                    }
                }
            )

            result.fold(
                onSuccess = { uploadResult ->
                    val fallbackNote = if (uploadResult.providerUsed != preferredProvider) {
                        " (fallback to ${uploadResult.providerUsed.displayName})"
                    } else {
                        ""
                    }
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadProgress = 1f,
                            statusText = "Upload complete$fallbackNote",
                            latestResult = uploadResult,
                            errorMessage = null
                        )
                    }
                    copyToClipboard(uploadResult.directUrl, _uiState.value.linkFormat)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadProgress = 0f,
                            statusText = "Upload failed",
                            errorMessage = SecurityUtils.sanitizeUserErrorMessage(error)
                        )
                    }
                }
            )
        }
    }

    fun copyToClipboard(url: String, format: LinkFormat = _uiState.value.linkFormat) {
        if (!SecurityUtils.isValidHttpsUrl(url)) {
            showTemporaryFeedback("Unable to copy invalid link.")
            return
        }
        val textToCopy = SecurityUtils.formatLink(url, markdown = format == LinkFormat.MARKDOWN)

        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("DirectDrop Image Link", textToCopy)
        clipboard.setPrimaryClip(clip)

        showTemporaryFeedback("Copied ${format.label} to clipboard")
    }

    fun clearImage() {
        if (_uiState.value.isUploading) return
        repository.clearCameraCaptures()
        _uiState.update {
            it.copy(
                selectedUri = null,
                selectedImageSizeBytes = 0L,
                sizeWarningMessage = null,
                latestResult = null,
                errorMessage = null,
                uploadProgress = 0f,
                statusText = ""
            )
        }
    }

    fun deleteHistoryRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteRecord(id)
            showTemporaryFeedback("History entry and thumbnail deleted")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            showTemporaryFeedback("All local history and thumbnails cleared")
        }
    }

    private fun showTemporaryFeedback(message: String) {
        feedbackJob?.cancel()
        feedbackJob = viewModelScope.launch {
            _uiState.update { it.copy(copyFeedbackMessage = message) }
            delay(2500)
            _uiState.update { it.copy(copyFeedbackMessage = null) }
        }
    }

    companion object {
        private const val MIN_UPLOAD_INTERVAL_MS = 800L
    }
}
