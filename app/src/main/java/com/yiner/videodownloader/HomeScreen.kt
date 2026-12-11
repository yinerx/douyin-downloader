package com.yiner.videodownloader

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.yiner.videodownloader.parser.Platform
import com.yiner.videodownloader.parser.RemoteUpdate
import com.yiner.videodownloader.parser.VideoQuality
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val ScreenPadding = 22.dp
private val CapsuleHeight = 68.dp
private val CapsuleGap = 12.dp
private val TopBarHeight = 58.dp
private const val UNDO_WINDOW_MS = 6_000L

/**
 * G6「时间线输入」: a solid, date-grouped timeline of downloads and one floating Liquid Glass
 * capsule at the bottom. The capsule is the input and the only primary action; its round button
 * changes with the state (paste & download, download the clipboard link, cancel, share the saved file, retry).
 */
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
    onVideoQuality: (VideoQuality) -> Unit = {},
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onDeleteHistory: (List<HistoryEntry>) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onUndoDelete: (Long) -> Unit = {},
    onUndoDismissed: (Long) -> Unit = {},
    onToggleChoice: (Int) -> Unit = {},
    onConfirmChoices: () -> Unit = {},
    onDismissChoices: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onDismissResult: () -> Unit = {},
    onRetryDownload: () -> Unit = {},
    onRetryHistory: (HistoryEntry) -> Unit = {},
    onCopiedLink: (String) -> Unit = {},
    onShare: (List<HistoryEntry>) -> Unit = {},
    onFilter: (HistoryFilter) -> Unit = {},
    startInSettings: Boolean = false,
) {
    var showSettings by rememberSaveable { mutableStateOf(startInSettings) }
    val snackbar = remember { SnackbarHostState() }
    val palette = liquidPalette
    // The solid timeline is recorded into [scene]; the glass controls float over it and bend it.
    val scene = rememberLiquidBackdrop()
    val bars = WindowInsets.systemBars.asPaddingValues()
    val visible = state.history.filteredBy(state.historyFilter)
    val days = remember(visible) { timelineDays(visible) }

    // Deletes happen at once; this snackbar is the safety net. A newer delete restarts it.
    LaunchedEffect(state.historyUndo?.id) {
        val undo = state.historyUndo ?: return@LaunchedEffect
        val result = kotlinx.coroutines.withTimeoutOrNull(UNDO_WINDOW_MS) {
            snackbar.showSnackbar(undo.message, actionLabel = "撤销", duration = SnackbarDuration.Indefinite)
        }
        if (result == SnackbarResult.ActionPerformed) onUndoDelete(undo.id) else onUndoDismissed(undo.id)
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .liquidBackdropSource(scene)
                .background(palette.background),
            contentPadding = PaddingValues(
                top = bars.calculateTopPadding() + TopBarHeight - 8.dp,
                bottom = bars.calculateBottomPadding() + CapsuleGap + CapsuleHeight + 28.dp,
            ),
        ) {
            item(key = "title") {
                TimelineTitle(
                    filter = state.historyFilter,
                    onFilter = onFilter,
                    onClear = when {
                        visible.isEmpty() -> null
                        state.historyFilter == HistoryFilter.All -> onClearHistory
                        else -> ({ onDeleteHistory(visible) })
                    },
                )
            }
            if (visible.isEmpty()) {
                item(key = "empty") {
                    EmptyHistory(
                        text = when {
                            state.history.isEmpty() -> "还没有下载记录"
                            state.historyFilter == HistoryFilter.Image -> "还没有图文记录"
                            else -> "还没有视频记录"
                        },
                    )
                }
            }
            days.forEach { day ->
                item(key = "day-${day.label}") { DayHeader(day.label, Modifier.animateItem()) }
                items(
                    items = day.entries,
                    key = { it.id.ifBlank { "${it.savedAt}-${it.awemeId}-${it.title}-${it.contentUri}" } },
                ) { entry ->
                    TimelineRow(
                        entry = entry,
                        onOpen = onOpen,
                        onShare = { onShare(listOf(entry)) },
                        onDelete = { onDeleteHistory(listOf(entry)) },
                        onRetry = { onRetryHistory(entry) },
                        onCopiedLink = onCopiedLink,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (visible.isNotEmpty()) item(key = "footer") { Footer() }
        }

        TopScrollEdge(height = bars.calculateTopPadding() + 12.dp)

        GlassIconButton(
            icon = Icons.Filled.Settings,
            contentDescription = "设置与更新",
            onClick = { showSettings = true },
            backdrop = scene,
            size = 46.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = bars.calculateTopPadding() + 6.dp, end = 16.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 18.dp, end = 18.dp, bottom = CapsuleGap),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SnackbarHost(hostState = snackbar) { data ->
                GlassSnackbar(
                    message = data.visuals.message,
                    action = data.visuals.actionLabel,
                    backdrop = scene,
                    onAction = { data.performAction() },
                )
            }
            InputCapsule(
                state = state,
                backdrop = scene,
                onInput = onInput,
                onDownloadInput = onDownloadInput,
                onDownloadClipboard = onDownloadClipboard,
                onDismissClipboard = onDismissClipboard,
                onCancel = onCancelDownload,
                onShare = onShare,
                onRetry = onRetryDownload,
                onDismissResult = onDismissResult,
            )
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(tween(260)) { it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(180)),
        ) {
            SettingsPage(
                state = state,
                busy = state.phase == Phase.Working,
                onBack = { showSettings = false },
                onCheckUpdate = onCheckUpdate,
                onUpdateUrl = onUpdateUrl,
                onCheckOnLaunch = onCheckOnLaunch,
                onVideoQuality = onVideoQuality,
            )
        }
    }

    if (state.phase == Phase.Picking && state.choices.isNotEmpty()) {
        MediaPickerSheet(
            kind = state.pickerKind,
            choices = state.choices,
            selected = state.selected,
            onToggle = onToggleChoice,
            onConfirm = onConfirmChoices,
            onDismiss = onDismissChoices,
        )
    }

    // A share that arrives while the settings page is open goes straight to the picker.
    LaunchedEffect(state.phase) {
        if (state.phase == Phase.Picking) showSettings = false
    }

    val offer = state.updateOffer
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

/** Content fades under the status bar instead of colliding with it (iOS scroll-edge effect). */
@Composable
private fun TopScrollEdge(height: androidx.compose.ui.unit.Dp) {
    val palette = liquidPalette
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    0f to palette.background,
                    0.6f to palette.background.copy(alpha = 0.85f),
                    1f to palette.background.copy(alpha = 0f),
                ),
            ),
    )
}

