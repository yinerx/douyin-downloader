package com.yiner.videodownloader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size

@Composable
internal fun DownloadDialog(
    state: UiState,
    onCancel: () -> Unit,
    onHide: () -> Unit,
    onOpen: (HistoryEntry) -> Unit,
    onShare: (List<HistoryEntry>) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    if (state.dialogHidden) return
    when (state.phase) {
        Phase.Working -> WorkingDialog(state, onCancel, onHide)
        Phase.Success -> SuccessDialog(state, onOpen, onShare, onClose)
        Phase.Error -> FailureDialog(state, onRetry, onClose)
        else -> Unit
    }
}

@Composable
private fun DialogHeader(title: String, badge: @Composable () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    val palette = liquidPalette
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        badge()
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.inkPrimary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun WorkingDialog(
    state: UiState,
    onCancel: () -> Unit,
    onHide: () -> Unit,
) {
    val palette = liquidPalette
    val progress = state.progress
    GlassDialog(onDismissRequest = onHide) {
        DialogHeader(
            title = "正在处理",
            badge = {
                Box(contentAlignment = Alignment.Center) {
                    GlassIconBadge(icon = null, tint = palette.working.ink)
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.2.dp,
                        color = palette.working.ink,
                    )
                }
            },
            trailing = if (progress != null) {
                { StatusCapsule(tint = palette.working, label = "${(progress * 100).toInt()}%") }
            } else {
                null
            },
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = state.status.ifBlank { "正在处理…" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
            )
            LiquidProgressBar(progress = progress, height = 8.dp)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                text = "取消",
                kind = LiquidButtonKind.Glass,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                height = 48.dp,
            )
            LiquidButton(
                text = "后台下载",
                onClick = onHide,
                modifier = Modifier.weight(1.35f),
                height = 48.dp,
            )
        }
    }
}

@Composable
private fun SuccessDialog(
    state: UiState,
    onOpen: (HistoryEntry) -> Unit,
    onShare: (List<HistoryEntry>) -> Unit,
    onClose: () -> Unit,
) {
    val saved = state.savedNow.filter { it.success && it.savedUris.isNotEmpty() }
    val images = saved.isNotEmpty() && saved.all { it.isImage }
    val imageCount = saved.filter { it.isImage }.sumOf { it.savedUris.size }
    val palette = liquidPalette
    GlassDialog(onDismissRequest = onClose) {
        DialogHeader(
            title = "下载完成",
            badge = { GlassIconBadge(icon = AppIcons.CheckCircle, tint = palette.saved.ink) },
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = state.status,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary,
            )
            if (images && imageCount > 1) {
                Text(
                    text = "「查看图片」打开第 1 张，「分享」会带上全部 $imageCount 张。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
            } else if (saved.size > 1) {
                Text(
                    text = "共 ${saved.size} 个视频，播放打开第 1 个。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassWell(palette, LiquidRadii.well)
                        .heightIn(max = 160.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    saved.forEachIndexed { idx, entry ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "%02d".format(idx + 1), style = LiquidType.monoCaption, color = palette.inkTertiary)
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

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                text = if (images) "查看图片" else "播放",
                icon = if (images) AppIcons.Photo else AppIcons.Play,
                enabled = saved.isNotEmpty(),
                onClick = { saved.firstOrNull()?.let(onOpen) },
                modifier = Modifier.fillMaxWidth(),
                height = 50.dp,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidButton(
                    text = "分享",
                    icon = AppIcons.Share,
                    kind = LiquidButtonKind.Glass,
                    enabled = saved.isNotEmpty(),
                    onClick = { onShare(saved) },
                    modifier = Modifier.weight(1f),
                    height = 46.dp,
                )
                LiquidButton(
                    text = "完成",
                    kind = LiquidButtonKind.Glass,
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                    height = 46.dp,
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
    val palette = liquidPalette
    GlassDialog(onDismissRequest = onClose) {
        DialogHeader(
            title = "下载失败",
            badge = { GlassIconBadge(icon = AppIcons.AlertCircle, tint = palette.failed.ink) },
        )

        Text(
            text = state.status.ifBlank { "下载失败" },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .glassWell(palette, LiquidRadii.well)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                text = "关闭",
                kind = LiquidButtonKind.Glass,
                onClick = onClose,
                modifier = Modifier.weight(1f),
                height = 48.dp,
            )
            LiquidButton(
                text = "重试",
                icon = AppIcons.Retry,
                onClick = onRetry,
                modifier = Modifier.weight(1.35f),
                height = 48.dp,
            )
        }
    }
}
