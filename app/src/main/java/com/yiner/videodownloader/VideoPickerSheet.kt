package com.yiner.videodownloader

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoPickerSheet(
    choices: List<VideoChoice>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    onToggleAll: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = studioPalette
    val allState = when {
        selected.isEmpty() -> ToggleableState.Off
        selected.size == choices.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surfaceCard,
        scrimColor = palette.scrim.copy(alpha = 0.55f),
        shape = RoundedCornerShape(topStart = StudioRadii.sheet, topEnd = StudioRadii.sheet),
        dragHandle = { StudioSheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "选择要保存的视频",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary,
                )
                Text(
                    text = "这条帖子有 ${choices.size} 个视频。勾选后再下载，不会自动开始。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                )
            }

            // Select-all strip with tabular ratio readout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(StudioRadii.md))
                    .background(palette.surfaceWell)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.md))
                    .clickable(role = Role.Checkbox, onClick = onToggleAll)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioTriStateCheckbox(state = allState)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "全选",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${selected.size}/${choices.size}",
                    style = StudioType.monoLabel,
                    color = if (selected.isNotEmpty()) palette.brandAccent else palette.inkTertiary,
                )
            }

            // Scrollable video list (keeps header & bottom actions pinned when list is long)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                choices.forEach { choice ->
                    val checked = choice.index in selected
                    VideoChoiceRow(
                        choice = choice,
                        checked = checked,
                        onToggle = { onToggle(choice.index) },
                    )
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                StudioSecondaryButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    height = 50.dp,
                    containerColor = Color.Transparent,
                    borderColor = palette.borderSubtle,
                    contentColor = palette.inkSecondary,
                )
                StudioPrimaryButton(
                    text = if (selected.isEmpty()) "下载所选" else "下载所选（${selected.size}）",
                    icon = AppIcons.Download,
                    enabled = selected.isNotEmpty(),
                    onClick = onConfirm,
                    modifier = Modifier.weight(1.6f),
                    height = 50.dp,
                )
            }
        }
    }
}

@Composable
private fun VideoChoiceRow(
    choice: VideoChoice,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val palette = studioPalette
    val rowBg by animateColorAsState(
        targetValue = if (checked) palette.brandSoft.copy(alpha = 0.55f) else palette.surfaceCard,
        animationSpec = tween(160),
        label = "choiceBg",
    )
    val rowBorder by animateColorAsState(
        targetValue = if (checked) palette.brandAccent else palette.borderSubtle,
        animationSpec = tween(160),
        label = "choiceBorder",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(StudioRadii.lg))
            .background(rowBg)
            .border(1.dp, rowBorder, RoundedCornerShape(StudioRadii.lg))
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceWell)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.FilmFrame,
                contentDescription = null,
                tint = palette.inkTertiary,
                modifier = Modifier.size(22.dp),
            )
            AsyncImage(
                model = choice.thumbnailUrl,
                contentDescription = "${choice.title}的预览",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "%02d".format(choice.index),
                    style = StudioType.monoCaption,
                    color = Color.White,
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = choice.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = choice.detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(10.dp))
        StudioCheckbox(checked = checked)
        Spacer(Modifier.width(4.dp))
    }
}
