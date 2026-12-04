package com.yiner.videodownloader

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.yiner.videodownloader.parser.Platform
import com.yiner.videodownloader.parser.RemoteUpdate
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val ScreenPadding = 18.dp
private val DockHeight = 52.dp
private val DockGap = 14.dp
private const val UNDO_WINDOW_MS = 6_000L

@Composable
internal fun HomeScreen(
    state: UiState,
    onInput: (String) -> Unit,
    onDownloadInput: () -> Unit,
    onDownloadClipboard: () -> Unit,
    onDismissClipboard: () -> Unit,
    onOpen: (HistoryEntry) -> Unit,
    onCheckUpdate: () -> Unit,
    onUpdateUrl: (String) -> Unit,
    onCheckOnLaunch: (Boolean) -> Unit,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onDeleteHistory: (List<HistoryEntry>) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onUndoDelete: (Long) -> Unit = {},
    onUndoDismissed: (Long) -> Unit = {},
    onToggleChoice: (Int) -> Unit = {},
    onToggleAllChoices: () -> Unit = {},
    onInvertChoices: () -> Unit = {},
    onConfirmChoices: () -> Unit = {},
    onDismissChoices: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onHideDownload: () -> Unit = {},
    onShowDownload: () -> Unit = {},
    onDismissResult: () -> Unit = {},
    onRetryDownload: () -> Unit = {},
    onRetryHistory: (HistoryEntry) -> Unit = {},
    onCopiedLink: (String) -> Unit = {},
    onShare: (List<HistoryEntry>) -> Unit = {},
    onFilter: (HistoryFilter) -> Unit = {},
) {
    val busy = state.phase == Phase.Working
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val palette = liquidPalette
    // ambient = the silk painting only (refracted by cards inside the list);
    // scene = painting + scrolling list (refracted by the floating dock and snackbar).
    val ambient = rememberLiquidBackdrop()
    val scene = rememberLiquidBackdrop()
    val bars = WindowInsets.systemBars.asPaddingValues()
    val visible = state.history.filteredBy(state.historyFilter)

    // Deletes happen at once; this snackbar is the safety net. A newer delete restarts it.
    LaunchedEffect(state.historyUndo?.id) {
        val undo = state.historyUndo ?: return@LaunchedEffect
        val result = withTimeoutOrNull(UNDO_WINDOW_MS) {
            snackbar.showSnackbar(undo.message, actionLabel = "撤销", duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) onUndoDelete(undo.id) else onUndoDismissed(undo.id)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidBackdropSource(scene),
        ) {
            LiquidAmbientBackdrop(
                palette = palette,
                modifier = Modifier
                    .fillMaxSize()
                    .liquidBackdropSource(ambient),
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ScreenPadding,
                    end = ScreenPadding,
                    top = bars.calculateTopPadding() + 10.dp,
                    bottom = bars.calculateBottomPadding() + DockGap + DockHeight + 38.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    Header(backdrop = ambient, onOpenSettings = { showSettings = true })
                }
                item(key = "input") {
                    InputCard(
                        input = state.input,
                        busy = busy,
                        backdrop = ambient,
                        onInput = onInput,
                        onDownload = onDownloadInput,
                    )
                }
                if (state.phase == Phase.Working && state.dialogHidden) {
                    item(key = "background-download") {
                        BackgroundDownloadBar(
                            status = state.status,
                            progress = state.progress,
                            backdrop = ambient,
                            onClick = onShowDownload,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                item(key = "history-title") {
                    SectionTitle(
                        count = visible.size,
                        onClear = when {
                            visible.isEmpty() -> null
                            state.historyFilter == HistoryFilter.All -> onClearHistory
                            else -> ({ onDeleteHistory(visible) })
                        },
                        backdrop = ambient,
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                    )
                }
                if (visible.isEmpty()) {
                    item(key = "history-empty") {
                        EmptyHistory(
                            text = when {
                                state.history.isEmpty() -> "暂无下载记录"
                                state.historyFilter == HistoryFilter.Image -> "暂无图文记录"
                                else -> "暂无视频记录"
                            },
                        )
                    }
                } else {
                    items(
                        items = visible,
                        key = { it.id.ifBlank { "${it.savedAt}-${it.awemeId}-${it.title}-${it.contentUri}" } },
                    ) { entry ->
                        HistoryRow(
                            entry = entry,
                            backdrop = ambient,
                            onOpen = onOpen,
                            onShare = { onShare(listOf(entry)) },
                            onDelete = { onDeleteHistory(listOf(entry)) },
                            onRetry = { onRetryHistory(entry) },
                            onCopiedLink = onCopiedLink,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                item(key = "footer") { Footer() }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = ScreenPadding, end = ScreenPadding, bottom = DockGap + DockHeight + 12.dp),
        ) { data ->
            GlassSnackbar(
                message = data.visuals.message,
                action = data.visuals.actionLabel,
                backdrop = scene,
                onAction = { data.performAction() },
            )
        }

        FloatingFilterDock(
            selected = state.historyFilter,
            onSelect = onFilter,
            backdrop = scene,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = DockGap),
        )
    }

    if (showSettings) {
        GlassSheet(onDismissRequest = { showSettings = false }) {
            SettingsSheet(
                state = state,
                busy = busy,
                onCheckUpdate = onCheckUpdate,
                onUpdateUrl = onUpdateUrl,
                onCheckOnLaunch = onCheckOnLaunch,
            )
        }
    }

    val clipboardOffer = state.clipboard
    if (clipboardOffer != null) {
        ClipboardPromptDialog(
            title = if (clipboardOffer.platform == Platform.X) "发现剪贴板里的 X 链接" else "发现剪贴板里的抖音链接",
            url = clipboardOffer.url,
            enabled = !busy,
            onDownload = onDownloadClipboard,
            onDismiss = onDismissClipboard,
        )
    }

    DownloadDialog(
        state = state,
        onCancel = onCancelDownload,
        onHide = onHideDownload,
        onOpen = onOpen,
        onShare = onShare,
        onRetry = onRetryDownload,
        onClose = onDismissResult,
    )

    if (state.phase == Phase.Picking && state.choices.isNotEmpty()) {
        MediaPickerSheet(
            kind = state.pickerKind,
            choices = state.choices,
            selected = state.selected,
            onToggle = onToggleChoice,
            onToggleAll = onToggleAllChoices,
            onInvert = onInvertChoices,
            onConfirm = onConfirmChoices,
            onDismiss = onDismissChoices,
        )
    }

    val offer = state.updateOffer
    // A found update takes over from the settings sheet.
    LaunchedEffect(offer != null, state.phase) {
        if (offer != null || state.phase == Phase.Picking) showSettings = false
    }
    if (offer != null) {
        UpdateDialog(
            offer = offer,
            downloading = state.updateDownloading,
            progress = state.updateProgress,
            status = state.updateStatus,
            onDownload = onDownloadUpdate,
            onDismiss = onDismissUpdate,
        )
    }
}

// ───────────────────────── Header ─────────────────────────

@Composable
private fun Header(backdrop: LiquidBackdrop, onOpenSettings: () -> Unit) {
    val palette = liquidPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandIcon(size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = palette.inkPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "抖音视频 · 图文 · X",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        GlassIconButton(
            icon = Icons.Filled.Settings,
            contentDescription = "设置与更新",
            onClick = onOpenSettings,
            backdrop = backdrop,
        )
    }
}

/** The kangaroo brand icon in a glass frame with a soft shadow. */
@Composable
private fun BrandIcon(size: androidx.compose.ui.unit.Dp) {
    val palette = liquidPalette
    val radius = 13.dp * (size / 48.dp)
    Box(
        modifier = Modifier
            .size(size)
            .liquidGlass(palette, radius, style = GlassStyle.Clear),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(radius))
                .drawWithContent {
                    drawContent()
                    drawSpecularRim(palette, radius.toPx())
                },
        )
    }
}

// ───────────────────────── Clipboard Dialog ─────────────────────────

@Composable
private fun ClipboardPromptDialog(
    title: String,
    url: String,
    enabled: Boolean,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = liquidPalette
    GlassDialog(onDismissRequest = onDismiss) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GlassIconBadge(icon = AppIcons.Link, tint = palette.accent)
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = url,
            style = LiquidType.monoUrl,
            color = palette.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .glassWell(palette)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                text = "忽略",
                kind = LiquidButtonKind.Glass,
                enabled = enabled,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                height = 48.dp,
            )
            LiquidButton(
                text = "立即下载",
                icon = AppIcons.Download,
                enabled = enabled,
                onClick = onDownload,
                modifier = Modifier.weight(1.45f),
                height = 48.dp,
            )
        }
    }
}