// ───────────────────────── Bottom input capsule ─────────────────────────

internal enum class CapsuleMode { Idle, Offer, Editing, Working, Done, Failed }

internal fun capsuleMode(state: UiState, editing: Boolean): CapsuleMode = when {
    state.phase == Phase.Working -> CapsuleMode.Working
    state.clipboard != null && !editing -> CapsuleMode.Offer
    state.phase == Phase.Success -> CapsuleMode.Done
    state.phase == Phase.Error -> CapsuleMode.Failed
    editing || state.input.isNotBlank() -> CapsuleMode.Editing
    else -> CapsuleMode.Idle
}

@Composable
private fun InputCapsule(
    state: UiState,
    backdrop: LiquidBackdrop,
    onInput: (String) -> Unit,
    onDownloadInput: () -> Unit,
    onDownloadClipboard: () -> Unit,
    onDismissClipboard: () -> Unit,
    onCancel: () -> Unit,
    onShare: (List<HistoryEntry>) -> Unit,
    onRetry: () -> Unit,
    onDismissResult: () -> Unit,
) {
    val palette = liquidPalette
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    var editing by rememberSaveable { mutableStateOf(false) }
    var wantFocus by remember { mutableStateOf(false) }
    val mode = capsuleMode(state, editing)
    val savedList = state.savedNow.filter { it.success && it.savedUris.isNotEmpty() }
    val saved = savedList.firstOrNull()

    fun startEditing() {
        when (mode) {
            CapsuleMode.Offer -> onDismissClipboard()
            CapsuleMode.Done, CapsuleMode.Failed -> {
                onDismissResult()
                onInput("")
            }
            else -> Unit
        }
        editing = true
        wantFocus = true
    }

    fun pasteAndDownload() {
        val text = clipboard.getText()?.text.orEmpty()
        if (text.isBlank()) {
            Toast.makeText(context, "剪贴板里没有链接，先去抖音或 X 复制一下", Toast.LENGTH_SHORT).show()
            return
        }
        onInput(text)
        onDownloadInput()
    }

    LaunchedEffect(wantFocus, mode) {
        if (wantFocus && mode == CapsuleMode.Editing) {
            focus.requestFocus()
            wantFocus = false
        }
    }
    // A finished or cancelled run leaves the input as it was; the capsule goes back to idle.
    LaunchedEffect(state.phase) {
        if (state.phase == Phase.Working) {
            editing = false
            focusManager.clearFocus()
        }
    }

    val small: String?
    val smallColor: Color
    when (mode) {
        CapsuleMode.Idle -> {
            small = "读取剪贴板里的抖音或 X 链接"
            smallColor = palette.inkSecondary
        }
        CapsuleMode.Offer -> {
            small = if (state.clipboard?.platform == Platform.X) "发现剪贴板里的 X 链接" else "发现剪贴板里的抖音链接"
            smallColor = palette.inkSecondary
        }
        CapsuleMode.Editing -> {
            small = null
            smallColor = palette.inkSecondary
        }
        CapsuleMode.Working -> {
            small = "下载中"
            smallColor = palette.working.ink
        }
        CapsuleMode.Done -> {
            small = "已保存到相册"
            smallColor = palette.saved.ink
        }
        CapsuleMode.Failed -> {
            small = "没有下载成功"
            smallColor = palette.failed.ink
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CapsuleHeight)
            .liquidGlass(palette, CapsuleHeight / 2, backdrop)
            .padding(start = 22.dp, end = 9.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (mode == CapsuleMode.Editing || mode == CapsuleMode.Working) {
                        Modifier
                    } else {
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClickLabel = "输入链接", role = Role.Button) { startEditing() }
                    },
                ),
        ) {
            if (mode == CapsuleMode.Editing) {
                BasicTextField(
                    value = state.input,
                    onValueChange = onInput,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.inkPrimary, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (state.input.isNotBlank()) onDownloadInput()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .onFocusChanged { if (!it.isFocused && state.input.isBlank()) editing = false }
                        .semantics { contentDescription = "抖音或 X 链接" },
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (state.input.isEmpty()) {
                                Text(
                                    text = "粘贴抖音或 X 链接",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.inkTertiary,
                                    maxLines = 1,
                                )
                            }
                            inner()
                        }
                    },
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (small != null) {
                        Text(
                            text = small,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = smallColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val big = when (mode) {
                        CapsuleMode.Idle -> "粘贴并下载"
                        CapsuleMode.Offer -> state.clipboard?.url?.removePrefix("https://")?.removePrefix("http://").orEmpty()
                        CapsuleMode.Working -> state.status.ifBlank { "正在处理…" }
                        CapsuleMode.Done -> saved?.title?.takeIf { it.isNotBlank() } ?: state.status
                        CapsuleMode.Failed -> state.status.ifBlank { "下载失败" }
                        CapsuleMode.Editing -> ""
                    }
                    Text(
                        text = big,
                        style = if (mode == CapsuleMode.Offer) {
                            LiquidType.monoUrl.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp)
                        },
                        color = palette.inkPrimary,
                        maxLines = if (mode == CapsuleMode.Failed) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        val goLabel: String
        val goIcon: ImageVector
        val go: () -> Unit
        when (mode) {
            CapsuleMode.Idle -> {
                goLabel = "粘贴并下载"; goIcon = AppIcons.Paste; go = ::pasteAndDownload
            }
            CapsuleMode.Offer -> {
                goLabel = "立即下载"; goIcon = AppIcons.Download; go = onDownloadClipboard
            }
            CapsuleMode.Editing -> if (state.input.isBlank()) {
                goLabel = "粘贴并下载"; goIcon = AppIcons.Paste; go = ::pasteAndDownload
            } else {
                goLabel = "立即下载"; goIcon = AppIcons.Download
                go = {
                    focusManager.clearFocus()
                    onDownloadInput()
                }
            }
            CapsuleMode.Working -> {
                goLabel = "取消下载"; goIcon = AppIcons.Close; go = onCancel
            }
            CapsuleMode.Done -> {
                // After a save the round button shares the just-saved file(s) right away.
                goLabel = "分享"
                goIcon = AppIcons.Share
                go = { if (savedList.isNotEmpty()) onShare(savedList) }
            }
            CapsuleMode.Failed -> {
                goLabel = "重新下载"; goIcon = AppIcons.Retry; go = onRetry
            }
        }
        GlassGoButton(
            icon = goIcon,
            contentDescription = goLabel,
            onClick = go,
            ring = mode == CapsuleMode.Working,
            progress = state.progress,
            muted = mode == CapsuleMode.Working,
        )
    }
}

// ───────────────────────── Timeline ─────────────────────────

@Composable
private fun TimelineTitle(
    filter: HistoryFilter,
    onFilter: (HistoryFilter) -> Unit,
    onClear: (() -> Unit)?,
) {
    val palette = liquidPalette
    var open by remember { mutableStateOf(false) }
    Box(modifier = Modifier.padding(start = ScreenPadding - 6.dp, end = ScreenPadding, bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "筛选记录", role = Role.DropdownList) { open = true }
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when (filter) {
                    HistoryFilter.All -> "记录"
                    HistoryFilter.Video -> "视频"
                    HistoryFilter.Image -> "图文"
                },
                style = MaterialTheme.typography.displaySmall,
                color = palette.inkPrimary,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = AppIcons.ChevronDown,
                contentDescription = null,
                tint = palette.inkTertiary,
                modifier = Modifier.size(20.dp).padding(top = 3.dp),
            )
        }
        G6Menu(expanded = open, onDismiss = { open = false }) {
            HistoryFilter.entries.forEach { option ->
                MenuItem(
                    label = if (option == HistoryFilter.All) "全部记录" else option.label,
                    icon = if (option == filter) AppIcons.Check else null,
                    onClick = {
                        open = false
                        onFilter(option)
                    },
                )
            }
            if (onClear != null) {
                HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 4.dp))
                MenuItem(
                    label = if (filter == HistoryFilter.All) "清空记录" else "清空这些记录",
                    icon = AppIcons.Delete,
                    danger = true,
                    onClick = {
                        open = false
                        onClear()
                    },
                )
            }
        }
    }
}

