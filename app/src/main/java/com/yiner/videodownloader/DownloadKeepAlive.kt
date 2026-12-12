package com.yiner.videodownloader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * 下载期间的保活：前台服务（常驻通知里显示进度）加一把 PARTIAL_WAKE_LOCK，
 * 防止息屏或切到后台后系统把网络掐掉、把进程冻住。
 *
 * - 每个下载任务恰好调一次 [begin] 和一次 [end]（在 try / finally 里），重叠的任务按计数处理，
 *   最后一个结束时才停服务、放锁。
 * - 前台服务只是保活：启动被系统拒绝（后台启动限制、没有权限等）时只记一条日志，下载照常进行，绝不崩溃。
 * - Android 13+ 没授予通知权限时，前台服务照样能跑，只是通知栏里看不到。
 * - 日志里不写链接、令牌或响应内容。
 */
internal object DownloadKeepAlive {
    private const val TAG = "DouyinSave"
    internal const val WAKE_LOCK_TIMEOUT_MS = 30 * 60 * 1000L

    private var active = 0
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var service: DownloadService? = null

    internal fun attach(running: DownloadService?) {
        service = running
    }

    fun activeCount(): Int = active

    fun begin(context: Context) {
        active++
        if (active != 1) return
        val app = context.applicationContext ?: context
        acquireWakeLock(app)
        try {
            ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        } catch (error: Exception) {
            // ForegroundServiceStartNotAllowedException、SecurityException 等：保活失败不影响下载本身。
            Log.w(TAG, "keep-alive service not started: ${error.javaClass.simpleName}")
        }
    }

    fun end(context: Context) {
        if (active == 0) return
        active--
        if (active != 0) return
        val app = context.applicationContext ?: context
        try {
            app.stopService(Intent(app, DownloadService::class.java))
        } catch (error: Exception) {
            Log.w(TAG, "keep-alive service not stopped: ${error.javaClass.simpleName}")
        }
        releaseWakeLock()
    }

    /** 常驻通知上的进度。[percent] 为 null 时显示不确定进度。 */
    fun update(status: String, percent: Int?) {
        service?.showProgress(status, percent)
    }

    private fun acquireWakeLock(context: Context) {
        try {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val lock = wakeLock ?: power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "videodownloader:download")
                .also {
                    it.setReferenceCounted(false)
                    wakeLock = it
                }
            // 带超时，万一哪里漏了 end()，30 分钟后系统也会自己放掉。
            lock.acquire(WAKE_LOCK_TIMEOUT_MS)
        } catch (error: Exception) {
            Log.w(TAG, "wake lock not acquired: ${error.javaClass.simpleName}")
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.takeIf { it.isHeld }?.release()
        } catch (error: Exception) {
            Log.w(TAG, "wake lock not released: ${error.javaClass.simpleName}")
        }
    }

    internal fun resetForTest() {
        active = 0
        wakeLock = null
        service = null
    }
}

/** 只负责「前台服务 + 通知」；下载本身仍然在 ViewModel 里跑。 */
internal class DownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            ensureChannel()
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification("正在下载…", null),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
            )
            DownloadKeepAlive.attach(this)
        } catch (error: Exception) {
            // 没有通知权限也不会走到这里；这里是系统明确拒绝前台服务的情况。
            Log.w(TAG, "startForeground refused: ${error.javaClass.simpleName}")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    /** Android 15 对 dataSync 前台服务有时长上限，到点系统会回调这里，必须马上停掉。 */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        DownloadKeepAlive.attach(null)
        super.onDestroy()
    }

    fun showProgress(status: String, percent: Int?) {
        try {
            getSystemService(NotificationManager::class.java)
                ?.notify(NOTIFICATION_ID, buildNotification(status, percent))
        } catch (error: Exception) {
            Log.w(TAG, "notification not updated: ${error.javaClass.simpleName}")
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "下载进度", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
    }

    private fun buildNotification(status: String, percent: Int?): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("视频下载")
            .setContentText(status)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { if (percent != null) setProgress(100, percent.coerceIn(0, 100), false) else setProgress(0, 0, true) }
            .build()
    }

    private companion object {
        const val TAG = "DouyinSave"
        const val CHANNEL_ID = "download_progress"
        const val NOTIFICATION_ID = 1001
    }
}
