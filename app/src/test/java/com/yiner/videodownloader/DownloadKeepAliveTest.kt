package com.yiner.videodownloader

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadKeepAliveTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        DownloadKeepAlive.resetForTest()
        app = RuntimeEnvironment.getApplication()
    }

    @After
    fun tearDown() = DownloadKeepAlive.resetForTest()

    private fun lock() = org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock()

    @Test
    fun beginStartsTheForegroundServiceAndHoldsAWakeLockEndReleasesBoth() {
        DownloadKeepAlive.begin(app)
        val started = shadowOf(app).nextStartedService
        assertEquals(DownloadService::class.java.name, started.component?.className)
        assertNotNull(lock())
        assertTrue(lock().isHeld)

        DownloadKeepAlive.end(app)
        assertFalse(lock().isHeld)
        assertEquals(DownloadService::class.java.name, shadowOf(app).nextStoppedService.component?.className)
        assertEquals(0, DownloadKeepAlive.activeCount())
    }

    @Test
    fun overlappingDownloadsKeepItAliveUntilTheLastOneEnds() {
        DownloadKeepAlive.begin(app)
        DownloadKeepAlive.begin(app)
        DownloadKeepAlive.end(app)
        assertTrue(lock().isHeld)
        assertNull(shadowOf(app).nextStoppedService)
        DownloadKeepAlive.end(app)
        assertFalse(lock().isHeld)
        assertNotNull(shadowOf(app).nextStoppedService)
    }

    @Test
    fun anUnbalancedEndDoesNothing() {
        DownloadKeepAlive.end(app)
        assertEquals(0, DownloadKeepAlive.activeCount())
        assertNull(shadowOf(app).nextStoppedService)
    }

    @Test
    fun aRefusedForegroundStartDoesNotCrashAndTheWakeLockIsStillReleased() {
        val refusing = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun startForegroundService(service: Intent?) =
                throw IllegalStateException("startForegroundService() not allowed due to mAllowStartForeground false")
        }
        DownloadKeepAlive.begin(refusing)
        assertTrue(lock().isHeld)
        DownloadKeepAlive.end(refusing)
        assertFalse(lock().isHeld)
    }

    @Test
    fun aSecurityExceptionOnStartIsAlsoSwallowed() {
        val denied = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun startForegroundService(service: Intent?) = throw SecurityException("denied")
        }
        DownloadKeepAlive.begin(denied)
        assertTrue(lock().isHeld)
        DownloadKeepAlive.end(denied)
        assertFalse(lock().isHeld)
    }

    @Test
    fun theServiceGoesForegroundWithAnOngoingProgressNotification() {
        val controller = Robolectric.buildService(DownloadService::class.java).create().startCommand(0, 1)
        val service = controller.get()
        val shadow = shadowOf(service)
        val notification = shadow.lastForegroundNotification
        assertNotNull(notification)
        assertTrue(notification.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notification.flags and android.app.Notification.FLAG_FOREGROUND_SERVICE != 0)
        // 进度更新走 DownloadKeepAlive.update，不会因为没有通知权限而抛异常。
        DownloadKeepAlive.update("正在下载 37%", 37)
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val shown = shadowOf(manager).allNotifications.last()
        assertEquals("正在下载 37%", shown.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString())
        assertEquals(37, shown.extras.getInt(android.app.Notification.EXTRA_PROGRESS))
        controller.destroy()
        // 服务销毁后再更新进度是空操作。
        DownloadKeepAlive.update("x", 1)
    }
}