@Composable
private fun DayHeader(label: String, modifier: Modifier = Modifier) {
    val palette = liquidPalette
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
        color = palette.inkSecondary,
        modifier = modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 18.dp, bottom = 4.dp),
    )
}

/** One day of the timeline. */
internal data class TimelineDay(val label: String, val entries: List<HistoryEntry>)

/** Groups the (newest-first) history by calendar day, keeping its order. */
internal fun timelineDays(
    entries: List<HistoryEntry>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): List<TimelineDay> {
    val days = mutableListOf<TimelineDay>()
    entries.forEach { entry ->
        val label = dayLabel(entry.savedAt, zone, today)
        val last = days.lastOrNull()
        if (last != null && last.label == label) {
            days[days.lastIndex] = last.copy(entries = last.entries + entry)
        } else {
            days += TimelineDay(label, listOf(entry))
        }
    }
    return days
}

internal fun dayLabel(epochMs: Long, zone: ZoneId, today: LocalDate): String {
    if (epochMs <= 0) return "更早"
    val date = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
    return when {
        date == today -> "今天"
        date == today.minusDays(1) -> "昨天"
        date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日"
        else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    }
}

internal fun clockOf(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    if (epochMs <= 0) return ""
    val time = Instant.ofEpochMilli(epochMs).atZone(zone)
    return "%02d:%02d".format(time.hour, time.minute)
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

/** "[抖音 · 视频]", "[X · 视频]", or "[抖音]" + "[图文 · 9张]". Failed rows only name the platform. */
internal fun mediaTags(entry: HistoryEntry): List<String> {
    val platform = entry.platform.ifBlank { "抖音" }
    return when {
        !entry.success -> listOf(platform)
        entry.isImage -> listOf(platform, "图文 · ${entry.itemCount}张")
        else -> listOf("$platform · 视频")
    }
}

/** Debug screenshots only: the history id whose row menu starts open. Always null in the app. */
internal val LocalOpenMenuFor = staticCompositionLocalOf<String?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineRow(
    entry: HistoryEntry,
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
    val canCopy = entry.sourceUrl.isNotBlank()
    val canRetry = !entry.success && canCopy && tone != HistoryTone.Working
    val openLabel = if (entry.isImage) "查看图片" else "打开视频"
    val startOpen = LocalOpenMenuFor.current == entry.id
    var menuOpen by remember { mutableStateOf(startOpen) }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                .padding(horizontal = ScreenPadding, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = clockOf(entry.savedAt),
                style = LiquidType.monoLabel.copy(fontWeight = FontWeight.Normal, fontSize = 12.5.sp),
                color = palette.inkSecondary,
                modifier = Modifier
                    .width(48.dp)
                    .padding(top = 2.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = entry.title.ifBlank { if (entry.isImage) "图文" else "视频" },
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = (mediaTags(entry) + listOfNotNull(entry.author.takeIf { it.isNotBlank() })).joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                when (tone) {
                    HistoryTone.Failed -> if (entry.message.isNotBlank()) {
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = palette.failed.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HistoryTone.Working -> Text(
                        text = progressOf(entry.message)?.let { "下载中 ${(it * 100).toInt()}%" } ?: "下载中",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = palette.working.ink,
                        maxLines = 1,
                    )
                    HistoryTone.Saved -> Unit
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.size(24.dp).padding(top = 1.dp), contentAlignment = Alignment.Center) {
                when (tone) {
                    HistoryTone.Working -> {
                        val progress = progressOf(entry.message)
                        if (progress != null) {
                            CircularProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.size(19.dp),
                                strokeWidth = 2.2.dp,
                                color = palette.working.rim,
                                trackColor = palette.line,
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.2.dp, color = palette.working.rim)
                        }
                    }
                    HistoryTone.Failed -> Icon(
                        imageVector = AppIcons.AlertCircle,
                        contentDescription = "失败",
                        tint = palette.failed.ink,
                        modifier = Modifier.size(21.dp),
                    )
                    HistoryTone.Saved -> Unit
                }
            }
        }
        Box(modifier = Modifier.align(Alignment.BottomEnd).padding(end = ScreenPadding)) {
            G6Menu(expanded = menuOpen, onDismiss = { menuOpen = false }, offset = DpOffset((-8).dp, (-6).dp)) {
                fun run(action: () -> Unit): () -> Unit = {
                    menuOpen = false
                    action()
                }
                if (openable) MenuItem(openLabel, if (entry.isImage) AppIcons.Photo else AppIcons.Play, onClick = run { onOpen(entry) })
                if (openable) MenuItem("分享", AppIcons.Share, onClick = run(onShare))
                if (canCopy) {
                    MenuItem("复制链接", AppIcons.Copy, onClick = run {
                        onCopiedLink(entry.sourceUrl)
                        clipboard.setText(AnnotatedString(entry.sourceUrl))
                        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                    })
                }
                if (canRetry) MenuItem("重新下载", AppIcons.Retry, onClick = run(onRetry))
                MenuItem("删除", AppIcons.Delete, danger = true, onClick = run(onDelete))
            }
        }
    }
}

/** Solid menu: a content surface with a soft rim, not glass (it is a separate popup window). */
@Composable
private fun G6Menu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable () -> Unit,
) {
    val palette = liquidPalette
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
        shape = RoundedCornerShape(18.dp),
        containerColor = if (palette.isDark) Color(0xFF2C2C2E) else palette.card,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, palette.line),
        shadowElevation = if (palette.isDark) 0.dp else 12.dp,
        tonalElevation = 0.dp,
    ) { content() }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector?, danger: Boolean = false, onClick: () -> Unit) {
    val palette = liquidPalette
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            }
        },
        colors = MenuDefaults.itemColors(
            textColor = if (danger) palette.failed.ink else palette.inkPrimary,
            leadingIconColor = if (danger) palette.failed.ink else palette.inkPrimary,
        ),
        onClick = onClick,
    )
}

