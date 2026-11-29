package com.yiner.videodownloader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun DownloadDialog(
    state: UiState,
    onCancel: () -> Unit,
    onHide: () -> Unit,
    onPlay: (HistoryEntry) -> Unit,
    onShare: (List<HistoryEntry>) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    if (state.dialogHidden) return
    when (state.phase) {
        Phase.Working -> WorkingDialog(state, onCancel, onHide)
        Phase.Success -> SuccessDialog(state, onPlay, onShare, onClose)
        Phase.Error -> FailureDialog(state, onRetry, onClose)
        else -> Unit
    }
}

@Composable
private fun WorkingDialog(
    state: UiState,
    onCancel: () -> Unit,
    onHide: () -> Unit,
) {
    val palette = studioPalette
    val progress = state.progress
    StudioDialog(
        onDismissRequest = onHide,
        accentStripeColor = palette.working,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(StudioRadii.md))
                    .background(palette.workingContainer)
                    .border(1.dp, palette.workingBorder, RoundedCornerShape(StudioRadii.md)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.2.dp,
                    color = palette.working,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "正在处理",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            if (progress != null) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = StudioType.monoLabel,
                    color = palette.working,
                    modifier = Modifier
                        .clip(RoundedCornerShape(StudioRadii.sm))
                        .background(palette.workingContainer)
                        .border(1.dp, palette.workingBorder, RoundedCornerShape(StudioRadii.sm))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = state.status.ifBlank { "正在处理…" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
            )
            StudioProgressBar(
                progress = progress,
                color = palette.working,
                trackColor = palette.surfaceWell,
                height = 7.dp,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioSecondaryButton(
                text = "取消",
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                height = 46.dp,
                containerColor = Color.Transparent,
                borderColor = palette.borderSubtle,
                contentColor = palette.inkSecondary,
            )
            StudioPrimaryButton(
                text = "后台下载",
                onClick = onHide,
                modifier = Modifier.weight(1.35f),
                height = 46.dp,
            )
        }
    }
}

@Composable
private fun SuccessDialog(
    state: UiState,
    onPlay: (HistoryEntry) -> Unit,
    onShare: (List<HistoryEntry>) -> Unit,
    onClose: () -> Unit,
) {
    val saved = state.savedNow.filter { it.success && it.contentUri != null }
    val palette = studioPalette
    StudioDialog(
        onDismissRequest = onClose,
        accentStripeColor = palette.saved,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconBadge(
                icon = AppIcons.CheckCircle,
                containerColor = palette.savedContainer,
                borderColor = palette.savedBorder,
                contentColor = palette.saved,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "下载完成",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = state.status,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary,
            )
            if (saved.size > 1) {
                Text(
                    text = "共 ${saved.size} 个视频，播放打开第 1 个。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(StudioRadii.md))
                        .background(palette.surfaceWell)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.md))
                        .heightIn(max = 160.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    saved.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "%02d".format(idx + 1),
                                style = StudioType.monoCaption,
                                color = palette.inkTertiary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioPrimaryButton(
                text = "播放",
                icon = AppIcons.Play,
                enabled = saved.isNotEmpty(),
                onClick = { saved.firstOrNull()?.let(onPlay) },
                modifier = Modifier.fillMaxWidth(),
                height = 48.dp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StudioSecondaryButton(
                    text = "分享",
                    icon = AppIcons.Share,
                    enabled = saved.isNotEmpty(),
                    onClick = { onShare(saved) },
                    modifier = Modifier.weight(1f),
                    height = 44.dp,
                )
                StudioSecondaryButton(
                    text = "完成",
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                    height = 44.dp,
                    containerColor = Color.Transparent,
                    borderColor = palette.borderSubtle,
                    contentColor = palette.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun FailureDialog(
    state: UiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val palette = studioPalette
    StudioDialog(
        onDismissRequest = onClose,
        accentStripeColor = palette.failed,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconBadge(
                icon = AppIcons.AlertCircle,
                containerColor = palette.failedContainer,
                borderColor = palette.failedBorder,
                contentColor = palette.failed,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "下载失败",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(StudioRadii.md))
                .background(palette.failedContainer.copy(alpha = 0.7f))
                .border(1.dp, palette.failedBorder, RoundedCornerShape(StudioRadii.md))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = state.status.ifBlank { "下载失败" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioSecondaryButton(
                text = "关闭",
                onClick = onClose,
                modifier = Modifier.weight(1f),
                height = 46.dp,
                containerColor = Color.Transparent,
                borderColor = palette.borderSubtle,
                contentColor = palette.inkSecondary,
            )
            StudioPrimaryButton(
                text = "重试",
                icon = AppIcons.Retry,
                onClick = onRetry,
                modifier = Modifier.weight(1.35f),
                height = 46.dp,
            )
        }
    }
}