// ───────────────────────── Input Workbench ─────────────────────────

@Composable
private fun InputCard(
    input: String,
    busy: Boolean,
    backdrop: LiquidBackdrop,
    onInput: (String) -> Unit,
    onDownload: () -> Unit,
) {
    val palette = liquidPalette
    val clipboard = LocalClipboardManager.current
    var focused by remember { mutableStateOf(false) }
    val focus by animateFloatAsState(if (focused) 1f else 0f, tween(200), label = "inputFocus")

    GlassCard(backdrop = backdrop) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "粘贴分享链接",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            AnimatedContent(
                targetState = input.isEmpty(),
                transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
                label = "inputQuickAction",
            ) { isEmpty ->
                if (isEmpty) {
                    GlassChip(
                        icon = AppIcons.Paste,
                        label = "粘贴",
                        emphasized = true,
                        enabled = !busy,
                        onClick = {
                            val text = clipboard.getText()?.text.orEmpty()
                            if (text.isNotBlank()) onInput(text)
                        },
                    )
                } else {
                    GlassChip(
                        icon = AppIcons.Clear,
                        label = "清空",
                        enabled = !busy,
                        onClick = { onInput("") },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .glassWell(palette, LiquidRadii.well, focus)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = input,
                onValueChange = onInput,
                enabled = !busy,
                minLines = 2,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.inkPrimary),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (input.isEmpty()) {
                            Text(
                                text = "粘贴抖音或 X 链接（支持视频与图文）",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkTertiary,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }

        LiquidButton(
            text = if (busy) "处理中…" else "开始下载",
            icon = AppIcons.Download,
            busy = busy,
            enabled = !busy && input.isNotBlank(),
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp,
        )
    }
}

@Composable
private fun BackgroundDownloadBar(
    status: String,
    progress: Float?,
    backdrop: LiquidBackdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = liquidPalette
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(LiquidRadii.row)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, cornerRadius = LiquidRadii.row)
            .liquidGlass(palette, LiquidRadii.row, backdrop)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(palette.working.rim.copy(alpha = 0.16f), palette.progressStart.copy(alpha = 0.08f)),
                    ),
                    cornerRadius = CornerRadius(LiquidRadii.row.toPx()),
                )
            }
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = palette.accent),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulsingDot(color = palette.working.ink, size = 7.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = status.ifBlank { "正在下载…" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            GlassChip(icon = null, label = "查看", emphasized = true, onClick = onClick)
        }
        LiquidProgressBar(
            progress = progress,
            height = 4.dp,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
        )
    }
}

