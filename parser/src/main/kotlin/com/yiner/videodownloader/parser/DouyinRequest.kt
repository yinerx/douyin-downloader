package com.yiner.videodownloader.parser

/**
 * 2026-11-19 在真实分享链路上核对过的请求参数。
 * 分享页必须用手机 UA，否则会落到没有视频数据的桌面壳。
 */
object DouyinRequest {
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; 2201123C) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.6099.193 Mobile Safari/537.36"

    const val REFERER = "https://m.douyin.com/"

    fun mobileSharePage(awemeId: String): String = "https://m.douyin.com/share/video/$awemeId/"

    /** 旧的服务端渲染页。2026-11 起 videoInfoRes 为空，仍先试一次，恢复后不用改 App。 */
    fun iesSharePage(awemeId: String): String = "https://www.iesdouyin.com/share/video/$awemeId/"

    /** 图文（note / slides）的手机分享页。 */
    fun mobileNotePage(awemeId: String): String = "https://m.douyin.com/share/note/$awemeId/"

    fun iesNotePage(awemeId: String): String = "https://www.iesdouyin.com/share/note/$awemeId/"

    /**
     * WebView 依次尝试的分享页。短链跳到 note / slides 时先开图文页，否则先开视频页；
     * 另一种页面留作回退，因为抖音的短链在不同作品类型之间会互跳。
     */
    fun mobilePages(awemeId: String, preferNote: Boolean): List<String> {
        val video = mobileSharePage(awemeId)
        val note = mobileNotePage(awemeId)
        return if (preferNote) listOf(note, video) else listOf(video, note)
    }

    /** 服务端渲染页只试与链接类型一致的那一个，失败就交给 WebView。 */
    fun ssrPage(awemeId: String, preferNote: Boolean): String =
        if (preferNote) iesNotePage(awemeId) else iesSharePage(awemeId)
}
