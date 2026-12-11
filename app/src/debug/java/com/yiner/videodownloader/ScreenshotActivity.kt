package com.yiner.videodownloader

import android.graphics.Color as AndroidColor
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yiner.videodownloader.parser.Platform
import com.yiner.videodownloader.parser.RemoteUpdate
import java.time.LocalDate
import java.time.ZoneId

/**
 * Debug-only gallery of the G6 screens with fixed sample data, for screenshots and visual review:
 * adb shell am start -n com.yiner.videodownloader/.ScreenshotActivity --es scene offer --ez dark false
 * Scenes: offer, idle, picker, images, working, done, failed, settings, update, empty, menu.
 * --ei tier 26 / 31 forces the fallback or blur-only glass tier.
 */
class ScreenshotActivity : ComponentActivity() {
    private var scene by mutableStateOf("offer")
    private var dark by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        apply(intent)
        setContent {
            val bars = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT) else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            LaunchedEffect(dark) { enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars) }
            // New scenes arrive through onNewIntent: the process stays warm, nothing restarts.
            key(scene, dark) {
                DouyinSaveTheme(darkTheme = dark) {
                    var state by remember { mutableStateOf(sampleState(scene)) }
                    CompositionLocalProvider(LocalOpenMenuFor provides ("a6".takeIf { scene == "menu" })) {
                    HomeScreen(
                        state = state,
                        onInput = { state = state.copy(input = it) },
                        onDownloadInput = {},
                        onDownloadClipboard = {},
                        onDismissClipboard = { state = state.copy(clipboard = null) },
                        onOpen = {},
                        onCheckUpdate = {},
                        onUpdateUrl = { state = state.copy(updateUrl = it) },
                        onCheckOnLaunch = { state = state.copy(checkOnLaunch = it) },
                        onVideoQuality = { state = state.copy(videoQuality = it) },
                        onDownloadUpdate = {},
                        onDismissUpdate = { state = state.copy(updateOffer = null) },
                        onToggleChoice = { i ->
                            state = state.copy(selected = if (i in state.selected) state.selected - i else state.selected + i)
                        },
                        onFilter = { state = state.copy(historyFilter = it) },
                        startInSettings = scene == "settings",
                    )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        apply(intent)
    }

    private fun apply(intent: Intent) {
        LiquidLens.forcedTier = intent.getIntExtra("tier", 0).takeIf { it > 0 }
        scene = intent.getStringExtra("scene") ?: "offer"
        dark = intent.getBooleanExtra("dark", false)
    }

    override fun onDestroy() {
        LiquidLens.forcedTier = null
        super.onDestroy()
    }
}

private fun at(daysAgo: Long, hour: Int, minute: Int): Long =
    LocalDate.now().minusDays(daysAgo).atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun row(
    id: String,
    title: String,
    platform: String,
    author: String,
    savedAt: Long,
    message: String = "",
    success: Boolean = message.isEmpty(),
    image: Int = 0,
) = HistoryEntry(
    awemeId = id,
    title = title,
    author = author,
    savedAt = savedAt,
    success = success,
    message = message,
    contentUri = if (success) "content://media/external/video/media/$id" else null,
    platform = platform,
    sourceUrl = "https://v.douyin.com/$id/",
    id = id,
    mediaType = if (image > 0) MEDIA_IMAGE else MEDIA_VIDEO,
    itemCount = if (image > 0) image else 1,
)

internal fun sampleHistory(): List<HistoryEntry> {
    val today = LocalDate.now()
    fun daysTo(month: Int, day: Int): Long {
        val target = LocalDate.of(today.year, month, day)
        return (today.toEpochDay() - target.toEpochDay()).coerceAtLeast(2)
    }
    return listOf(
        row("a1", "周末骑行｜沿着海岸线追落日", "抖音", "海风骑行日记", at(0, 21, 36)),
        row("a2", "Starship booster catch, tower cam angle", "X", "@launchcam", at(0, 20, 12)),
        row("a3", "三分钟学会拉花，新手也能一次成功", "抖音", "咖啡实验室", at(0, 19, 48), message = "正在下载 62%"),
        row("a4", "深夜食堂｜葱油拌面的做法", "抖音", "", at(1, 23, 5), message = "这个链接打不开，作品可能已删除或设为私密。"),
        row("a5", "春日樱花九宫格", "抖音", "花期观察员", at(1, 19, 2), image = 9),
        row("a6", "城市夜景延时摄影合集", "抖音", "路灯下的人", at(1, 18, 20)),
        row("a7", "Sourdough crumb shot, slow pan", "X", "@field_notes", at(daysTo(12, 8), 9, 14)),
        row("a8", "第 2 个 · Morning run recap", "X", "@trailpace", at(daysTo(12, 7), 7, 58), message = "X 拒绝了这次请求，换个网络或稍后再试。"),
        row("a9", "海边日出的 30 秒", "抖音", "早起的人", at(daysTo(12, 7), 6, 40)),
    )
}

private fun sampleState(scene: String): UiState {
    val history = if (scene == "empty") emptyList() else sampleHistory()
    val base = UiState(
        history = history,
        updateUrl = BuildConfig.UPDATE_URL,
        checkOnLaunch = true,
    )
    val offer = ClipboardOffer("7.43 复制打开抖音 https://v.douyin.com/iRNBho6u/", "https://v.douyin.com/iRNBho6u/", Platform.DOUYIN)
    val videos = listOf(
        MediaChoice(1, "第 1 个", "1 分 8 秒", null),
        MediaChoice(2, "第 2 个", "42 秒", null),
        MediaChoice(3, "第 3 个", "动图 · 6 秒", null),
        MediaChoice(4, "第 4 个", "15 秒", null),
    )
    return when (scene) {
        "offer" -> base.copy(clipboard = offer)
        "picker" -> base.copy(phase = Phase.Picking, choices = videos, selected = setOf(1, 3), pickerKind = PickerKind.XVideos)
        "images" -> base.copy(
            phase = Phase.Picking,
            choices = (1..9).map { MediaChoice(it, "第 $it 张", "", null) },
            selected = (1..9).toSet() - 4,
            pickerKind = PickerKind.DouyinImages,
        )
        "working" -> base.copy(phase = Phase.Working, status = "正在下载 62%", progress = 0.62f)
        "done" -> base.copy(phase = Phase.Success, status = "已保存到相册（DCIM/Douyin）", savedNow = history.take(1))
        "failed" -> base.copy(phase = Phase.Error, status = "这个链接打不开，作品可能已删除或设为私密。")
        "settings" -> base.copy(updateStatus = "已是最新版本（${BuildConfig.VERSION_NAME}）")
        "update" -> base.copy(
            updateOffer = RemoteUpdate(
                versionCode = BuildConfig.VERSION_CODE + 1,
                versionName = "1.4.0",
                changelog = "- 全新 G6「时间线输入」界面：按日期分组的记录，底部一个玻璃输入胶囊\n- 剪贴板里的链接直接显示在胶囊里，点右侧圆钮立即下载\n- 下载进度、完成和失败都在胶囊里，不再弹窗",
                downloadUrl = "https://example.invalid/app.apk",
            ),
        )
        else -> base
    }
}