// ───────────────────────── History ─────────────────────────

@Composable
private fun SectionTitle(
    count: Int,
    onClear: (() -> Unit)?,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
) {
    val palette = liquidPalette
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "下载记录",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.5.sp),
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = palette.inkPrimary,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 24.dp)
                    .liquidGlass(palette, 12.dp, backdrop, GlassStyle.Clear)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "$count", style = LiquidType.monoLabel, color = palette.accent)
            }
        }
        Spacer(Modifier.weight(1f))
        if (onClear != null) {
            Text(
                text = "清空",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkSecondary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClear)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

private enum class HistoryTone { Saved, Failed, Working }

private fun historyTone(entry: HistoryEntry): HistoryTone = when {
    entry.success -> HistoryTone.Saved
    entry.message.startsWith("正在") -> HistoryTone.Working
    else -> HistoryTone.Failed
}

private val percentPattern = Regex("""(\d{1,3})%""")

/** "正在下载第 4/9 张 (38%)" → 0.38; no percent → null (indeterminate). */
internal fun progressOf(message: String): Float? =
    percentPattern.findAll(message).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)?.div(100f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryRow(
    entry: HistoryEntry,
    backdrop: LiquidBackdrop?,
    onOpen: (HistoryEntry) -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    onCopiedLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = liquidPalette
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val openable = entry.success && entry.savedUris.isNotEmpty()
    val tone = historyTone(entry)
    val canCopy = !entry.success && entry.sourceUrl.isNotBlank()
    val canRetry = canCopy && tone != HistoryTone.Working
    val progress = if (tone == HistoryTone.Working) progressOf(entry.message) else null
    val openLabel = if (entry.isImage) "查看图片" else "打开视频"
    var menuOpen by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(LiquidRadii.row)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(palette, LiquidRadii.row, backdrop)
            .clip(shape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (openable) openLabel else "更多操作",
                onLongClickLabel = "更多操作",
                onClick = { if (openable) onOpen(entry) else menuOpen = true },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HistoryThumbnail(entry = entry, tone = tone)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.title.ifBlank { if (entry.isImage) "图文" else "视频" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = AppIcons.More,
                            contentDescription = "更多操作",
                            tint = palette.inkTertiary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    HistoryMenu(
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        openLabel = openLabel.takeIf { openable },
                        openIcon = if (entry.isImage) AppIcons.Photo else AppIcons.Play,
                        onOpen = { onOpen(entry) },
                        onShare = onShare.takeIf { openable },
                        onCopy = if (canCopy) {
                            {
                                onCopiedLink(entry.sourceUrl)
                                clipboard.setText(AnnotatedString(entry.sourceUrl))
                                Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            null
                        },
                        onRetry = onRetry.takeIf { canRetry },
                        onDelete = onDelete,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                mediaTags(entry).forEach { tag -> MicroTag(tag) }
                Spacer(Modifier.weight(1f))
                when (tone) {
                    HistoryTone.Saved -> StatusCapsule(tint = palette.saved, label = "已保存")
                    HistoryTone.Failed -> StatusCapsule(tint = palette.failed, label = "失败")
                    HistoryTone.Working -> StatusCapsule(
                        tint = palette.working,
                        label = progress?.let { "下载中 ${(it * 100).toInt()}%" } ?: "下载中",
                        pulsing = true,
                    )
                }
            }

            when (tone) {
                HistoryTone.Working -> LiquidProgressBar(progress = progress, height = 5.dp, modifier = Modifier.padding(top = 2.dp))
                HistoryTone.Failed -> if (entry.message.isNotBlank()) {
                    Text(
                        text = entry.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.failed.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HistoryTone.Saved -> {
                    val details = listOfNotNull(
                        entry.author.takeIf { it.isNotBlank() },
                        formatTime(entry.savedAt).takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (details.isNotBlank()) {
                        Text(
                            text = details,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** "[抖音 · 视频]", "[X · 视频]", or "[抖音]" + "[图文 · 9张]". Failed rows only name the platform. */
internal fun mediaTags(entry: HistoryEntry): List<String> {
    val platform = entry.platform.ifBlank { "抖音" }
    return when {
        !entry.success -> listOf(platform)
        entry.isImage -> listOf(platform, "图文 · ${entry.itemCount}张")
        else -> listOf("$platform · 视频")
    }
}

@Composable
private fun MicroTag(text: String) {
    val palette = liquidPalette
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = palette.inkSecondary,
        maxLines = 1,
        modifier = Modifier
            .drawBehind {
                drawRoundRect(palette.wellFill.copy(alpha = palette.wellFill.alpha * 1.6f), cornerRadius = CornerRadius(size.height / 2))
                drawSpecularRim(palette, size.height / 2, strength = 0.7f)
            }
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun HistoryMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    openLabel: String?,
    openIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onOpen: () -> Unit,
    onShare: (() -> Unit)?,
    onCopy: (() -> Unit)?,
    onRetry: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val palette = liquidPalette
    @Composable
    fun item(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, danger: Boolean = false, action: () -> Unit) {
        DropdownMenuItem(
            text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
            colors = MenuDefaults.itemColors(
                textColor = if (danger) palette.failed.ink else palette.inkPrimary,
                leadingIconColor = if (danger) palette.failed.ink else palette.inkSecondary,
            ),
            onClick = {
                onDismiss()
                action()
            },
        )
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(LiquidRadii.tile),
        containerColor = palette.panelTop.copy(alpha = 1f),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.rimSecondary),
        shadowElevation = if (palette.isDark) 0.dp else 10.dp,
    ) {
        if (openLabel != null) item(openLabel, openIcon, action = onOpen)
        if (onShare != null) item("分享", AppIcons.Share, action = onShare)
        if (onCopy != null) item("复制链接", AppIcons.Copy, action = onCopy)
        if (onRetry != null) item("重新下载", AppIcons.Retry, action = onRetry)
        item("删除", AppIcons.Delete, danger = true, action = onDelete)
    }
}

@Composable
private fun HistoryThumbnail(entry: HistoryEntry, tone: HistoryTone) {
    val palette = liquidPalette
    val shape = RoundedCornerShape(LiquidRadii.thumb)
    Box(
        modifier = Modifier
            .size(66.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.ribbons[0], palette.ribbons[1], palette.ribbons[2]))),
        contentAlignment = Alignment.Center,
    ) {
        val local = entry.savedUris.firstOrNull()
        when {
            tone != HistoryTone.Saved -> Icon(
                imageVector = if (tone == HistoryTone.Failed) AppIcons.Link else AppIcons.Download,
                contentDescription = null,
                tint = if (tone == HistoryTone.Failed) palette.failed.ink else palette.working.ink,
                modifier = Modifier.size(24.dp),
            )
            entry.isImage -> {
                Icon(AppIcons.Photo, contentDescription = null, tint = palette.inkTertiary, modifier = Modifier.size(24.dp))
                AsyncImage(
                    model = rememberRemoteImage(entry.thumbnailUri ?: local, douyin = true),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (entry.itemCount > 1) {
                    Icon(
                        imageVector = AppIcons.Stack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(3.dp),
                    )
                }
            }
            else -> {
                val frame = local?.let { rememberVideoFrame(it) }
                Icon(AppIcons.FilmFrame, contentDescription = null, tint = palette.inkTertiary, modifier = Modifier.size(24.dp))
                if (frame != null) {
                    Image(bitmap = frame, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else if (entry.thumbnailUri != null) {
                    AsyncImage(
                        model = rememberRemoteImage(entry.thumbnailUri, douyin = entry.platform != "X"),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.32f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .border(0.75.dp, Brush.verticalGradient(listOf(palette.rimBright.copy(alpha = 0.7f), palette.rimSide)), shape),
        )
    }
}

/** Decoded local video frames, keyed by content URI. Failures are remembered too. */
private object VideoFrames {
    const val THUMB_PX = 192

    /** Fits [frame] inside THUMB_PX × THUMB_PX and frees the full-size frame. */
    private fun scaleDown(frame: android.graphics.Bitmap): android.graphics.Bitmap {
        val scale = THUMB_PX.toFloat() / maxOf(frame.width, frame.height)
        if (scale >= 1f) return frame
        val small = android.graphics.Bitmap.createScaledBitmap(
            frame,
            (frame.width * scale).toInt().coerceAtLeast(1),
            (frame.height * scale).toInt().coerceAtLeast(1),
            true,
        )
        if (small !== frame) frame.recycle()
        return small
    }

    val cache = LruCache<String, ImageBitmap>(40)
    val failed = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun load(context: Context, uri: String): ImageBitmap? {
        cache.get(uri)?.let { return it }
        if (uri in failed) return null
        val bitmap = runCatching {
            val parsed = Uri.parse(uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && parsed.scheme == "content") {
                context.contentResolver.loadThumbnail(parsed, Size(THUMB_PX, THUMB_PX), null)
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, parsed)
                    // A full-resolution frame is ~8 MB; the row shows 66dp. Decode small.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_PX, THUMB_PX)
                    } else {
                        retriever.getFrameAtTime(0)?.let(::scaleDown)
                    }
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }.getOrNull()?.asImageBitmap()
        if (bitmap == null) failed += uri else cache.put(uri, bitmap)
        return bitmap
    }
}

@Composable
private fun rememberVideoFrame(uri: String): ImageBitmap? {
    val context = LocalContext.current
    val frame by produceState(initialValue = VideoFrames.cache.get(uri), uri) {
        // produceState keeps its state across key changes: reset it, or a recycled row keeps the
        // previous video's frame and never loads its own.
        value = VideoFrames.cache.get(uri)
        if (value == null) value = withContext(Dispatchers.IO) { VideoFrames.load(context.applicationContext, uri) }
    }
    return frame
}

@Composable
private fun EmptyHistory(text: String) {
    val palette = liquidPalette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(palette, LiquidRadii.row, style = GlassStyle.Clear)
            .drawBehind {
                val stroke = 1.2.dp.toPx()
                val inset = 5.dp.toPx()
                drawRoundRect(
                    color = palette.accent.copy(alpha = 0.35f),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                    cornerRadius = CornerRadius(LiquidRadii.row.toPx() - inset),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                )
            }
            .padding(horizontal = 20.dp, vertical = 34.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = palette.inkTertiary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Footer() {
    val palette = liquidPalette
    Text(
        text = "抖音在 DCIM/Douyin，X 在 DCIM/X · v${BuildConfig.VERSION_NAME}",
        style = LiquidType.monoCaption,
        color = palette.inkTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    )
}

// ───────────────────────── Floating dock & snackbar ─────────────────────────

/**
 * Floating capsule over the list. Cards scroll right behind it and are refracted at its rim.
 * The selected option sits under its own bright lens that springs between segments.
 */
@Composable
private fun FloatingFilterDock(
    selected: HistoryFilter,
    onSelect: (HistoryFilter) -> Unit,
    backdrop: LiquidBackdrop,
    modifier: Modifier = Modifier,
) {
    val palette = liquidPalette
    val segment = 84.dp
    val inset = 4.dp
    val lensOffset by animateDpAsState(
        targetValue = segment * selected.ordinal,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "dockLens",
    )
    Box(
        modifier = modifier
            .width(segment * HistoryFilter.entries.size + inset * 2)
            .height(DockHeight)
            .liquidGlass(palette, DockHeight / 2, backdrop)
            .padding(inset),
    ) {
        Box(
            modifier = Modifier
                .offset(x = lensOffset)
                .width(segment)
                .fillMaxHeight()
                .liquidGlass(palette, (DockHeight - inset * 2) / 2, backdrop, GlassStyle.Lens),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup(),
        ) {
            HistoryFilter.entries.forEach { filter ->
                val active = filter == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(filter) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) androidx.compose.ui.text.font.FontWeight.Bold else null,
                        color = if (active) palette.accent else palette.inkSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassSnackbar(
    message: String,
    action: String?,
    backdrop: LiquidBackdrop,
    onAction: () -> Unit,
) {
    val palette = liquidPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .liquidGlass(palette, 25.dp, backdrop)
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkPrimary,
            modifier = Modifier.weight(1f),
        )
        if (action != null) {
            LiquidButton(text = action, onClick = onAction, height = 38.dp)
        }
    }
}

// ───────────────────────── Settings & Update ─────────────────────────

@Composable
private fun SettingsSheet(
    state: UiState,
    busy: Boolean,
    onCheckUpdate: () -> Unit,
    onUpdateUrl: (String) -> Unit,
    onCheckOnLaunch: (Boolean) -> Unit,
) {
    val palette = liquidPalette
    var urlFocused by remember { mutableStateOf(false) }
    val focus by animateFloatAsState(if (urlFocused) 1f else 0f, tween(200), label = "urlFocus")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = "设置与更新", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                Text(
                    text = "当前版本 ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(palette, LiquidRadii.row, style = GlassStyle.Clear),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = LiquidRadii.row, topEnd = LiquidRadii.row))
                    .clickable(role = Role.Switch) { onCheckOnLaunch(!state.checkOnLaunch) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = "启动时自动检查", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                    Text(
                        text = "打开应用时查一次 GitHub 上的新版本",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.checkOnLaunch,
                    onCheckedChange = onCheckOnLaunch,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.accent,
                        checkedBorderColor = palette.accent,
                        uncheckedThumbColor = palette.inkTertiary,
                        uncheckedTrackColor = palette.wellFill,
                        uncheckedBorderColor = palette.inkTertiary.copy(alpha = 0.5f),
                    ),
                )
            }

            GlassDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "更新地址", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassWell(palette, 14.dp, focus)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = state.updateUrl,
                        onValueChange = onUpdateUrl,
                        singleLine = true,
                        textStyle = LiquidType.monoUrl.copy(color = palette.inkPrimary),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { urlFocused = it.isFocused },
                    )
                }
            }
        }

        LiquidButton(
            text = if (state.updateChecking) "正在检查…" else "检查更新",
            icon = AppIcons.Retry,
            busy = state.updateChecking,
            enabled = !busy && !state.updateChecking && !state.updateDownloading,
            onClick = onCheckUpdate,
            modifier = Modifier.fillMaxWidth(),
            height = 50.dp,
        )

        // The checking message is already shown on the button.
        val status = state.updateStatus.takeUnless { state.updateChecking || it == "正在检查更新…" }.orEmpty()
        AnimatedVisibility(
            visible = status.isNotBlank(),
            enter = fadeIn(tween(180)) + expandVertically(),
            exit = fadeOut(tween(140)) + shrinkVertically(),
        ) {
            val good = status.startsWith("已是最新")
            val bad = status.startsWith("读不到") || status.contains("失败") || status.startsWith("没有网络")
            val tint = when {
                good -> palette.saved.ink
                bad -> palette.failed.ink
                else -> palette.inkSecondary
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .glassWell(palette, 14.dp)
                    .padding(horizontal = 13.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = if (good) AppIcons.CheckCircle else AppIcons.AlertCircle,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(text = status, style = MaterialTheme.typography.bodySmall, color = tint)
            }
        }
    }
}

@Composable
private fun UpdateDialog(
    offer: RemoteUpdate,
    downloading: Boolean,
    progress: Float?,
    status: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = liquidPalette
    // Only surface status text after the user tried to download, so a stale check message never shows here.
    var attempted by remember(offer) { mutableStateOf(false) }

    GlassDialog(onDismissRequest = { if (!downloading) onDismiss() }) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BrandIcon(size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "发现新版本", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VersionPill("v${BuildConfig.VERSION_NAME}", highlighted = false)
                    Icon(
                        imageVector = AppIcons.ArrowRight,
                        contentDescription = "升级到",
                        tint = palette.inkTertiary,
                        modifier = Modifier.size(15.dp),
                    )
                    VersionPill("v${offer.versionName.removePrefix("v")}", highlighted = true)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "更新说明", style = MaterialTheme.typography.labelMedium, color = palette.inkSecondary)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassWell(palette)
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(
                    text = offer.changelog.ifBlank { "这个版本没有写更新说明。" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkPrimary,
                )
            }

            if (downloading) {
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidProgressBar(progress = progress, height = 7.dp, modifier = Modifier.weight(1f))
                    if (progress != null) {
                        Text(text = "${(progress * 100).toInt()}%", style = LiquidType.monoLabel, color = palette.accent)
                    }
                }
            } else if (attempted && status.isNotBlank()) {
                Text(text = status, style = MaterialTheme.typography.bodySmall, color = palette.failed.ink)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LiquidButton(
                text = "以后再说",
                kind = LiquidButtonKind.Glass,
                enabled = !downloading,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                height = 48.dp,
            )
            LiquidButton(
                text = if (downloading) "正在下载…" else "下载并安装",
                busy = downloading,
                enabled = !downloading,
                onClick = {
                    attempted = true
                    onDownload()
                },
                modifier = Modifier.weight(1.45f),
                height = 48.dp,
            )
        }
    }
}

@Composable
private fun VersionPill(text: String, highlighted: Boolean) {
    val palette = liquidPalette
    Text(
        text = text,
        style = LiquidType.monoLabel,
        color = if (highlighted) palette.accent else palette.inkSecondary,
        modifier = Modifier
            .drawBehind {
                drawRoundRect(
                    color = if (highlighted) palette.accent.copy(alpha = 0.12f) else palette.wellFill,
                    cornerRadius = CornerRadius(size.height / 2),
                )
                drawSpecularRim(palette, size.height / 2, strength = 0.8f)
            }
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

// ───────────────────────── Formatting & System Intents ─────────────────────────

private fun formatTime(epochMs: Long): String {
    if (epochMs <= 0) return ""
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(epochMs).atZone(zone)
    val clock = "%02d:%02d".format(time.hour, time.minute)
    val today = LocalDate.now(zone)
    return when (time.toLocalDate()) {
        today -> "今天 $clock"
        today.minusDays(1) -> "昨天 $clock"
        else -> "${time.monthValue}月${time.dayOfMonth}日 $clock"
    }
}

/** MIME type to hand to other apps for these entries. */
internal fun shareMimeType(entries: List<HistoryEntry>): String = when {
    entries.isNotEmpty() && entries.all { it.isImage } -> "image/*"
    entries.none { it.isImage } -> "video/mp4"
    else -> "*/*"
}

/**
 * A URI another app may open. Android 8–9 saves return `file://` paths under DCIM, which would
 * throw FileUriExposedException when put in an Intent; those go through our FileProvider.
 */
internal fun shareableUri(context: Context, uri: String): Uri {
    val parsed = Uri.parse(uri)
    if (parsed.scheme != "file") return parsed
    val path = parsed.path ?: return parsed
    return try {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
    } catch (_: IllegalArgumentException) {
        parsed
    }
}

/** Shares videos as video/mp4 and image posts as image/any (every saved picture of the post). */
internal fun shareMedia(context: Context, entries: List<HistoryEntry>) {
    val uris = entries.flatMap { it.savedUris }.distinct().map { shareableUri(context, it) }
    if (uris.isEmpty()) return
    val type = shareMimeType(entries)
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            this.type = type
            putExtra(Intent.EXTRA_STREAM, uris.first())
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            this.type = type
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
    }
    val clip = ClipData.newUri(context.contentResolver, "media", uris.first())
    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
    intent.clipData = clip
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val title = if (type == "image/*") "分享图片" else "分享"
    try {
        context.startActivity(Intent.createChooser(intent, title))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到可以分享的应用", Toast.LENGTH_SHORT).show()
    }
}

/** Opens the video, or the first picture of an image post, in the system viewer. */
internal fun openMedia(context: Context, entry: HistoryEntry) {
    val uri = entry.savedUris.firstOrNull() ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(shareableUri(context, uri), if (entry.isImage) "image/*" else "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val what = if (entry.isImage) "查看这张图片" else "播放这个视频"
        Toast.makeText(context, "没有找到可以${what}的应用", Toast.LENGTH_SHORT).show()
    }
}
