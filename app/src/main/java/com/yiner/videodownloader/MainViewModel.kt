package com.yiner.videodownloader

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yiner.videodownloader.parser.AwemeIds
import com.yiner.videodownloader.parser.DownloadNames
import com.yiner.videodownloader.parser.DouyinRequest
import com.yiner.videodownloader.parser.VideoQuality
import com.yiner.videodownloader.parser.ParseException
import com.yiner.videodownloader.parser.Platform
import com.yiner.videodownloader.parser.RemoteUpdate
import com.yiner.videodownloader.parser.ResolvedDouyinMedia
import com.yiner.videodownloader.parser.ResolvedImagePost
import com.yiner.videodownloader.parser.ResolvedVideo
import com.yiner.videodownloader.parser.DouyinImage
import com.yiner.videodownloader.parser.ShareTextParser
import com.yiner.videodownloader.parser.VideoInfoParser
import com.yiner.videodownloader.parser.XLinks
import com.yiner.videodownloader.parser.XPost
import com.yiner.videodownloader.parser.XVideo
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

internal enum class Phase { Idle, Working, Picking, Success, Error }

internal data class ClipboardOffer(val rawText: String, val url: String, val platform: Platform)

/** 选择面板里的一项：X 帖子里的一个视频，或抖音图文里的一张图。 */
internal data class MediaChoice(
    val index: Int,
    val title: String,
    val detail: String,
    val thumbnailUrl: String?,
)

/** 选择面板在选什么。X 多视频默认一个都不选；抖音图文默认全选。 */
internal enum class PickerKind { XVideos, DouyinImages }

/** 底部筛选栏的三个选项。 */
internal enum class HistoryFilter(val label: String) {
    All("全部"),
    Video("视频"),
    Image("图文"),
}

internal fun List<HistoryEntry>.filteredBy(filter: HistoryFilter): List<HistoryEntry> = when (filter) {
    HistoryFilter.All -> this
    HistoryFilter.Video -> filterNot { it.isImage }
    HistoryFilter.Image -> filter { it.isImage }
}

internal data class UiState(
    val input: String = "",
    val clipboard: ClipboardOffer? = null,
    val phase: Phase = Phase.Idle,
    val status: String = "",
    val progress: Float? = null,
    val history: List<HistoryEntry> = emptyList(),
    val updateUrl: String = "",
    val checkOnLaunch: Boolean = true,
    val videoQuality: VideoQuality = VideoQuality.Default,
    val updateStatus: String = "",
    val updateChecking: Boolean = false,
    val updateOffer: RemoteUpdate? = null,
    val updateDownloading: Boolean = false,
    val updateProgress: Float? = null,
    val historyUndo: HistoryUndo? = null,
    val choices: List<MediaChoice> = emptyList(),
    val selected: Set<Int> = emptySet(),
    val pickerKind: PickerKind = PickerKind.XVideos,
    val historyFilter: HistoryFilter = HistoryFilter.All,
    val dialogHidden: Boolean = false,
    val savedNow: List<HistoryEntry> = emptyList(),
)

/** A just-deleted batch the user can still bring back from the snackbar. */
internal data class HistoryUndo(val id: Long, val message: String)