@Composable
private fun EmptyHistory(text: String) {
    val palette = liquidPalette
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.titleSmall, color = palette.inkSecondary, textAlign = TextAlign.Center)
        Text(
            text = "在抖音或 X 里复制链接，回来点下面的按钮",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkTertiary,
            textAlign = TextAlign.Center,
        )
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
            .padding(top = 22.dp),
    )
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
            .heightIn(min = 52.dp)
            .liquidGlass(palette, 26.dp, backdrop)
            .padding(start = 20.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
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

// ───────────────────────── Settings & update ─────────────────────────

@Composable
private fun SettingsPage(
    state: UiState,
    busy: Boolean,
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit,
    onUpdateUrl: (String) -> Unit,
    onCheckOnLaunch: (Boolean) -> Unit,
    onVideoQuality: (VideoQuality) -> Unit,
) {
    BackHandler(onBack = onBack)
    val palette = liquidPalette
    val bars = WindowInsets.systemBars.asPaddingValues()
    val scene = rememberLiquidBackdrop()
    val checking = state.updateChecking
    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .liquidBackdropSource(scene)
                .background(palette.background)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = bars.calculateTopPadding() + TopBarHeight,
                    bottom = bars.calculateBottomPadding() + CapsuleGap + CapsuleHeight + 28.dp,
                ),
        ) {
            Text(
                text = "设置与更新",
                style = MaterialTheme.typography.displaySmall,
                color = palette.inkPrimary,
                modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = 14.dp),
            )
            Text(
                text = "下载清晰度",
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkSecondary,
                modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, bottom = 2.dp),
            )
            QualityOption("1080p", "最清楚", VideoQuality.P1080, state.videoQuality, onVideoQuality)
            Hairline()
            QualityOption("720p", "默认，体积更小", VideoQuality.P720, state.videoQuality, onVideoQuality)
            Hairline()
            QualityOption("最小档", "体积最小，画质最低", VideoQuality.SMALLEST, state.videoQuality, onVideoQuality)
            Text(
                text = "只对抖音生效；所选清晰度没有时，自动用最接近的一档。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 8.dp, bottom = 22.dp),
            )
            SettingRow(
                modifier = Modifier.clickable(role = Role.Switch) { onCheckOnLaunch(!state.checkOnLaunch) },
            ) {
                Text("启动时自动检查", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = state.checkOnLaunch,
                    onCheckedChange = onCheckOnLaunch,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = palette.ctaBottom.copy(alpha = 1f),
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = if (palette.isDark) Color(0xFF39393D) else Color(0xFFE5E5EA),
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
            Hairline()
            SettingRow {
                Text("更新地址", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
                Spacer(Modifier.width(16.dp))
                BasicTextField(
                    value = state.updateUrl,
                    onValueChange = onUpdateUrl,
                    singleLine = true,
                    textStyle = LiquidType.monoUrl.copy(color = palette.inkSecondary, textAlign = TextAlign.End),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "更新地址" },
                )
            }
            Hairline()
            SettingRow {
                Text("当前版本", style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary, modifier = Modifier.weight(1f))
                Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyLarge, color = palette.inkSecondary)
            }
            val status = state.updateStatus.takeUnless { checking || it == "正在检查更新…" }.orEmpty()
            if (status.isNotBlank()) {
                val good = status.startsWith("已是最新")
                val bad = status.startsWith("读不到") || status.contains("失败") || status.startsWith("没有网络")
                val tint = when {
                    good -> palette.saved.ink
                    bad -> palette.failed.ink
                    else -> palette.inkSecondary
                }
                Row(
                    modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = 16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = if (good) AppIcons.Check else AppIcons.AlertCircle,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp).padding(top = 1.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(text = status, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tint)
                }
            }
        }

        TopScrollEdge(height = bars.calculateTopPadding() + 12.dp)

        GlassIconButton(
            icon = AppIcons.Back,
            contentDescription = "返回",
            onClick = onBack,
            backdrop = scene,
            size = 46.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = bars.calculateTopPadding() + 6.dp, start = 16.dp),
        )

        GlassActionCapsule(
            text = if (checking) "正在检查…" else "检查更新",
            icon = AppIcons.Retry,
            contentDescription = "检查更新",
            busy = checking,
            enabled = !busy && !checking && !state.updateDownloading,
            onClick = onCheckUpdate,
            backdrop = scene,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = CapsuleGap),
        )
    }
}

