package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.SecurityUtils
import com.example.data.UploadResult
import com.example.ui.LinkFormat
import com.example.ui.theme.DirectDropTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun LinkResultCard(
    result: UploadResult,
    currentFormat: LinkFormat,
    onFormatToggled: (LinkFormat) -> Unit,
    onCopyClicked: (String, LinkFormat) -> Unit,
    copyFeedback: String?,
    modifier: Modifier = Modifier
) {
    val colors = DirectDropTheme.colors
    val reducedMotion = DirectDropTheme.isReducedMotion
    val context = LocalContext.current

    val formattedLink = SecurityUtils.formatLink(
        url = result.directUrl,
        markdown = currentFormat == LinkFormat.MARKDOWN
    )
    val isSafeUrl = SecurityUtils.isValidHttpsUrl(result.directUrl)

    val copyInteraction = remember { MutableInteractionSource() }
    val isCopyPressed by copyInteraction.collectIsPressedAsState()
    val copyScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isCopyPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "copy_button_press"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("link_result_card"),
        shape = RoundedCornerShape(8.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.successBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = colors.success,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.result_ready_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${result.providerUsed.displayName} · ${result.fileSizeFormatted}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        try {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, formattedLink)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Image Link"))
                        } catch (_: ActivityNotFoundException) {
                            // No share handler available
                        }
                    },
                    modifier = Modifier.testTag("share_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.cd_share_link),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Segmented Format Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .padding(3.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                LinkFormat.entries.forEach { format ->
                    val isSelected = format == currentFormat
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onFormatToggled(format) }
                            )
                            .testTag("format_toggle_${format.name.lowercase()}"),
                        color = if (isSelected) colors.surface else Color.Transparent,
                        shape = RoundedCornerShape(4.dp),
                        border = if (isSelected) BorderStroke(1.dp, colors.border) else null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = format.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = format.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) colors.accentText else colors.textMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Monospace URL Display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.background)
                    .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button) {
                        onCopyClicked(result.directUrl, currentFormat)
                    }
                    .padding(12.dp)
                    .testTag("formatted_link_box"),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = formattedLink,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    ),
                    color = colors.accentText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Copy Action + Open Browser
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onCopyClicked(result.directUrl, currentFormat) },
                    interactionSource = copyInteraction,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .graphicsLayer {
                            scaleX = copyScale
                            scaleY = copyScale
                        }
                        .testTag("copy_link_button")
                ) {
                    Icon(
                        imageVector = if (copyFeedback != null) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (copyFeedback != null) {
                            stringResource(R.string.btn_copied)
                        } else {
                            stringResource(R.string.btn_copy_link)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedIconButton(
                    onClick = {
                        if (isSafeUrl) {
                            try {
                                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(result.directUrl))
                                context.startActivity(browserIntent)
                            } catch (_: ActivityNotFoundException) {
                                // No browser installed
                            }
                        }
                    },
                    enabled = isSafeUrl,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_browser_button"),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = stringResource(R.string.cd_open_browser),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.result_ready_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                fontSize = 11.5.sp
            )
        }
    }
}