internal class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val historyStore = HistoryStore(app)
    private val prefs = UpdatePrefs(app)
    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    // 读超时放短：卡住 30 秒就当断线，VideoDownloader.write 会用 Range 接着下，不用干等 3 分钟再整个重来。
    private val downloadClient = client.newBuilder()
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val http = HttpCalls()
    private val linkResolver = LinkResolver(client, http)
    private val sharePage = HttpSharePage(client, http)
    private val xClient = XClient(client, http)
    private val downloader = VideoDownloader(downloadClient, http)
    private val imageDownloader = ImageDownloader(downloadClient, http)
    private val gallery = GallerySaver(app, downloader)
    private val updater = AppUpdater(app, client)
    private val _installRequests = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val installRequests: SharedFlow<String> = _installRequests.asSharedFlow()

    private class DeletedBatch(val id: Long, val snapshot: List<HistoryEntry>, val removed: List<HistoryEntry>)

    private var lastDeleted: DeletedBatch? = null
    private var nextUndoId = 0L

    var routerSource: RouterJsonSource? = null

    private val _state = MutableStateFlow(
        UiState(
            history = historyStore.load(),
            updateUrl = prefs.updateUrl(),
            checkOnLaunch = prefs.checkOnLaunch(),
            videoQuality = prefs.videoQuality(),
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        // 常驻通知里的进度：只在下载进行中、文字或百分比变了才推一次。
        viewModelScope.launch {
            _state
                .map { s -> if (s.phase == Phase.Working) s.status to s.progress?.let { (it * 100).toInt() } else null }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { (status, percent) -> DownloadKeepAlive.update(status.ifBlank { "正在下载…" }, percent) }
        }
    }
    private var ignoredUrl: String? = null
    /** Exact clipboard text this app just wrote. Ignored when the window regains focus. */
    private var ownClipboard: String? = null
    /** Failed row being retried. New results replace it instead of appending another line. */
    // runId, updatingId and updatedOnce are read from download callbacks on Dispatchers.IO
    // (the permit lambda and noteHistoryStatus), so writes on the main thread must be visible.
    @Volatile
    private var updatingId: String? = null
    private var updatingPriorMessage: String? = null
    @Volatile
    private var updatedOnce = false
    private var pendingX: XPost? = null
    private var pendingSources: XClient.Sources? = null
    private var pendingImages: ResolvedImagePost? = null
    private var currentIsX = false
    @Volatile
    private var runId = 0
    private var lastText = ""

    fun updateInput(value: String) {
        _state.update { it.copy(input = value) }
    }

    fun offerClipboard(text: String) {
        if (_state.value.phase == Phase.Working) return
        val trimmed = text.trim()
        if (ownClipboard != null && trimmed == ownClipboard) return
        val link = runCatching { ShareTextParser.extract(text) }.getOrNull() ?: return
        if (link.url == ignoredUrl) return
        _state.update { it.copy(clipboard = ClipboardOffer(text, link.url, link.platform)) }
    }

    /** Remember text we put on the clipboard so the focus-time reader does not offer it back. */
    fun suppressOwnClipboard(text: String) {
        ownClipboard = text.trim()
    }

    fun dismissClipboard() {
        ignoredUrl = _state.value.clipboard?.url
        _state.update { it.copy(clipboard = null) }
    }

    fun downloadClipboard() {
        val offer = _state.value.clipboard ?: return
        start(offer.rawText)
    }

    fun downloadInput() {
        start(_state.value.input)
    }

    fun retryHistory(entry: HistoryEntry) {
        val url = entry.sourceUrl
        if (url.isBlank() || entry.id.isBlank()) return
        if (_state.value.phase == Phase.Working || _state.value.phase == Phase.Picking) return
        updatingPriorMessage = entry.message
        historyStore.update(entry.id) { it.copy(message = "正在下载…", success = false) }
        _state.update { it.copy(history = historyStore.load()) }
        start(url, replaceId = entry.id)
    }

    fun start(text: String) {
        start(text, replaceId = null)
    }

    private fun start(text: String, replaceId: String?) {
        if (replaceId == null) restoreUpdatingRow()
        runId++
        lastText = text
        updatingId = replaceId
        updatedOnce = false
        if (replaceId == null) updatingPriorMessage = null
        pendingX = null
        pendingSources = null
        pendingImages = null
        currentIsX = false
        ignoredUrl = runCatching { ShareTextParser.extract(text).url }.getOrNull()
        _state.update {
            it.copy(
                input = text,
                clipboard = null,
                phase = Phase.Working,
                status = "正在识别链接…",
                progress = null,
                choices = emptyList(),
                selected = emptySet(),
                dialogHidden = false,
                savedNow = emptyList(),
            )
        }
        launchWork { permit -> download(text, permit) }
    }

    fun cancelDownload() {
        if (_state.value.phase != Phase.Working) return
        runId++
        http.cancel()
        job?.cancel()
        job = null
        pendingX = null
        pendingSources = null
        pendingImages = null
        if (!updatedOnce) restoreUpdatingRow() else {
            updatingId = null
            updatingPriorMessage = null
        }
        _state.update {
            it.copy(
                phase = Phase.Idle,
                status = "",
                progress = null,
                choices = emptyList(),
                selected = emptySet(),
                dialogHidden = false,
                savedNow = emptyList(),
            )
        }
    }

    fun hideDownload() {
        if (_state.value.phase != Phase.Working) return
        _state.update { it.copy(dialogHidden = true) }
    }

    fun showDownload() {
        if (_state.value.phase == Phase.Idle || _state.value.phase == Phase.Picking) return
        _state.update { it.copy(dialogHidden = false) }
    }

    fun dismissResult() {
        val phase = _state.value.phase
        if (phase != Phase.Success && phase != Phase.Error) return
        _state.update {
            it.copy(phase = Phase.Idle, status = "", progress = null, dialogHidden = false, savedNow = emptyList())
        }
    }

    fun retryDownload() {
        val text = lastText
        if (text.isBlank()) return
        start(text)
    }

    fun toggleChoice(index: Int) {
        if (_state.value.phase != Phase.Picking) return
        _state.update { state ->
            val selected = state.selected.toMutableSet()
            if (!selected.add(index)) selected.remove(index)
            state.copy(selected = selected)
        }
    }

    fun toggleAllChoices() {
        if (_state.value.phase != Phase.Picking) return
        _state.update { state ->
            val all = state.choices.map { it.index }.toSet()
            val selected = if (state.selected.size == all.size) emptySet() else all
            state.copy(selected = selected)
        }
    }

    /** 反选：选中的取消，没选的选上。 */
    fun invertChoices() {
        if (_state.value.phase != Phase.Picking) return
        _state.update { state ->
            state.copy(selected = state.choices.map { it.index }.toSet() - state.selected)
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _state.update { it.copy(historyFilter = filter) }
    }

    fun confirmChoices() {
        if (_state.value.phase != Phase.Picking) return
        val imagePost = pendingImages
        if (imagePost != null) {
            val chosenImages = imagePost.images.filter { it.index in _state.value.selected }
            if (chosenImages.isEmpty()) return
            pendingImages = null
            currentIsX = false
            enterWorking("正在准备下载…")
            launchWork { permit -> saveDouyinImages(imagePost, chosenImages, permit) }
            return
        }
        val post = pendingX ?: return
        val sources = pendingSources
        val chosen = post.videos.filter { it.index in _state.value.selected }
        if (chosen.isEmpty()) return
        pendingX = null
        pendingSources = null
        currentIsX = true
        enterWorking("正在准备下载…")
        launchWork { permit -> downloadWithFallback(sources, post, chosen, permit) }
    }

    private fun enterWorking(status: String) {
        _state.update {
            it.copy(
                phase = Phase.Working,
                status = status,
                progress = null,
                choices = emptyList(),
                selected = emptySet(),
                clipboard = null,
                dialogHidden = false,
                savedNow = emptyList(),
            )
        }
    }

    fun dismissChoices() {
        if (_state.value.phase != Phase.Picking) return
        pendingX = null
        pendingSources = null
        pendingImages = null
        if (!updatedOnce) restoreUpdatingRow() else {
            updatingId = null
            updatingPriorMessage = null
        }
        _state.update {
            it.copy(phase = Phase.Idle, status = "", progress = null, choices = emptyList(), selected = emptySet())
        }
    }

    private fun launchWork(block: suspend (() -> Boolean) -> Unit) {
        val id = runId
        http.cancel()
        job?.cancel()
        job = viewModelScope.launch {
            val permit = { id == runId }
            DownloadKeepAlive.begin(getApplication())
            try {
                block(permit)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (!isActive || id != runId) return@launch
                val message = userMessage(error, currentIsX)
                Log.w(TAG, message, error)
                record(
                    success = false,
                    awemeId = "",
                    title = _state.value.input.take(40),
                    author = "",
                    message = message,
                    uri = null,
                    platform = if (currentIsX) "X" else "抖音",
                )
                if (id != runId) return@launch
                _state.update {
                    it.copy(
                        phase = Phase.Error,
                        status = message,
                        progress = null,
                        history = historyStore.load(),
                        choices = emptyList(),
                        selected = emptySet(),
                        dialogHidden = false,
                    )
                }
            } finally {
                DownloadKeepAlive.end(getApplication())
                if (id == runId && _state.value.phase != Phase.Picking) {
                    updatingId = null
                    updatingPriorMessage = null
                }
            }
        }
    }

    private suspend fun download(text: String, permit: () -> Boolean) {
        val link = ShareTextParser.extract(text)
        currentIsX = link.platform == Platform.X
        when (link.platform) {
            Platform.DOUYIN -> downloadDouyin(link.url, permit)
            Platform.X -> prepareX(link.url, permit)
        }
    }

    private suspend fun prepareX(url: String, permit: () -> Boolean) {
        setWorking("正在解析帖子…")
        val sources = withContext(Dispatchers.IO) { xClient.open(url, permit) }
        val post = withContext(Dispatchers.IO) { sources.next() }
            ?: throw ParseException("连接 X 失败，请检查网络后重试。")
        if (!permit()) throw CancellationException("已取消")
        if (post.videos.size <= 1) {
            downloadWithFallback(sources, post, post.videos, permit)
            return
        }
        pendingX = post
        pendingSources = sources
        _state.update {
            it.copy(
                phase = Phase.Picking,
                status = "",
                progress = null,
                pickerKind = PickerKind.XVideos,
                choices = post.videos.map { video ->
                    MediaChoice(
                        index = video.index,
                        title = "第 ${video.index} 个",
                        detail = choiceDetail(video),
                        thumbnailUrl = video.thumbnailUrl,
                    )
                },
                selected = emptySet(),
            )
        }
    }

    private suspend fun downloadWithFallback(
        sources: XClient.Sources?,
        post: XPost,
        videos: List<XVideo>,
        permit: () -> Boolean,
    ) {
        var currentPost = post
        var currentVideos = videos
        while (true) {
            try {
                downloadChosen(currentPost, currentVideos, permit)
                return
            } catch (error: ParseException) {
                if (error.definitive || sources == null) throw error
                val next = withContext(Dispatchers.IO) { sources.next() } ?: throw error
                if (!permit()) throw CancellationException("已取消")
                setWorking("正在换一个来源…")
                currentVideos = currentVideos.map { video ->
                    next.videos.getOrNull(video.index - 1) ?: video
                }
                currentPost = next
            }
        }
    }

    private suspend fun downloadChosen(post: XPost, videos: List<XVideo>, permit: () -> Boolean) {
        if (videos.isEmpty()) throw ParseException("请先选择要下载的视频。")
        val saved = mutableListOf<HistoryEntry>()
        videos.forEach { video ->
            if (!permit()) throw CancellationException("已取消")
            val prefix = if (post.videos.size > 1) "第 ${video.index} 个 · " else ""
            setWorking("${prefix}正在选择清晰度…")
            val chosen = withContext(Dispatchers.IO) {
                downloader.select(
                    video.urls,
                    userAgent = XLinks.USER_AGENT,
                    referer = null,
                    alternateReferers = listOf(XLinks.REFERER, "https://twitter.com/"),
                    statusAware = true,
                    minBytes = 1024,
                    permit = permit,
                )
            }
            var lastTick = 0L
            val uri = withContext(Dispatchers.IO) {
                gallery.save(
                    name = DownloadNames.xFileName(post.author, post.id, video.index, post.videos.size),
                    source = chosen,
                    album = "X",
                    onProgress = { read, total ->
                        val now = SystemClock.elapsedRealtime()
                        val done = total > 0 && read >= total
                        if (!done && now - lastTick < 200) return@save
                        lastTick = now
                        val fraction = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else null
                        val percent = if (total > 0) "正在下载 ${(read * 100 / total).toInt()}%" else "正在下载…"
                        _state.update { it.copy(phase = Phase.Working, status = prefix + percent, progress = fraction) }
                        noteHistoryStatus(prefix + percent)
                    },
                    userAgent = XLinks.USER_AGENT,
                    referer = chosen.referer,
                    minBytes = 1024,
                    permit = permit,
                    retryable = true,
                )
            }
            saved += record(
                success = true,
                awemeId = post.id,
                title = xTitle(post, video),
                author = post.author,
                message = "已保存到相册",
                uri = uri,
                platform = "X",
                thumbnailUri = video.thumbnailUrl,
            )
        }
        val status = if (saved.size == 1) {
            "已保存到相册（DCIM/X）"
        } else {
            "已保存 ${saved.size} 个视频到相册（DCIM/X）"
        }
        _state.update {
            it.copy(
                phase = Phase.Success,
                status = status,
                progress = 1f,
                history = historyStore.load(),
                savedNow = saved.toList(),
                dialogHidden = false,
            )
        }
    }

    private suspend fun downloadDouyin(url: String, permit: () -> Boolean) {
        setWorking("正在解析短链接…")
        val finalUrl = withContext(Dispatchers.IO) { linkResolver.resolve(url, permit) }
        Log.i(TAG, "resolved $finalUrl")
        if (finalUrl.contains("jingxuan") || finalUrl.contains("web_video_404")) {
            throw ParseException("这个链接打不开，作品可能已删除或设为私密。")
        }
        val preferNote = AwemeIds.isNoteOrSlides(url) || AwemeIds.isNoteOrSlides(finalUrl)
        val awemeId = AwemeIds.fromUrl(finalUrl) ?: AwemeIds.fromUrl(url)
            ?: throw ParseException("无法从链接中解析出作品编号。请确认是抖音视频或图文的分享链接。")

        setWorking(if (preferNote) "正在获取无水印原图…" else "正在获取无水印地址…")
        when (val media = resolveDouyin(awemeId, preferNote, permit)) {
            is ResolvedVideo -> saveDouyinVideo(media, permit)
            is ResolvedImagePost -> if (media.images.size == 1) {
                saveDouyinImages(media, media.images, permit)
            } else {
                offerImages(media)
            }
        }
    }

    /**
     * 先试服务端渲染页；拿不到再用隐藏 WebView 打开手机分享页。链接是图文时先开 note 页，
     * 否则先开 video 页；第一种页面超时或解析不出时换另一种，因为抖音的短链在两种类型之间会互跳。
     */
    private suspend fun resolveDouyin(
        awemeId: String,
        preferNote: Boolean,
        permit: () -> Boolean,
    ): ResolvedDouyinMedia {
        val ssrPage = DouyinRequest.ssrPage(awemeId, preferNote)
        val httpPayload = withContext(Dispatchers.IO) {
            runCatching { sharePage.fetch(ssrPage, permit) }.getOrElse { error ->
                if (error is CancellationException) throw error
                null
            }
        }
        httpPayload?.let { json -> runCatching { VideoInfoParser.parseMedia(json, awemeId) }.getOrNull() }?.let {
            Log.i(TAG, "source=ssr page=$ssrPage awemeId=$awemeId")
            return it
        }

        val source = routerSource ?: throw ParseException("界面还没准备好，请重试。")
        var firstFailure: ParseException? = null
        DouyinRequest.mobilePages(awemeId, preferNote).forEachIndexed { attempt, page ->
            if (!permit()) throw CancellationException("已取消")
            setWorking(if (attempt == 0) "正在打开分享页…" else "正在换一种分享页…")
            try {
                val timeout = if (attempt == 0) RouterJsonSource.DEFAULT_TIMEOUT_MS else FALLBACK_PAGE_TIMEOUT_MS
                val pageJson = source.load(page, awemeId, timeout)
                Log.i(TAG, "source=webview page=$page awemeId=$awemeId bytes=${pageJson.length}")
                return VideoInfoParser.parseMedia(pageJson, awemeId)
            } catch (error: ParseException) {
                Log.w(TAG, "page=$page failed: ${error.message}")
                if (firstFailure == null) firstFailure = error
            }
        }
        throw firstFailure ?: ParseException("没有拿到作品数据，请重试。")
    }

    private suspend fun saveDouyinVideo(video: ResolvedVideo, permit: () -> Boolean) {
        setWorking("正在选择清晰度…")
        val chosen = withContext(Dispatchers.IO) { downloader.select(video.downloadUrls, permit = permit, quality = _state.value.videoQuality) }
        Log.i(TAG, "uri=${video.videoUri} bytes=${chosen.totalBytes} play=${chosen.url.substringBefore('?')}")

        var lastTick = 0L
        val saved = withContext(Dispatchers.IO) {
            gallery.save(
                name = DownloadNames.fileName(video.title, video.awemeId),
                source = chosen,
                album = "Douyin",
                onProgress = { read, total ->
                    val now = SystemClock.elapsedRealtime()
                    val done = total > 0 && read >= total
                    if (!done && now - lastTick < 200) return@save
                    lastTick = now
                    val fraction = if (total > 0) (read.toFloat() / total).coerceIn(0f, 1f) else null
                    val label = if (total > 0) "正在下载 ${(read * 100 / total).toInt()}%" else "正在下载…"
                    _state.update { it.copy(phase = Phase.Working, status = label, progress = fraction) }
                    noteHistoryStatus(label)
                },
                permit = permit,
            )
        }
        val entry = record(
            success = true,
            awemeId = video.awemeId,
            title = video.title,
            author = video.author,
            message = "已保存到相册",
            uri = saved,
            thumbnailUri = video.coverUrl,
        )
        _state.update {
            it.copy(
                phase = Phase.Success,
                status = "已保存到相册（DCIM/Douyin）",
                progress = 1f,
                history = historyStore.load(),
                savedNow = listOf(entry),
                dialogHidden = false,
            )
        }
    }

    /** 多张图的图文先让用户勾选，默认全选，点一次就能全部保存。 */
    private fun offerImages(post: ResolvedImagePost) {
        pendingImages = post
        _state.update {
            it.copy(
                phase = Phase.Picking,
                status = "",
                progress = null,
                pickerKind = PickerKind.DouyinImages,
                choices = post.images.map { image ->
                    MediaChoice(
                        index = image.index,
                        title = "第 ${image.index} 张",
                        detail = imageDetail(image),
                        thumbnailUrl = image.urls.firstOrNull(),
                    )
                },
                selected = post.images.map { image -> image.index }.toSet(),
            )
        }
    }

    /**
     * 逐张下载并写进相册。整体进度 = (已完成张数 + 当前这张的进度) / 总张数。
     * 中途失败或取消时，已经存进相册的几张仍记一条历史，不会白下。
     */
    private suspend fun saveDouyinImages(
        post: ResolvedImagePost,
        images: List<DouyinImage>,
        permit: () -> Boolean,
    ) {
        val total = images.size
        val saved = mutableListOf<String>()
        var lastTick = 0L
        try {
            images.forEachIndexed { position, image ->
                if (!permit()) throw CancellationException("已取消")
                // One percentage everywhere: the overall progress of the whole batch, so the
                // dialog capsule, the status text and the history row never disagree or jump back.
                val step = if (total > 1) "正在下载第 ${position + 1}/$total 张" else "正在下载图片"
                fun report(overall: Float) {
                    val label = "$step (${(overall * 100).toInt()}%)"
                    _state.update { it.copy(phase = Phase.Working, status = label, progress = overall) }
                    noteHistoryStatus(label)
                }
                report(position.toFloat() / total)
                val fetched = withContext(Dispatchers.IO) {
                    imageDownloader.fetch(
                        urls = image.urls,
                        onProgress = { read, size ->
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastTick < 150) return@fetch
                            lastTick = now
                            val part = if (size > 0) (read.toFloat() / size).coerceIn(0f, 1f) else 0f
                            report((position + part) / total)
                        },
                        permit = permit,
                    )
                }
                val name = DownloadNames.douyinImageFileName(
                    title = post.title,
                    awemeId = post.awemeId,
                    index = image.index,
                    imageCount = post.images.size,
                    extension = fetched.format.extension,
                )
                saved += withContext(Dispatchers.IO) {
                    gallery.saveImage(name, fetched.format.mimeType, fetched.bytes, album = "Douyin", permit = permit)
                }
                Log.i(TAG, "image ${image.index}/${post.images.size} ${fetched.format} bytes=${fetched.bytes.size}")
            }
        } catch (error: Exception) {
            if (saved.isEmpty()) throw error
            recordImages(post, saved, "已保存 ${saved.size}/$total 张")
            _state.update { it.copy(history = historyStore.load()) }
            if (error is CancellationException || !permit()) throw error
            val message = "已保存 ${saved.size}/$total 张，第 ${saved.size + 1} 张没有下载成功：${userMessage(error)}"
            Log.w(TAG, message, error)
            _state.update {
                it.copy(phase = Phase.Error, status = message, progress = null, dialogHidden = false)
            }
            return
        }
        val entry = recordImages(post, saved, "已保存到相册")
        _state.update {
            it.copy(
                phase = Phase.Success,
                status = "已保存 ${saved.size} 张图片到相册（DCIM/Douyin）",
                progress = 1f,
                history = historyStore.load(),
                savedNow = listOf(entry),
                dialogHidden = false,
            )
        }
    }

    /** 一条图文无论存了几张，都只记一条历史，避免把 30 条上限刷满。 */
    private fun recordImages(post: ResolvedImagePost, saved: List<String>, message: String): HistoryEntry = record(
        success = true,
        awemeId = post.awemeId,
        title = post.title,
        author = post.author,
        message = message,
        uri = saved.first(),
        mediaType = MEDIA_IMAGE,
        itemCount = saved.size,
        contentUris = saved.toList(),
        thumbnailUri = saved.first(),
    )

    fun setCheckOnLaunch(enabled: Boolean) {
        prefs.setCheckOnLaunch(enabled)
        _state.update { it.copy(checkOnLaunch = enabled) }
    }

    fun setVideoQuality(quality: VideoQuality) {
        prefs.setVideoQuality(quality)
        _state.update { it.copy(videoQuality = quality) }
    }

    fun setUpdateUrl(url: String) {
        prefs.setUpdateUrl(url)
        _state.update { it.copy(updateUrl = url) }
    }

    fun checkForUpdate(manual: Boolean) {
        if (!manual && !_state.value.checkOnLaunch) return
        if (_state.value.updateChecking || _state.value.updateDownloading) return
        val url = _state.value.updateUrl.trim().ifBlank { prefs.updateUrl() }
        viewModelScope.launch {
            if (manual) {
                _state.update { it.copy(updateChecking = true, updateStatus = "正在检查更新…") }
            } else {
                _state.update { it.copy(updateChecking = true) }
            }
            val result = try {
                withContext(Dispatchers.IO) { updater.check(url) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                UpdateCheckResult.Failed(userMessage(error))
            }
            when (result) {
                is UpdateCheckResult.UpToDate -> _state.update {
                    it.copy(
                        updateChecking = false,
                        updateStatus = if (manual) "已是最新版本（${result.versionName}）" else it.updateStatus,
                    )
                }
                is UpdateCheckResult.Failed -> _state.update {
                    it.copy(
                        updateChecking = false,
                        updateStatus = if (manual) result.message else it.updateStatus,
                    )
                }
                is UpdateCheckResult.Available -> {
                    val quiet = !manual && result.info.versionCode > 0 &&
                        result.info.versionCode == prefs.dismissedCode()
                    _state.update {
                        it.copy(
                            updateChecking = false,
                            updateOffer = if (quiet) it.updateOffer else result.info,
                            updateStatus = if (manual && quiet) "" else it.updateStatus,
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdate() {
        val code = _state.value.updateOffer?.versionCode ?: 0
        if (code > 0) prefs.setDismissed(code)
        _state.update { it.copy(updateOffer = null) }
    }

    fun downloadUpdate() {
        val offer = _state.value.updateOffer ?: return
        if (_state.value.updateDownloading) return
        viewModelScope.launch {
            _state.update { it.copy(updateDownloading = true, updateProgress = null) }
            try {
                val file = withContext(Dispatchers.IO) {
                    updater.download(offer.downloadUrl) { fraction ->
                        _state.update { it.copy(updateProgress = fraction) }
                    }
                }
                _state.update { it.copy(updateDownloading = false, updateProgress = 1f) }
                _installRequests.emit(file.absolutePath)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        updateDownloading = false,
                        updateProgress = null,
                        updateStatus = userMessage(error),
                    )
                }
            }
        }
    }

    /** Removes [entries] from the in-app history only; saved videos stay in the gallery. */
    fun deleteHistory(entries: List<HistoryEntry>) {
        removeFromHistory(entries, if (entries.size == 1) "已删除 1 条记录" else "已删除 ${entries.size} 条记录")
    }

    fun clearHistory() {
        val all = historyStore.load()
        removeFromHistory(all, "已清空 ${all.size} 条记录")
    }

    /** Snackbar "撤销": brings back the batch [id] if it is still the latest delete. */
    fun undoDelete(id: Long) {
        val batch = lastDeleted?.takeIf { it.id == id } ?: return
        lastDeleted = null
        historyStore.restore(batch.snapshot, batch.removed)
        _state.update { it.copy(history = historyStore.load(), historyUndo = null) }
    }

    /** The snackbar for [id] went away without "撤销"; the delete is final. */
    fun undoDismissed(id: Long) {
        if (lastDeleted?.id == id) lastDeleted = null
        _state.update { if (it.historyUndo?.id == id) it.copy(historyUndo = null) else it }
    }

    private fun removeFromHistory(entries: List<HistoryEntry>, message: String) {
        if (entries.isEmpty()) return
        val snapshot = historyStore.load()
        val wanted = entries.toSet()
        val removed = snapshot.filter { it in wanted }
        if (removed.isEmpty()) return
        historyStore.remove(removed)
        val batch = DeletedBatch(++nextUndoId, snapshot, removed)
        lastDeleted = batch
        _state.update { current ->
            // The success card plays history[0]; if that entry is gone, retire the card.
            val latestGone = current.history.firstOrNull()?.let { it in wanted } == true
            val retire = latestGone && current.phase == Phase.Success
            current.copy(
                history = historyStore.load(),
                historyUndo = HistoryUndo(batch.id, message),
                phase = if (retire) Phase.Idle else current.phase,
                status = if (retire) "" else current.status,
            )
        }
    }

    private fun setWorking(status: String) {
        _state.update { it.copy(phase = Phase.Working, status = status, progress = null) }
        noteHistoryStatus(status)
    }

    private fun noteHistoryStatus(status: String) {
        val id = updatingId ?: return
        if (updatedOnce) return
        historyStore.update(id) { it.copy(message = status, success = false) }
        _state.update { it.copy(history = historyStore.load()) }
    }

    private fun restoreUpdatingRow() {
        val id = updatingId ?: return
        val prior = updatingPriorMessage
        updatingId = null
        updatingPriorMessage = null
        updatedOnce = false
        if (id.isBlank() || prior == null) return
        historyStore.update(id) { it.copy(message = prior, success = false) }
        _state.update { it.copy(history = historyStore.load()) }
    }

    private fun record(
        success: Boolean,
        awemeId: String,
        title: String,
        author: String,
        message: String,
        uri: String?,
        platform: String = "抖音",
        mediaType: String = MEDIA_VIDEO,
        itemCount: Int = 1,
        contentUris: List<String> = emptyList(),
        thumbnailUri: String? = null,
    ): HistoryEntry {
        val sourceUrl = runCatching { ShareTextParser.extract(lastText).url }.getOrNull().orEmpty()
        val replacing = updatingId
        if (replacing != null && !updatedOnce) {
            updatedOnce = true
            val updated = historyStore.update(replacing) { old ->
                old.copy(
                    awemeId = awemeId.ifBlank { old.awemeId },
                    title = if (success && title.isNotBlank()) title else old.title.ifBlank { title },
                    author = if (author.isNotBlank()) author else old.author,
                    success = success,
                    message = message,
                    contentUri = if (success) uri else null,
                    platform = platform.ifBlank { old.platform },
                    sourceUrl = old.sourceUrl.ifBlank { sourceUrl },
                    mediaType = if (success) mediaType else old.mediaType,
                    itemCount = if (success) itemCount else old.itemCount,
                    contentUris = if (success) contentUris else emptyList(),
                    thumbnailUri = if (success) thumbnailUri else old.thumbnailUri,
                )
            }
            if (updated != null) return updated
        }
        if (replacing != null && !success) {
            return HistoryEntry(awemeId, title, author, 0L, false, message, null, platform, sourceUrl)
        }
        val entry = HistoryEntry(
            awemeId = awemeId,
            title = title.ifBlank { if (platform == "X") "X 视频" else "抖音视频" },
            author = author,
            savedAt = System.currentTimeMillis(),
            success = success,
            message = message,
            contentUri = uri,
            platform = platform,
            sourceUrl = sourceUrl,
            id = newHistoryId(),
            mediaType = mediaType,
            itemCount = itemCount,
            contentUris = contentUris,
            thumbnailUri = thumbnailUri,
        )
        historyStore.add(entry)
        return entry
    }

    private fun newHistoryId(): String = "${System.currentTimeMillis().toString(36)}-${System.nanoTime().toString(36)}"

    companion object {
        private const val TAG = "DouyinSave"
        private const val FALLBACK_PAGE_TIMEOUT_MS = 12_000L
    }
}

internal fun userMessage(error: Throwable, x: Boolean = false): String = when (error) {
    is ParseException -> error.message ?: "解析失败"
    is UnknownHostException -> if (x) "没有网络，或手机解析不了 X 的域名。" else "没有网络，或手机解析不了抖音域名。"
    is SocketTimeoutException -> if (x) "连接 X 超时，请重试。" else "连接抖音超时，请重试。"
    is SSLException -> if (x) "和 X 的安全连接失败，请检查网络。" else "和抖音的安全连接失败，请检查网络。"
    is StorageWriteException -> storageMessage(error)
    is IOException -> "网络中断，请重试。"
    else -> "下载失败：${error.message ?: error.javaClass.simpleName}"
}

private fun storageMessage(error: StorageWriteException): String {
    val text = generateSequence<Throwable>(error) { it.cause }.mapNotNull { it.message }.joinToString(" ")
    return if ("ENOSPC" in text || "No space left" in text) {
        "手机存储空间不足，清理一些空间后再试。"
    } else {
        "写入相册失败，请重试。"
    }
}

private fun imageDetail(image: DouyinImage): String {
    val width = image.width
    val height = image.height
    return if (width != null && height != null) "$width × $height" else "图片"
}

private fun choiceDetail(video: XVideo): String {
    val duration = video.durationMs?.let(::formatDuration)
    return when {
        video.kind == "gif" && duration != null -> "动图 · $duration"
        video.kind == "gif" -> "动图"
        duration != null -> duration
        else -> "视频"
    }
}

private fun formatDuration(ms: Long): String {
    val seconds = (ms / 1000).toInt()
    val minutes = seconds / 60
    val rest = seconds % 60
    return if (minutes > 0) "$minutes 分 $rest 秒" else "$rest 秒"
}

private fun xTitle(post: XPost, video: XVideo): String {
    val headline = post.text.lineSequence().firstOrNull().orEmpty()
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(40)
        .trim()
    val base = when {
        headline.isNotEmpty() -> headline
        video.kind == "gif" -> "X 动图"
        else -> "X 视频"
    }
    return if (post.videos.size > 1) "$base（第 ${video.index} 个）" else base
}
