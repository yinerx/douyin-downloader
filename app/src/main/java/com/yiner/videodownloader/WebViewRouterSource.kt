package com.yiner.videodownloader

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.yiner.videodownloader.parser.DouyinRequest
import com.yiner.videodownloader.parser.ParseException
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

internal interface RouterJsonSource {
    suspend fun load(pageUrl: String, awemeId: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): String

    companion object {
        const val DEFAULT_TIMEOUT_MS = 20_000L
    }
}

/**
 * 分享页的首屏 HTML 已经不再带 videoInfoRes。手机 WebView 执行页面自己的脚本后，
 * window._ROUTER_DATA 里才会出现作品数据。这里只等数据出现，不解释字段：
 * 视频看 play_addr；纯图文没有 play_addr，看目标作品上非空的 images。
 */
internal class WebViewRouterSource(private val webView: WebView) : RouterJsonSource {
    private val main = Handler(Looper.getMainLooper())

    override suspend fun load(pageUrl: String, awemeId: String, timeoutMs: Long): String = suspendCancellableCoroutine { cont ->
        val finished = AtomicBoolean(false)
        fun finishSuccess(json: String) {
            if (finished.compareAndSet(false, true) && cont.isActive) cont.resume(json)
        }
        fun finishError(error: Throwable) {
            if (finished.compareAndSet(false, true) && cont.isActive) cont.resumeWithException(error)
        }
        cont.invokeOnCancellation {
            main.post {
                runCatching { webView.stopLoading() }
            }
        }
        main.post {
            try {
                webView.stopLoading()
                webView.settings.javaScriptEnabled = true
                webView.settings.domStorageEnabled = true
                webView.settings.useWideViewPort = true
                webView.settings.loadWithOverviewMode = true
                webView.settings.userAgentString = DouyinRequest.USER_AGENT
                webView.settings.mediaPlaybackRequiresUserGesture = true
                // 只要页面脚本里的作品数据，图片不用下，省掉首屏的大头流量。
                webView.settings.blockNetworkImage = true
                webView.setInitialScale(100)
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
                webView.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        val scheme = request.url.scheme.orEmpty()
                        if (scheme != "http" && scheme != "https") return true
                        val host = request.url.host.orEmpty()
                        val allowed = host.endsWith("douyin.com") ||
                            host.endsWith("iesdouyin.com") ||
                            host.endsWith("douyinvod.com") ||
                            host.endsWith("bytecdn.com") ||
                            host.endsWith("snssdk.com")
                        if (!allowed) {
                            Log.w(TAG, "blocked ${request.url}")
                            return true
                        }
                        return false
                    }
                }
                val started = SystemClock.elapsedRealtime()
                val script = routerReadyScript(awemeId)
                fun poll() {
                    if (finished.get() || !cont.isActive) return
                    if (SystemClock.elapsedRealtime() - started > timeoutMs) {
                        finishError(
                            ParseException("解析超时。页面没有返回作品数据，作品可能已删除、设为私密，或抖音改了页面。"),
                        )
                        return
                    }
                    webView.evaluateJavascript(script) { raw ->
                        val json = decodeJsString(raw)
                        if (json.isNotEmpty()) {
                            finishSuccess(json)
                        } else {
                            main.postDelayed({ poll() }, 150)
                        }
                    }
                }
                webView.loadUrl(
                    pageUrl,
                    mapOf(
                        "User-Agent" to DouyinRequest.USER_AGENT,
                        "Referer" to DouyinRequest.REFERER,
                    ),
                )
                poll()
            } catch (error: Exception) {
                finishError(error)
            }
        }
    }

    companion object {
        const val TAG = "DouyinSave"
    }
}

/**
 * 页面数据就绪时返回整个 _ROUTER_DATA 的 JSON，否则返回空串。就绪是指包含目标作品 id，并且
 * 出现了 play_addr（视频，或带音乐 / 实况的图文），或者目标作品上有长度大于 0 的 images 数组
 * （`"images":null` 和 `"images":[]` 都不算）。
 */
internal fun routerReadyScript(awemeId: String): String {
    require(awemeId.isNotEmpty() && awemeId.all { it.isDigit() }) { "aweme id" }
    return """
        (function(){
          try {
            var root = window._ROUTER_DATA;
            if (!root) return "";
            var s = JSON.stringify(root);
            if (s.indexOf("$awemeId") < 0) return "";
            if (s.indexOf("\"play_addr\"") >= 0) return s;
            var stack = [root], seen = 0;
            while (stack.length && seen < 200000) {
              var o = stack.pop(); seen++;
              if (!o || typeof o !== "object") continue;
              if (String(o.aweme_id) === "$awemeId") {
                if (Array.isArray(o.images) && o.images.length > 0) return s;
                var info = o.image_post_info;
                if (info && Array.isArray(info.images) && info.images.length > 0) return s;
              }
              for (var k in o) {
                var v = o[k];
                if (v && typeof v === "object") stack.push(v);
              }
            }
            return "";
          } catch (e) { return ""; }
        })()
    """.trimIndent()
}

internal fun decodeJsString(raw: String?): String {
    if (raw.isNullOrBlank() || raw == "null") return ""
    return try {
        JSONArray("[$raw]").getString(0)
    } catch (_: Exception) {
        ""
    }
}
