package com.yiner.videodownloader.parser

import kotlin.math.abs

/**
 * 用户在设置里选的抖音下载清晰度。[level] 越大越清楚：
 * 1080p = 3，720p = 2，最小档（ratio=default）= 1，其余来路不明的地址 = 0。
 */
enum class VideoQuality(val key: String, val level: Int) {
    P1080("1080p", 3),
    P720("720p", 2),
    SMALLEST("smallest", 1),
    ;

    /**
     * 从探测成功的候选里挑一个。1080p 保持原来的行为：取体积最大的。
     * 其他两档先找同档，没有就挑最近的一档；离得一样近时取更清楚的。
     * 只有来路不明（level 0）的地址时，按体积取最大。
     */
    fun <T> choose(items: List<T>, url: (T) -> String, size: (T) -> Long): T? {
        if (items.isEmpty()) return null
        if (this == P1080) return items.maxByOrNull(size)
        val leveled = items.filter { levelOf(url(it)) > 0 }
        if (leveled.isEmpty()) return items.maxByOrNull(size)
        return leveled.minWithOrNull(
            compareBy<T>({ abs(levelOf(url(it)) - level) }, { -levelOf(url(it)) }, { size(it) }),
        )
    }

    companion object {
        val Default = P1080

        fun fromKey(key: String?): VideoQuality = entries.firstOrNull { it.key == key } ?: Default

        fun levelOf(url: String): Int = when {
            "ratio=1080p" in url -> P1080.level
            "ratio=720p" in url -> P720.level
            "ratio=default" in url -> SMALLEST.level
            else -> 0
        }
    }
}
