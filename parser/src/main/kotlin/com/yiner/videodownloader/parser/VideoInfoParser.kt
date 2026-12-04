package com.yiner.videodownloader.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** 一条抖音作品解析出来的结果：要么是视频，要么是图文。 */
sealed interface ResolvedDouyinMedia {
    val awemeId: String
    val title: String
    val author: String

    /** 视频封面或图文首图，只用于界面预览。抖音的图片地址带签名，几小时后会过期。 */
    val coverUrl: String?
}

data class ResolvedVideo(
    override val awemeId: String,
    override val title: String,
    override val author: String,
    val videoUri: String,
    val downloadUrls: List<String>,
    override val coverUrl: String? = null,
) : ResolvedDouyinMedia

data class ResolvedImagePost(
    override val awemeId: String,
    override val title: String,
    override val author: String,
    override val coverUrl: String?,
    val images: List<DouyinImage>,
) : ResolvedDouyinMedia

/** 图文里的一张图。[index] 从 1 开始，[urls] 按优先顺序排好（无水印、非 webp 在前）。 */
data class DouyinImage(
    val index: Int,
    val urls: List<String>,
    val width: Int? = null,
    val height: Int? = null,
)

/**
 * 从分享页的 _ROUTER_DATA，或其中某一个作品对象，取出无水印视频地址或图文原图。
 * 不依赖固定的 loaderData 路径：只要对象上有 aweme_id，再带 images 或 video.play_addr 就能认出来。
 *
 * 图文作品常常带背景音乐，JSON 里会同时出现非空的 images 和 video.play_addr。
 * 只要 images 解析出至少一张图，就按图文处理，不能当成视频。
 */
object VideoInfoParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val videoUri = Regex("^[A-Za-z0-9]{8,}$")
    private val videoIdParam = Regex("""[?&]video_id=([A-Za-z0-9]{8,})""")

    /** 图片地址里带这些标记的是加了抖音水印的版本，不作为候选。 */
    /**
     * 抖音加水印的图片走 tplv-dy-water…、…-images-water-v2… 这类处理参数。只认带连字符/下划线的
     * water 和完整的 watermark，不用裸子串 water，免得误杀正常地址。
     */
    private val watermarkMarkers = listOf("watermark", "-water", "_water", "-wm-", "_wm_", "/wm/")

    private const val NO_DATA = "页面里没有作品数据。作品可能已删除、设为私密，或抖音改了页面结构。"

    fun parseMedia(payload: String, expectedAwemeId: String? = null): ResolvedDouyinMedia {
        val text = payload.trim()
        if (text.isEmpty()) throw ParseException(NO_DATA)
        val root = try {
            json.parseToJsonElement(text)
        } catch (_: Exception) {
            throw ParseException("作品数据不是合法的 JSON，页面结构可能已变更。")
        }
        val hits = mutableListOf<Hit>()
        collect(root, hits)
        if (hits.isEmpty()) throw ParseException(NO_DATA)
        val chosen = if (expectedAwemeId.isNullOrBlank()) {
            best(hits)
        } else {
            best(hits.filter { it.awemeId == expectedAwemeId }.ifEmpty {
                throw ParseException("页面返回的作品和链接不一致，请重试。")
            })
        }

        if (chosen.imageEntries > 0) {
            val images = chosen.images
            if (images.isEmpty()) {
                throw ParseException("这条图文里的图片都没有可用地址。作品可能已删除，或抖音改了图片字段。")
            }
            return ResolvedImagePost(
                awemeId = chosen.awemeId,
                title = chosen.title.ifBlank { "抖音图文" },
                author = chosen.author,
                coverUrl = images.first().urls.first(),
                images = images,
            )
        }

        val uri = chosen.videoUri
            ?: throw ParseException("没有找到播放地址。抖音可能改了字段，需要更新解析模块。")
        return ResolvedVideo(
            awemeId = chosen.awemeId,
            title = chosen.title.ifBlank { "抖音视频" },
            author = chosen.author,
            videoUri = uri,
            downloadUrls = NoWatermarkUrls.candidates(uri, chosen.watermarkedUrl),
            coverUrl = chosen.coverUrl,
        )
    }

    /** 同一个 aweme_id 可能出现多次（例如 statistics 里），取信息最全的那一个。 */
    private fun best(hits: List<Hit>): Hit =
        hits.firstOrNull { it.images.isNotEmpty() }
            ?: hits.firstOrNull { it.videoUri != null }
            ?: hits.firstOrNull { it.imageEntries > 0 }
            ?: hits.first()

    private fun collect(element: JsonElement, hits: MutableList<Hit>) {
        when (element) {
            is JsonObject -> {
                consider(element)?.let(hits::add)
                element.values.forEach { collect(it, hits) }
            }
            is JsonArray -> element.forEach { collect(it, hits) }
            else -> Unit
        }
    }

    private fun consider(obj: JsonObject): Hit? {
        val awemeId = obj.text("aweme_id") ?: return null
        val video = obj["video"] as? JsonObject
        val play = video?.get("play_addr") as? JsonObject
        val urls = play?.urlList().orEmpty()
        val uri = play?.text("uri")?.takeIf { videoUri.matches(it) }
            ?: urls.firstNotNullOfOrNull(::videoIdOf)
        val author = (obj["author"] as? JsonObject)?.text("nickname").orEmpty()
        val rawImages = imageArray(obj)
        val images = rawImages.mapIndexedNotNull { position, item ->
            (item as? JsonObject)?.let { image(it, position + 1) }
        }
        val cover = video?.let { v ->
            listOf("origin_cover", "cover", "dynamic_cover").firstNotNullOfOrNull { key ->
                (v[key] as? JsonObject)?.urlList()?.firstOrNull { it.startsWith("https://") }
            }
        }
        return Hit(
            awemeId = awemeId,
            title = obj.text("desc").orEmpty().trim(),
            author = author.trim(),
            videoUri = uri,
            watermarkedUrl = urls.firstOrNull { it.startsWith("https://") },
            coverUrl = cover,
            imageEntries = rawImages.size,
            images = images,
        )
    }

    /** 图文在 images；部分页面只给 image_post_info.images[].display_image。 */
    private fun imageArray(obj: JsonObject): List<JsonElement> {
        (obj["images"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { return it }
        val postInfo = obj["image_post_info"] as? JsonObject ?: return emptyList()
        val nested = postInfo["images"] as? JsonArray ?: return emptyList()
        return nested.map { item ->
            val display = (item as? JsonObject)?.get("display_image") as? JsonObject
            display ?: item
        }
    }

    private fun image(obj: JsonObject, index: Int): DouyinImage? {
        // 应用禁止明文 HTTP（usesCleartextTraffic=false）：http:// 升级成 https://，抖音图床两种都支持。
        val candidates = (obj.urlList() + obj.urlList("download_url_list"))
            .mapNotNull(::secureUrl)
            .filterNot(::isWatermarked)
            .distinct()
        if (candidates.isEmpty()) return null
        // sortedBy is stable: within the same format the page's own order is kept.
        val ordered = candidates.sortedBy(::formatRank)
        return DouyinImage(
            index = index,
            urls = ordered,
            width = obj.int("width"),
            height = obj.int("height"),
        )
    }

    private fun secureUrl(url: String): String? = when {
        url.startsWith("https://") -> url
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> null
    }

    private fun isWatermarked(url: String): Boolean {
        val lower = url.substringBefore('?').lowercase()
        return watermarkMarkers.any { it in lower }
    }

    /** jpeg / png 通用性最好；webp 留作兜底；heic / avif 在旧系统上打不开，排最后。 */
    internal fun formatRank(url: String): Int {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".jpeg") || path.endsWith(".jpg") || path.endsWith(".png") -> 0
            path.endsWith(".webp") -> 2
            path.endsWith(".heic") || path.endsWith(".heif") || path.endsWith(".avif") -> 3
            else -> 1
        }
    }

    private fun videoIdOf(url: String): String? = videoIdParam.find(url)?.groupValues?.get(1)

    private fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }

    private fun JsonObject.urlList(key: String = "url_list"): List<String> {
        val array = this[key] as? JsonArray ?: return emptyList()
        return array.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }

    private data class Hit(
        val awemeId: String,
        val title: String,
        val author: String,
        val videoUri: String?,
        val watermarkedUrl: String?,
        val coverUrl: String?,
        /** images 数组的长度，包括没有可用地址的元素。 */
        val imageEntries: Int,
        val images: List<DouyinImage>,
    )
}
