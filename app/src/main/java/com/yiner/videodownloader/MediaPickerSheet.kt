package com.yiner.videodownloader

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.yiner.videodownloader.parser.DouyinRequest

/**
 * One picker for both cases, as a solid sheet with a single glass capsule at the bottom:
 * - X posts with several videos: nothing is pre-selected and nothing starts on its own.
 * - Douyin image posts: every image is pre-selected, so one tap saves them all.
 * Swipe down or tap outside to cancel.
 */
@Composable
internal fun MediaPickerSheet(
    kind: PickerKind,
    choices: List<MediaChoice>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = liquidPalette
    val images = kind == PickerKind.DouyinImages
    GlassSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (images) "选择要保存的图片" else "选择要保存的视频",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (images) {
                    "这条图文有 ${choices.size} 张图片，已全部勾选。"
                } else {
                    "这条帖子有 ${choices.size} 个视频。勾选后再下载，不会自动开始。"
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = MaterialTheme.typography.bodyMedium.lineHeight),
                color = palette.inkSecondary,
                textAlign = TextAlign.Center,
            )
        }
        if (images) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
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
            ) {
                choices.forEach { choice ->
                    VideoChoiceRow(choice = choice, checked = choice.index in selected, onToggle = { onToggle(choice.index) })
                }
            }
        }
        val verb = if (images) "保存所选" else "下载所选"
        GlassActionCapsule(
            text = if (selected.isEmpty()) {
                if (images) "先勾选要保存的图片" else "先勾选要下载的视频"
            } else {
                "$verb（${selected.size}）"
            },
            icon = AppIcons.Download,
            contentDescription = verb,
            enabled = selected.isNotEmpty(),
            onClick = onConfirm,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** Placeholder behind a remote thumbnail: soft, varied tones so a list without pictures still reads. */
private fun placeholderBrush(index: Int, dark: Boolean): Brush {
    val tones = listOf(
        Color(0xFFF6B39A) to Color(0xFF8E5A7A),
        Color(0xFF8FD3C9) to Color(0xFF2F6F7E),
        Color(0xFFB9B2F2) to Color(0xFF4C4699),
        Color(0xFFF4C27A) to Color(0xFFB0574F),
    )
    val (a, b) = tones[(index - 1).mod(tones.size)]
    return Brush.linearGradient(if (dark) listOf(a.copy(alpha = 0.7f), b) else listOf(a, b))
}

@Composable
private fun ImageTile(
    choice: MediaChoice,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val palette = liquidPalette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.8f)
            .clip(RoundedCornerShape(14.dp))
            .background(placeholderBrush(choice.index, palette.isDark))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
    ) {
        AsyncImage(
            model = rememberRemoteImage(choice.thumbnailUrl, douyin = true),
            contentDescription = "${choice.title}的预览",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (!checked) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
        GlassCheck(
            checked = checked,
            size = 26.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCheck(checked = checked)
        Spacer(Modifier.width(14.dp))
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(placeholderBrush(choice.index, palette.isDark)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.FilmFrame, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
            AsyncImage(
                model = rememberRemoteImage(choice.thumbnailUrl, douyin = false),
                contentDescription = "${choice.title}的预览",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
    }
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
