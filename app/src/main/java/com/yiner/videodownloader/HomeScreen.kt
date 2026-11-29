package com.yiner.videodownloader

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yiner.videodownloader.parser.Platform
import com.yiner.videodownloader.parser.RemoteUpdate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.withTimeoutOrNull

private val ScreenPadding = 18.dp
private const val UNDO_WINDOW_MS = 6_000L

@OptIn(ExperimentalMaterial3Api::class)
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
) {
    val busy = state.phase == Phase.Working
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val palette = studioPalette
    val colors = MaterialTheme.colorScheme

    // Deletes happen at once; this snackbar is the safety net. A newer delete restarts it.
    LaunchedEffect(state.historyUndo?.id) {
        val undo = state.historyUndo ?: return@LaunchedEffect
        val result = withTimeoutOrNull(UNDO_WINDOW_MS) {
            snackbar.showSnackbar(undo.message, actionLabel = "撤销", duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) onUndoDelete(undo.id) else onUndoDismissed(undo.id)
    }

    Scaffold(
        containerColor = palette.canvas,
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(StudioRadii.lg),
                    containerColor = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface,
                    actionColor = colors.inversePrimary,
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle warm atmospheric top veil
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.brandAccent.copy(alpha = if (palette.isDark) 0.08f else 0.045f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ScreenPadding,
                    end = ScreenPadding,
                    top = padding.calculateTopPadding() + 10.dp,
                    bottom = padding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    Header(onOpenSettings = { showSettings = true })
                }
                item(key = "input") {
                    InputCard(
                        input = state.input,
                        busy = busy,
                        onInput = onInput,
                        onDownload = onDownloadInput,
                    )
                }
                if (state.phase == Phase.Working && state.dialogHidden) {
                    item(key = "background-download") {
                        BackgroundDownloadChip(
                            status = state.status,
                            progress = state.progress,
                            onClick = onShowDownload,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                item(key = "history-title") {
                    SectionTitle(
                        title = "下载记录",
                        count = state.history.size,
                        onClearAll = if (state.history.isNotEmpty()) onClearHistory else null,
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                    )
                }
                if (state.history.isEmpty()) {
                    item(key = "history-empty") { EmptyHistory() }
                } else {
                    items(
                        items = state.history,
                        key = { it.id.ifBlank { "${it.savedAt}-${it.awemeId}-${it.title}-${it.contentUri}" } },
                    ) { entry ->
                        HistoryRow(
                            entry = entry,
                            onOpen = onOpen,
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
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.surfaceCard,
            scrimColor = palette.scrim.copy(alpha = 0.55f),
            shape = RoundedCornerShape(topStart = StudioRadii.sheet, topEnd = StudioRadii.sheet),
            dragHandle = { StudioSheetHandle() },
        ) {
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
            title = if (clipboardOffer.platform == Platform.X) {
                "发现剪贴板里的 X 链接"
            } else {
                "发现剪贴板里的抖音链接"
            },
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
        onPlay = onOpen,
        onShare = onShare,
        onRetry = onRetryDownload,
        onClose = onDismissResult,
    )

    if (state.phase == Phase.Picking && state.choices.isNotEmpty()) {
        VideoPickerSheet(
            choices = state.choices,
            selected = state.selected,
            onToggle = onToggleChoice,
            onToggleAll = onToggleAllChoices,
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
private fun Header(onOpenSettings: () -> Unit) {
    val palette = studioPalette
    val settingsInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_brand),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(48.dp * 0.22f)),
        )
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
                text = "抖音和 X · 分享即存",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .pressScale(settingsInteraction)
                .clip(RoundedCornerShape(StudioRadii.md))
                .background(palette.surfaceCard)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.md))
                .clickable(
                    interactionSource = settingsInteraction,
                    indication = ripple(color = palette.inkPrimary),
                    role = Role.Button,
                    onClick = onOpenSettings,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "设置与更新",
                tint = palette.inkPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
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
    val palette = studioPalette
    StudioDialog(
        onDismissRequest = onDismiss,
        accentStripeColor = palette.brandAccent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconBadge(
                icon = AppIcons.Link,
                containerColor = palette.brandSoft,
                borderColor = palette.brandBorder,
                contentColor = palette.onBrandSoft,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(StudioRadii.md))
                .background(palette.surfaceWell)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.md))
                .padding(horizontal = 13.dp, vertical = 11.dp),
        ) {
            Text(
                text = url,
                style = StudioType.monoUrl,
                color = palette.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioSecondaryButton(
                text = "忽略",
                enabled = enabled,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                height = 48.dp,
                containerColor = Color.Transparent,
                borderColor = palette.borderSubtle,
                contentColor = palette.inkSecondary,
            )
            StudioPrimaryButton(
                text = "立即下载",
                icon = AppIcons.Download,
                enabled = enabled,
                useBrandAccent = true,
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
    onInput: (String) -> Unit,
    onDownload: () -> Unit,
) {
    val palette = studioPalette
    val clipboard = LocalClipboardManager.current
    var focused by remember { mutableStateOf(false) }

    val wellBorderColor by animateColorAsState(
        targetValue = if (focused) palette.brandAccent else palette.borderSubtle,
        animationSpec = tween(180),
        label = "inputFocusBorder",
    )

    StudioCard(
        contentPadding = PaddingValues(16.dp),
        verticalSpacing = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.brandAccent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "粘贴分享链接",
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                modifier = Modifier.weight(1f),
            )
            AnimatedContent(
                targetState = input.isEmpty(),
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(110)) },
                label = "inputQuickAction",
            ) { isEmpty ->
                if (isEmpty) {
                    SmallActionChip(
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
                    SmallActionChip(
                        icon = AppIcons.Clear,
                        label = "清空",
                        emphasized = false,
                        enabled = !busy,
                        onClick = { onInput("") },
                    )
                }
            }
        }

        // Recessed editorial input well with animated focus border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 98.dp)
                .clip(RoundedCornerShape(StudioRadii.md))
                .background(palette.surfaceWell)
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = wellBorderColor,
                    shape = RoundedCornerShape(StudioRadii.md),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = input,
                onValueChange = onInput,
                enabled = !busy,
                minLines = 3,
                maxLines = 6,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.inkPrimary),
                cursorBrush = SolidColor(palette.brandAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (input.isEmpty()) {
                            Text(
                                text = "粘贴抖音或 X 的分享链接",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkTertiary,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }

        StudioPrimaryButton(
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
private fun SmallActionChip(
    icon: ImageVector,
    label: String,
    emphasized: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = studioPalette
    val interaction = remember { MutableInteractionSource() }
    val bg = if (emphasized) palette.brandSoft else palette.surfaceWell
    val border = if (emphasized) palette.brandBorder else palette.borderSubtle
    val fg = when {
        !enabled -> palette.inkTertiary
        emphasized -> palette.onBrandSoft
        else -> palette.inkSecondary
    }
    Row(
        modifier = Modifier
            .height(32.dp)
            .pressScale(interaction, enabled = enabled)
            .clip(RoundedCornerShape(StudioRadii.sm))
            .background(if (enabled) bg else palette.surfaceWell)
            .border(1.dp, if (enabled) border else palette.borderSubtle, RoundedCornerShape(StudioRadii.sm))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = fg),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

@Composable
private fun BackgroundDownloadChip(
    status: String,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = studioPalette
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .clip(RoundedCornerShape(StudioRadii.card))
            .background(palette.workingContainer)
            .border(1.dp, palette.workingBorder, RoundedCornerShape(StudioRadii.card))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = palette.working),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulsingDot(color = palette.working, size = 7.dp)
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
            Text(
                text = "查看",
                style = MaterialTheme.typography.labelMedium,
                color = palette.working,
                modifier = Modifier
                    .clip(RoundedCornerShape(StudioRadii.xs))
                    .background(palette.surfaceCard.copy(alpha = if (palette.isDark) 0.4f else 0.85f))
                    .border(1.dp, palette.workingBorder, RoundedCornerShape(StudioRadii.xs))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        StudioProgressBar(
            progress = progress,
            color = palette.working,
            trackColor = palette.workingBorder.copy(alpha = 0.45f),
            height = 3.dp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ───────────────────────── History ─────────────────────────

@Composable
private fun SectionTitle(
    title: String,
    count: Int,
    onClearAll: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val palette = studioPalette
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.History,
            contentDescription = null,
            tint = palette.inkSecondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.inkPrimary,
        )
        if (count > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$count",
                style = StudioType.monoLabel,
                color = palette.inkSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(StudioRadii.xs))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.xs))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        if (onClearAll != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(StudioRadii.sm))
                    .clickable(role = Role.Button, onClick = onClearAll)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "清空",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                )
            }
        }
    }
}

private enum class HistoryTone { Saved, Failed, Working }

private fun historyTone(entry: HistoryEntry): HistoryTone = when {
    entry.success -> HistoryTone.Saved
    entry.message.startsWith("正在") -> HistoryTone.Working
    else -> HistoryTone.Failed
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryRow(
    entry: HistoryEntry,
    onOpen: (HistoryEntry) -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    onCopiedLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = studioPalette
    val haptics = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val openable = entry.success && entry.contentUri != null
    val tone = historyTone(entry)
    val canCopy = !entry.success && entry.sourceUrl.isNotBlank()
    val canRetry = canCopy && tone != HistoryTone.Working

    val accent = when (tone) {
        HistoryTone.Saved -> palette.saved
        HistoryTone.Failed -> palette.failed
        HistoryTone.Working -> palette.working
    }
    val cardBorder = when (tone) {
        HistoryTone.Saved -> palette.borderSubtle
        HistoryTone.Failed -> palette.failedBorder
        HistoryTone.Working -> palette.workingBorder
    }
    val badgeBg = when (tone) {
        HistoryTone.Saved -> palette.savedContainer
        HistoryTone.Failed -> palette.failedContainer
        HistoryTone.Working -> palette.workingContainer
    }
    val badgeBorder = when (tone) {
        HistoryTone.Saved -> palette.savedBorder
        HistoryTone.Failed -> palette.failedBorder
        HistoryTone.Working -> palette.workingBorder
    }
    val badgeLabel = when (tone) {
        HistoryTone.Saved -> "已保存"
        HistoryTone.Failed -> "失败"
        HistoryTone.Working -> "下载中"
    }

    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(StudioRadii.card))
            .background(palette.surfaceCard)
            .border(1.dp, cardBorder, RoundedCornerShape(StudioRadii.card))
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (openable) "打开视频" else "更多操作",
                onLongClickLabel = "更多操作",
                onClick = { if (openable) onOpen(entry) else menuOpen = true },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
            ),
        verticalAlignment = Alignment.Top,
    ) {
        // Left architectural status rail
        Box(
            modifier = Modifier
                .padding(vertical = 13.dp)
                .width(3.dp)
                .fillMaxHeight()
                .background(accent, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 13.dp, top = 13.dp, bottom = 13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Top line: title + top-right status label
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = entry.title.ifBlank { "视频" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .clip(RoundedCornerShape(StudioRadii.sm))
                        .background(badgeBg)
                        .border(1.dp, badgeBorder, RoundedCornerShape(StudioRadii.sm))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (tone == HistoryTone.Working) {
                        PulsingDot(color = accent, size = 5.dp)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                    )
                }
            }

            // Metadata row: platform micro-tag + author + tabular timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val platformLabel = entry.platform.ifBlank { "抖音" }
                Text(
                    text = platformLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(StudioRadii.xs))
                        .background(palette.surfaceWell)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                val details = listOfNotNull(
                    entry.author.takeIf { it.isNotBlank() },
                    formatTime(entry.savedAt).takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }

            // Failure detail or live in-place retry progress
            if (tone == HistoryTone.Failed && entry.message.isNotBlank()) {
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.failed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (tone == HistoryTone.Working && entry.message.isNotBlank()) {
                Text(
                    text = entry.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.working,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(Modifier.padding(top = 4.dp, end = 2.dp)) {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = AppIcons.More,
                    contentDescription = "更多操作",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = RoundedCornerShape(StudioRadii.lg),
                containerColor = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.borderStrong),
                shadowElevation = if (palette.isDark) 0.dp else 8.dp,
            ) {
                if (openable) {
                    DropdownMenuItem(
                        text = { Text("打开视频", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = {
                            Icon(AppIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        colors = MenuDefaults.itemColors(
                            textColor = palette.inkPrimary,
                            leadingIconColor = palette.inkSecondary,
                        ),
                        onClick = {
                            menuOpen = false
                            onOpen(entry)
                        },
                    )
                }
                if (canCopy) {
                    DropdownMenuItem(
                        text = { Text("复制链接", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = {
                            Icon(AppIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        colors = MenuDefaults.itemColors(
                            textColor = palette.inkPrimary,
                            leadingIconColor = palette.inkSecondary,
                        ),
                        onClick = {
                            menuOpen = false
                            onCopiedLink(entry.sourceUrl)
                            clipboard.setText(AnnotatedString(entry.sourceUrl))
                            Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                        },
                    )
                }
                if (canRetry) {
                    DropdownMenuItem(
                        text = { Text("重新下载", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = {
                            Icon(AppIcons.Retry, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        colors = MenuDefaults.itemColors(
                            textColor = palette.inkPrimary,
                            leadingIconColor = palette.inkSecondary,
                        ),
                        onClick = {
                            menuOpen = false
                            onRetry()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("删除", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = {
                        Icon(AppIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    colors = MenuDefaults.itemColors(
                        textColor = palette.failed,
                        leadingIconColor = palette.failed,
                    ),
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun EmptyHistory() {
    val palette = studioPalette
    val dashColor = palette.borderStrong
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(StudioRadii.card))
            .background(palette.surfaceCard.copy(alpha = if (palette.isDark) 0.45f else 0.55f))
            .drawBehind {
                val strokePx = 1.dp.toPx()
                val half = strokePx / 2f
                val radiusPx = (StudioRadii.card.toPx() - half).coerceAtLeast(0f)
                val dashOn = 5.dp.toPx()
                val dashOff = 4.dp.toPx()
                drawRoundRect(
                    color = dashColor,
                    topLeft = Offset(half, half),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    style = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), 0f),
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
            }
            .padding(horizontal = 20.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "暂无下载记录",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Footer() {
    val palette = studioPalette
    Text(
        text = "抖音在 DCIM/Douyin，X 在 DCIM/X · v${BuildConfig.VERSION_NAME}",
        style = StudioType.monoCaption,
        color = palette.inkTertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    )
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
    val palette = studioPalette
    var urlFocused by remember { mutableStateOf(false) }
    val urlBorderColor by animateColorAsState(
        targetValue = if (urlFocused) palette.brandAccent else palette.borderSubtle,
        animationSpec = tween(180),
        label = "urlBorder",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_brand),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(42.dp * 0.22f)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "设置与更新",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary,
                )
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
                .clip(RoundedCornerShape(StudioRadii.card))
                .background(palette.surfaceWell)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.card)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) { onCheckOnLaunch(!state.checkOnLaunch) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "启动时自动检查",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary,
                    )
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
                        checkedThumbColor = palette.onBrandAccent,
                        checkedTrackColor = palette.brandAccent,
                        checkedBorderColor = palette.brandAccent,
                        uncheckedThumbColor = palette.inkSecondary,
                        uncheckedTrackColor = palette.surfaceCard,
                        uncheckedBorderColor = palette.borderStrong,
                    ),
                )
            }

            HorizontalDivider(
                color = palette.borderSubtle,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "更新地址",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(StudioRadii.md))
                        .background(palette.surfaceCard)
                        .border(
                            width = if (urlFocused) 1.5.dp else 1.dp,
                            color = urlBorderColor,
                            shape = RoundedCornerShape(StudioRadii.md),
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = state.updateUrl,
                        onValueChange = onUpdateUrl,
                        singleLine = true,
                        textStyle = StudioType.monoUrl.copy(color = palette.inkPrimary),
                        cursorBrush = SolidColor(palette.brandAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { urlFocused = it.isFocused },
                    )
                }
            }
        }

        StudioPrimaryButton(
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
                good -> palette.saved
                bad -> palette.failed
                else -> palette.inkSecondary
            }
            val bg = when {
                good -> palette.savedContainer
                bad -> palette.failedContainer
                else -> palette.surfaceWell
            }
            val border = when {
                good -> palette.savedBorder
                bad -> palette.failedBorder
                else -> palette.borderSubtle
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(StudioRadii.md))
                    .background(bg)
                    .border(1.dp, border, RoundedCornerShape(StudioRadii.md))
                    .padding(horizontal = 13.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = if (good) AppIcons.CheckCircle else AppIcons.AlertCircle,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = tint,
                )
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
    val palette = studioPalette
    // Only surface status text after the user tried to download, so a stale check message never shows here.
    var attempted by remember(offer) { mutableStateOf(false) }

    StudioDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        accentStripeColor = palette.brandAccent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconBadge(
                icon = AppIcons.SystemUpdate,
                containerColor = palette.brandSoft,
                borderColor = palette.brandBorder,
                contentColor = palette.onBrandSoft,
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "发现新版本",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.inkPrimary,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
            Text(
                text = "更新说明",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkSecondary,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(StudioRadii.md))
                    .background(palette.surfaceWell)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(StudioRadii.md))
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
                    StudioProgressBar(
                        progress = progress,
                        color = palette.brandAccent,
                        trackColor = palette.surfaceWell,
                        height = 6.dp,
                        modifier = Modifier.weight(1f),
                    )
                    if (progress != null) {
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = StudioType.monoLabel,
                            color = palette.brandAccent,
                        )
                    }
                }
            } else if (attempted && status.isNotBlank()) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.failed,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StudioSecondaryButton(
                text = "以后再说",
                enabled = !downloading,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                height = 46.dp,
                containerColor = Color.Transparent,
                borderColor = palette.borderSubtle,
                contentColor = palette.inkSecondary,
            )
            StudioPrimaryButton(
                text = if (downloading) "正在下载…" else "下载并安装",
                busy = downloading,
                enabled = !downloading,
                useBrandAccent = true,
                onClick = {
                    attempted = true
                    onDownload()
                },
                modifier = Modifier.weight(1.45f),
                height = 46.dp,
            )
        }
    }
}

@Composable
private fun VersionPill(text: String, highlighted: Boolean) {
    val palette = studioPalette
    Text(
        text = text,
        style = StudioType.monoLabel,
        color = if (highlighted) palette.onBrandSoft else palette.inkSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(StudioRadii.xs))
            .background(if (highlighted) palette.brandSoft else palette.surfaceWell)
            .border(
                width = 1.dp,
                color = if (highlighted) palette.brandBorder else palette.borderSubtle,
                shape = RoundedCornerShape(StudioRadii.xs),
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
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

internal fun shareVideos(context: Context, entries: List<HistoryEntry>) {
    val uris = entries.mapNotNull { entry ->
        entry.contentUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
    }
    if (uris.isEmpty()) return
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uris.first())
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "video/mp4"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
    }
    val clip = ClipData.newUri(context.contentResolver, "video", uris.first())
    uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
    intent.clipData = clip
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(Intent.createChooser(intent, "分享视频"))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到可以分享的应用", Toast.LENGTH_SHORT).show()
    }
}

internal fun openVideo(context: Context, entry: HistoryEntry) {
    val uri = entry.contentUri ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uri), "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有找到可以播放这个视频的应用", Toast.LENGTH_SHORT).show()
    }
}
