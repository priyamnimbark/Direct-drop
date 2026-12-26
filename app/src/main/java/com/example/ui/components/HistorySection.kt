package com.example.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.UploadProvider
import com.example.data.UploadRecord
import com.example.ui.theme.DirectDropTheme
import java.io.File

@Composable
fun HistoryHeader(
    recordCount: Int,
    onRequestClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DirectDropTheme.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.section_upload_history),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (recordCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "[$recordCount]",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted
                )
            }
        }

        if (recordCount > 0) {
            TextButton(
                onClick = onRequestClearAll,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("clear_history_button")
            ) {
                Text(
                    text = stringResource(R.string.btn_clear_all),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.danger,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun EmptyHistoryCard(modifier: Modifier = Modifier) {
    val colors = DirectDropTheme.colors

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("empty_history_card"),
        shape = RoundedCornerShape(8.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.empty_history_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.empty_history_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryItemRow(
    record: UploadRecord,
    isFirst: Boolean,
    isLast: Boolean,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DirectDropTheme.colors
    val context = LocalContext.current

    val relativeTime = remember(record.timestamp) {
        DateUtils.getRelativeTimeSpanString(
            record.timestamp,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }

    val providerEnum = UploadProvider.fromDisplayName(record.provider)
    val isExpired = providerEnum?.isExpired(record.timestamp) == true

    // Prioritize cached 200x200 local file thumbnail so it never breaks if the gallery photo is deleted
    val thumbnailModel: Any = remember(record.thumbnailPath, record.localUri, record.remoteUrl) {
        if (!record.thumbnailPath.isNullOrEmpty() && File(record.thumbnailPath).exists()) {
            File(record.thumbnailPath)
        } else if (record.localUri.isNotEmpty()) {
            record.localUri
        } else {
            record.remoteUrl
        }
    }

    val imageRequest = remember(thumbnailModel) {
        ImageRequest.Builder(context)
            .data(thumbnailModel)
            .size(160)
            .crossfade(true)
            .build()
    }

    val topRadius = if (isFirst) 8.dp else 0.dp
    val bottomRadius = if (isLast) 8.dp else 0.dp
    val borderColor = colors.border

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    topStart = topRadius,
                    topEnd = topRadius,
                    bottomStart = bottomRadius,
                    bottomEnd = bottomRadius
                )
            )
            .background(colors.surface)
            .drawBehind {
                val stroke = 1.dp.toPx()
                // Left edge
                drawLine(borderColor, Offset(stroke / 2f, 0f), Offset(stroke / 2f, size.height), stroke)
                // Right edge
                drawLine(borderColor, Offset(size.width - stroke / 2f, 0f), Offset(size.width - stroke / 2f, size.height), stroke)
                // Top edge on first row
                if (isFirst) {
                    drawLine(borderColor, Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), stroke)
                }
                // Bottom separator on every row
                drawLine(borderColor, Offset(0f, size.height - stroke / 2f), Offset(size.width, size.height - stroke / 2f), stroke)
            }
            .testTag("history_item_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = "Thumbnail for ${record.fileName}",
                    modifier = Modifier.size(48.dp),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = record.provider,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isExpired) colors.textMuted else colors.accentText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )

                    if (isExpired) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = colors.dangerBackground,
                            border = BorderStroke(0.5.dp, colors.danger.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "EXPIRED",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.danger,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Text(
                        text = record.fileSizeFormatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        fontSize = 11.sp
                    )

                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        fontSize = 11.sp
                    )
                }
            }

            IconButton(
                onClick = onCopy,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("history_copy_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.cd_copy_history_link),
                    tint = if (isExpired) colors.danger else colors.accentText,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("history_delete_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_history_item),
                    tint = colors.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun ClearHistoryConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = DirectDropTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Clear All Local History?",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "This permanently removes all saved links and cached 200x200 thumbnails from this device. Images already uploaded to third-party hosts remain subject to each host's retention period.",
                color = colors.textSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_clear_history_button")
            ) {
                Text("Clear All", color = colors.danger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_clear_history_button")
            ) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
        containerColor = colors.surface,
        shape = RoundedCornerShape(8.dp)
    )
}
