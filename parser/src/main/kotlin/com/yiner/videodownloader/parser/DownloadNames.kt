package com.yiner.videodownloader.parser

object DownloadNames {
    fun fileName(title: String, awemeId: String): String {
        val base = named(sanitize(title), awemeId)
        return "$base.mp4"
    }

    /**
     * 抖音图文的文件名。只有一张图时是「标题_作品ID.jpg」；多张时追加补零序号
     * 「标题_作品ID_01.jpg」，位数至少两位、不少于总张数的位数，相册里能按顺序排好。
     * [index] 是这条图文里的序号（从 1 开始），不是本次勾选的顺序。
     * [extension] 来自实际下载内容的文件头，不写死。
     */
    fun douyinImageFileName(
        title: String,
        awemeId: String,
        index: Int,
        imageCount: Int,
        extension: String,
    ): String {
        val base = named(sanitize(title), awemeId)
        val ext = extension.trim().trimStart('.').lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' }
            .ifEmpty { "jpg" }
        if (imageCount <= 1) return "$base.$ext"
        val width = maxOf(2, imageCount.toString().length)
        return "${base}_${index.toString().padStart(width, '0')}.$ext"
    }

    /**
     * X 的文件名是「作者_帖子ID.mp4」。
     * 一条帖子里有多个视频时，第 1 个不加序号，从第 2 个起追加 `_2`、`_3`。
     * [index] 是这条帖子里的序号（从 1 开始），不是本次勾选的顺序。
     */
    fun xFileName(author: String, statusId: String, index: Int, videoCount: Int): String {
        val base = named(sanitize(author), statusId)
        val name = if (videoCount > 1 && index > 1) "${base}_$index" else base
        return "$name.mp4"
    }

    private fun named(clean: String, id: String): String = if (clean.isEmpty()) id else "${clean}_$id"

    private fun sanitize(value: String): String = value
        .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .take(40)
        .trim()
}