/** One choice of the quality list: a solid row, the picked one carries the check mark. */
@Composable
private fun QualityOption(
    title: String,
    hint: String,
    quality: VideoQuality,
    selected: VideoQuality,
    onSelect: (VideoQuality) -> Unit,
) {
    val palette = liquidPalette
    val picked = quality == selected
    SettingRow(
        modifier = Modifier
            .selectable(selected = picked, role = Role.RadioButton) { onSelect(quality) }
            .semantics { contentDescription = "下载清晰度 $title，$hint" },
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.inkPrimary)
        Spacer(Modifier.width(10.dp))
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary, modifier = Modifier.weight(1f))
        if (picked) {
            Icon(
                imageVector = AppIcons.Check,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingRow(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(horizontal = ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun Hairline() {
    HorizontalDivider(thickness = 0.5.dp, color = liquidPalette.line, modifier = Modifier.padding(start = ScreenPadding))
}

/** Full-width glass capsule with a label and the round green go button: one action. */
@Composable
internal fun GlassActionCapsule(
    text: String,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    backdrop: LiquidBackdrop? = null,
) {
    val palette = liquidPalette
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(CapsuleHeight)
            .pressScale(interaction, enabled = enabled)
            .liquidGlass(palette, CapsuleHeight / 2, backdrop)
            .clip(RoundedCornerShape(CapsuleHeight / 2))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 22.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.5.sp),
            color = if (enabled || busy) palette.inkPrimary else palette.onDisabled,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        GlassGoButton(
            icon = icon,
            contentDescription = contentDescription,
            onClick = onClick,
            enabled = enabled,
            busy = busy,
        )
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
    var attempted by remember(offer) { mutableStateOf(false) }
    GlassDialog(onDismissRequest = { if (!downloading) onDismiss() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_brand),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = "发现新版本", style = MaterialTheme.typography.titleLarge, color = palette.inkPrimary)
                Text(
                    text = "${BuildConfig.VERSION_NAME} → ${offer.versionName.removePrefix("v")}",
                    style = LiquidType.monoLabel,
                    color = palette.inkSecondary,
                )
            }
        }
        Text(
            text = offer.changelog.ifBlank { "这个版本没有写更新说明。" },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .verticalScroll(rememberScrollState()),
        )
        if (attempted && !downloading && status.isNotBlank()) {
            Text(text = status, style = MaterialTheme.typography.bodySmall, color = palette.failed.ink)
        }
        AnimatedContent(
            targetState = downloading,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "updateAction",
        ) { busy ->
            LiquidButton(
                text = if (busy) progress?.let { "正在下载 ${(it * 100).toInt()}%" } ?: "正在下载…" else "下载并安装",
                icon = AppIcons.Download,
                busy = busy,
                enabled = !busy,
                onClick = {
                    attempted = true
                    onDownload()
                },
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp,
            )
        }
    }
}

// ───────────────────────── Open & share ─────────────────────────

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
