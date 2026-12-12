package com.yiner.videodownloader.parser

/**
 * 用户在设置里选的抖音下载清晰度。
 *
 * 抖音的 `ratio=default` 不是「最小档」，而是原始上传文件，常常比 1080p 大几倍到几十倍
 * （2026-12-12 实测 6 个视频：9 秒的片子 1080p 1.9 MB、720p 1.4 MB，default 却是 34 MB）。
 * 所以选档只认地址里的 ratio 标签，不再按体积挑「最大」；只有「最小档」按真实体积挑最小。
 *
 * 规则（每一档都只在前面的候选一个都没有时，才往后面退）：
 * - 1080p：ratio=1080p → ratio=720p → 来路不明的地址 → 原始文件（default）
 * - 720p：ratio=720p → ratio=1080p → 来路不明的地址 → 原始文件（default）
 * - 最小档：所有探测成功的候选里，真实体积最小的那个（包括 default，因为它有时更小）
 * 原始文件永远只当最后的退路，不会抢走 1080p 或 720p。
 */
enum class VideoQuality(val key: String) {
    P1080("1080p"),
    P720("720p"),
    SMALLEST("smallest"),
    ;

    /** 从探测成功的候选里挑一个，没有候选返回 null。 */
    fun <T> choose(items: List<T>, url: (T) -> String, size: (T) -> Long): T? {
        if (items.isEmpty()) return null
        if (this == SMALLEST) return items.minByOrNull(size)
        for (tier in preference()) {
            val tierItems = items.filter { tierOf(url(it)) == tier }
            if (tierItems.isEmpty()) continue
            // 同一档里有多个（例如页面自带的地址）：来路不明的沿用原来的「取最大」（X 视频靠这条），
            // 有明确 ratio 的取最小，永远不去挑更大的原始文件。
            return if (tier == Tier.UNKNOWN) tierItems.maxByOrNull(size) else tierItems.minByOrNull(size)
        }
        return null
    }

    private fun preference(): List<Tier> = when (this) {
        P1080 -> listOf(Tier.P1080, Tier.P720, Tier.UNKNOWN, Tier.RAW)
        else -> listOf(Tier.P720, Tier.P1080, Tier.UNKNOWN, Tier.RAW)
    }

    private enum class Tier { P1080, P720, RAW, UNKNOWN }

    private fun tierOf(url: String): Tier = when {
        "ratio=1080p" in url -> Tier.P1080
        "ratio=720p" in url -> Tier.P720
        "ratio=default" in url -> Tier.RAW
        else -> Tier.UNKNOWN
    }

    companion object {
        val Default = P720

        fun fromKey(key: String?): VideoQuality = entries.firstOrNull { it.key == key } ?: Default
    }
}
