package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.CameraCaptureScreen
import com.example.ui.components.ClearHistoryConfirmDialog
import com.example.ui.components.EmptyHistoryCard
import com.example.ui.components.HistoryHeader
import com.example.ui.components.HistoryItemRow
import com.example.ui.components.LinkResultCard
import com.example.ui.components.PrivacyInfoSheet
import com.example.ui.components.ProviderSelector
import com.example.ui.components.UploadZone
import com.example.ui.theme.DirectDropTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectDropScreen(
    viewModel: UploadViewModel,
    modifier: Modifier = Modifier
) {
    val colors = DirectDropTheme.colors
    val reducedMotion = DirectDropTheme.isReducedMotion
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.historyRecords.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val primaryListState = rememberLazyListState()
    val historyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var showInfoSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showCameraScreen by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.copyFeedbackMessage) {
        val msg = uiState.copyFeedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showCameraScreen) {
        CameraCaptureScreen(
            selectedProvider = uiState.selectedProvider,
            onPhotoCaptured = { capturedUri ->
                showCameraScreen = false
                viewModel.onImageSelected(capturedUri)
            },
            onClose = { showCameraScreen = false }
        )
        return
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("direct_drop_scaffold"),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = {
                        val scrollToTopDescription = stringResource(R.string.cd_scroll_to_top)
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(role = Role.Button) {
                                    coroutineScope.launch {
                                        if (reducedMotion) {
                                            primaryListState.scrollToItem(0)
                                            historyListState.scrollToItem(0)
                                        } else {
                                            primaryListState.animateScrollToItem(0)
                                            historyListState.animateScrollToItem(0)
                                        }
                                    }
                                }
                                .semantics {
                                    contentDescription = scrollToTopDescription
                                    heading()
                                }
                                .padding(end = 8.dp)
                                .testTag("brand_logo_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "DD",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.app_tagline),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        if (uiState.selectedUri != null && !uiState.isUploading) {
                            IconButton(
                                onClick = { viewModel.clearImage() },
                                modifier = Modifier.testTag("reset_selection_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = stringResource(R.string.cd_reset_selection),
                                    tint = colors.textSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showInfoSheet = true },
                            modifier = Modifier.testTag("privacy_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.cd_privacy_help),
                                tint = colors.textSecondary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.background
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = colors.border)
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpandedScreen = maxWidth >= 840.dp

            if (isExpandedScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    LazyColumn(
                        state = primaryListState,
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            ProviderSelector(
                                selectedProvider = uiState.selectedProvider,
                                enabled = !uiState.isUploading,
                                onProviderSelected = { viewModel.onProviderSelected(it) }
                            )
                        }
                        item {
                            UploadZone(
                                selectedUri = uiState.selectedUri,
                                isUploading = uiState.isUploading,
                                uploadProgress = uiState.uploadProgress,
                                statusText = uiState.statusText,
                                errorMessage = uiState.errorMessage,
                                sizeWarningMessage = uiState.sizeWarningMessage,
                                compressImage = uiState.compressImage,
                                onCompressionToggled = { viewModel.onCompressionToggled(it) },
                                onImageSelected = { viewModel.onImageSelected(it) },
                                onOpenCamera = { showCameraScreen = true },
                                onRetry = { viewModel.retryUpload() },
                                onDismissError = { viewModel.dismissError() }
                            )
                        }
                        item {
                            AnimatedVisibility(
                                visible = uiState.latestResult != null,
                                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + expandVertically(tween(150)),
                                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + shrinkVertically(tween(120))
                            ) {
                                uiState.latestResult?.let { result ->
                                    LinkResultCard(
                                        result = result,
                                        currentFormat = uiState.linkFormat,
                                        onFormatToggled = { viewModel.onLinkFormatToggled(it) },
                                        onCopyClicked = { url, format ->
                                            viewModel.copyToClipboard(url, format)
                                        },
                                        copyFeedback = uiState.copyFeedbackMessage
                                    )
                                }
                            }
                        }
                    }

                    LazyColumn(
                        state = historyListState,
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item {
                            HistoryHeader(
                                recordCount = history.size,
                                onRequestClearAll = { showClearDialog = true },
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                        if (history.isEmpty()) {
                            item { EmptyHistoryCard() }
                        } else {
                            itemsIndexed(items = history, key = { _, item -> item.id }) { index, record ->
                                HistoryItemRow(
                                    record = record,
                                    isFirst = index == 0,
                                    isLast = index == history.lastIndex,
                                    onCopy = { viewModel.copyToClipboard(record.remoteUrl) },
                                    onDelete = { viewModel.deleteHistoryRecord(record.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = primaryListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        item {
                            ProviderSelector(
                                selectedProvider = uiState.selectedProvider,
                                enabled = !uiState.isUploading,
                                onProviderSelected = { viewModel.onProviderSelected(it) }
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                        }

                        item {
                            UploadZone(
                                selectedUri = uiState.selectedUri,
                                isUploading = uiState.isUploading,
                                uploadProgress = uiState.uploadProgress,
                                statusText = uiState.statusText,
                                errorMessage = uiState.errorMessage,
                                sizeWarningMessage = uiState.sizeWarningMessage,
                                compressImage = uiState.compressImage,
                                onCompressionToggled = { viewModel.onCompressionToggled(it) },
                                onImageSelected = { viewModel.onImageSelected(it) },
                                onOpenCamera = { showCameraScreen = true },
                                onRetry = { viewModel.retryUpload() },
                                onDismissError = { viewModel.dismissError() }
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                        }

                        item {
                            AnimatedVisibility(
                                visible = uiState.latestResult != null,
                                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + expandVertically(tween(150)),
                                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + shrinkVertically(tween(120))
                            ) {
                                Column {
                                    uiState.latestResult?.let { result ->
                                        LinkResultCard(
                                            result = result,
                                            currentFormat = uiState.linkFormat,
                                            onFormatToggled = { viewModel.onLinkFormatToggled(it) },
                                            onCopyClicked = { url, format ->
                                                viewModel.copyToClipboard(url, format)
                                            },
                                            copyFeedback = uiState.copyFeedbackMessage
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(18.dp))
                                }
                            }
                        }

                        item {
                            HistoryHeader(
                                recordCount = history.size,
                                onRequestClearAll = { showClearDialog = true },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        if (history.isEmpty()) {
                            item { EmptyHistoryCard() }
                        } else {
                            itemsIndexed(items = history, key = { _, item -> item.id }) { index, record ->
                                HistoryItemRow(
                                    record = record,
                                    isFirst = index == 0,
                                    isLast = index == history.lastIndex,
                                    onCopy = { viewModel.copyToClipboard(record.remoteUrl) },
                                    onDelete = { viewModel.deleteHistoryRecord(record.id) }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }

    if (showInfoSheet) {
        PrivacyInfoSheet(
            savedRecordCount = history.size,
            onRequestClearAll = {
                showInfoSheet = false
                showClearDialog = true
            },
            onDismiss = { showInfoSheet = false }
        )
    }

    if (showClearDialog) {
        ClearHistoryConfirmDialog(
            onConfirm = {
                viewModel.clearAllHistory()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }
}
