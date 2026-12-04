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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.yiner.videodownloader.parser.DouyinRequest

/**
 * One picker for both cases:
 * - X posts with several videos: nothing is pre-selected and nothing starts on its own.
 * - Douyin image posts: every image is pre-selected, so one tap saves them all.
 */
@Composable
internal fun MediaPickerSheet(
    kind: PickerKind,
    choices: List<MediaChoice>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    onToggleAll: () -> Unit,
    onInvert: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = liquidPalette
    val images = kind == PickerKind.DouyinImages
    val allState = when {
        selected.isEmpty() -> ToggleableState.Off
        selected.size == choices.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

    GlassSheet(onDismissRequest = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (images) "选择要保存的图片" else "选择要保存的视频",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
            )
            Text(
                text = if (images) {
                    "这条图文共有 ${choices.size} 张图片"
                } else {
                    "这条帖子有 ${choices.size} 个视频。勾选后再下载，不会自动开始。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary,
            )
        }

        // Liquid select-all strip.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(palette, 20.dp, style = GlassStyle.Clear)
                .clip(RoundedCornerShape(20.dp))
                .triStateToggleable(state = allState, role = Role.Checkbox, onClick = onToggleAll)
                .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCheckBadge(state = allState)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "全选",
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${selected.size}/${choices.size}",
                style = LiquidType.monoLabel,
                color = if (selected.isNotEmpty()) palette.accent else palette.inkTertiary,
            )
            if (images) {
                Spacer(Modifier.width(8.dp))
                GlassChip(icon = null, label = "反选", onClick = onInvert)
            }
        }

        if (images) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .weight(1f, fill = false),
            ) {
                items(choices, key = { it.index }) { choice ->
                    ImageTile(choice = choice, checked = choice.index in selected, onToggle = { onToggle(choice.index) })
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                choices.forEach { choice ->
                    VideoChoiceRow(choice = choice, checked = choice.index in selected, onToggle = { onToggle(choice.index) })
                }
            }
        }

        GlassDivider()

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LiquidButton(
                text = "取消",
                kind = LiquidButtonKind.Glass,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                height = 50.dp,
            )
            val verb = if (images) "保存所选" else "下载所选"
            LiquidButton(
                text = if (selected.isEmpty()) verb else "$verb（${selected.size}）",
                icon = AppIcons.Download,
                enabled = selected.isNotEmpty(),
                onClick = onConfirm,
                modifier = Modifier.weight(1.6f),
                height = 50.dp,
            )
        }
    }
}

@Composable
private fun ImageTile(
    choice: MediaChoice,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val palette = liquidPalette
    val ring by animateColorAsState(if (checked) palette.accent else Color.Transparent, tween(160), label = "tileRing")
    val shape = RoundedCornerShape(LiquidRadii.tile)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.8f)
            .drawBehind {
                // Glow behind a selected tile.
                if (checked) {
                    val g = 4.dp.toPx()
                    drawRoundRect(
                        color = palette.accent.copy(alpha = 0.22f),
                        topLeft = androidx.compose.ui.geometry.Offset(-g, -g),
                        size = androidx.compose.ui.geometry.Size(size.width + 2 * g, size.height + 2 * g),
                        cornerRadius = CornerRadius(LiquidRadii.tile.toPx() + g),
                    )
                }
            }
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.ribbons[0], palette.ribbons[2])))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
    ) {
        Icon(
            imageVector = AppIcons.Photo,
            contentDescription = null,
            tint = palette.inkTertiary,
            modifier = Modifier
                .align(Alignment.Center)
                .size(24.dp),
        )
        AsyncImage(
            model = rememberRemoteImage(choice.thumbnailUrl, douyin = true),
            contentDescription = "${choice.title}的预览",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (!checked) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
        }
        IndexTag(
            index = choice.index,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp),
        )
        GlassCheckBadge(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            size = 22.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        )
        Box(
            Modifier
                .fillMaxSize()
                .border(if (checked) 2.dp else 1.dp, if (checked) ring else palette.rimSide, shape),
        )
    }
}

@Composable
private fun VideoChoiceRow(
    choice: MediaChoice,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val palette = liquidPalette
    val ring by animateColorAsState(if (checked) palette.accent else Color.Transparent, tween(160), label = "rowRing")
    val shape = RoundedCornerShape(LiquidRadii.tile)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(palette, LiquidRadii.tile, style = GlassStyle.Clear)
            .border(1.5.dp, ring, shape)
            .clip(shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(LiquidRadii.thumb))
                .background(Brush.linearGradient(listOf(palette.ribbons[1], palette.ribbons[2]))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.FilmFrame, contentDescription = null, tint = palette.inkTertiary, modifier = Modifier.size(22.dp))
            AsyncImage(
                model = rememberRemoteImage(choice.thumbnailUrl, douyin = false),
                contentDescription = "${choice.title}的预览",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            IndexTag(
                index = choice.index,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
        GlassCheckBadge(state = if (checked) ToggleableState.On else ToggleableState.Off)
        Spacer(Modifier.width(4.dp))
    }
}

/** Translucent index tag over any picture; fixed dark/white so it reads on every image. */
@Composable
private fun IndexTag(index: Int, modifier: Modifier = Modifier) {
    Text(
        text = "%02d".format(index),
        style = LiquidType.monoCaption,
        color = Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/**
 * Coil request for a remote picture. Douyin's image CDN rejects hot-linking, so Douyin pictures
 * carry the same mobile UA and Referer as the page requests.
 */
@Composable
internal fun rememberRemoteImage(url: String?, douyin: Boolean): ImageRequest? {
    val context = LocalContext.current
    return remember(url, douyin) {
        url?.takeIf { it.isNotBlank() }?.let { value ->
            ImageRequest.Builder(context)
                .data(value)
                .crossfade(true)
                .apply {
                    if (douyin && value.startsWith("http")) {
                        addHeader("User-Agent", DouyinRequest.USER_AGENT)
                        addHeader("Referer", DouyinRequest.REFERER)
                    }
                }
                .build()
        }
    }
}
