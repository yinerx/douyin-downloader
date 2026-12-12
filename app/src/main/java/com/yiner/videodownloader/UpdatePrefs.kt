package com.yiner.videodownloader

import android.content.Context
import com.yiner.videodownloader.parser.VideoQuality

internal class UpdatePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun checkOnLaunch(): Boolean = prefs.getBoolean(KEY_CHECK, true)

    fun setCheckOnLaunch(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHECK, enabled).apply()
    }

    fun updateUrl(): String {
        val saved = prefs.getString(KEY_URL, null)
        return if (saved.isNullOrBlank()) BuildConfig.UPDATE_URL else saved
    }

    fun setUpdateUrl(url: String) {
        prefs.edit().putString(KEY_URL, url.trim()).apply()
    }

    fun videoQuality(): VideoQuality = VideoQuality.fromKey(prefs.getString(KEY_QUALITY, null))

    fun setVideoQuality(quality: VideoQuality) {
        prefs.edit().putString(KEY_QUALITY, quality.key).apply()
    }

    fun dismissedCode(): Int = prefs.getInt(KEY_DISMISSED, 0)

    fun setDismissed(versionCode: Int) {
        prefs.edit().putInt(KEY_DISMISSED, versionCode).apply()
    }

    /** 通知权限只在第一次下载时问一次，用户拒绝后不再追问。 */
    fun askedNotifications(): Boolean = prefs.getBoolean(KEY_ASKED_NOTIFY, false)

    fun setAskedNotifications() {
        prefs.edit().putBoolean(KEY_ASKED_NOTIFY, true).apply()
    }

    private companion object {
        const val KEY_ASKED_NOTIFY = "askedNotifications"
        const val KEY_CHECK = "checkOnLaunch"
        const val KEY_URL = "url"
        const val KEY_QUALITY = "videoQuality"
        const val KEY_DISMISSED = "dismissedCode"
    }
}
