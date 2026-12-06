package com.yiner.videodownloader

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.longbridge.nsh.NshPackage
import com.longbridge.nsh.NshTrust
import com.longbridge.nsh.NshView
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * 全屏 NshView。界面、解析和更新检查在 TSX 里；Kotlin 只提供下载、相册、分享和安装。
 * 若本机有一份用内置公钥验得过的 .nshpkg，就运行它，否则运行 APK 里的 bundle。
 */
class MainActivity : ComponentActivity() {
    private lateinit var nsh: NshView
    private var trust: NshTrust? = null
    private var opened: NshPackage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)
        nsh = NshView(this)
        nsh.setErrorListener { message -> Log.e(TAG, message) }
        nsh.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setContentView(nsh)
        NshHost(this, nsh, lifecycleScope, AppUpdater(this, OkHttpClient())).attach()
        nsh.setParams(
            mapOf(
                "sharedText" to (intent.getStringExtra(Intent.EXTRA_TEXT) ?: ""),
                "updateUrl" to BuildConfig.UPDATE_URL,
                "applicationId" to packageName,
            ),
        )
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!nsh.handleBack()) {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            },
        )
        lifecycleScope.launch {
            val pkg = withContext(Dispatchers.IO) { openSignedPackage() }
            if (pkg != null) {
                opened = pkg
                nsh.runPackage(pkg)
            } else if (!nsh.loadAssetBundle("nsh")) {
                Log.e(TAG, "bundled nsh assets missing")
            }
        }
    }

    /**
     * 公钥在构建时从一次性的 root.pub 复制进 assets/nsh-trust/root.pub，再打进 APK。
     * 包本身不在 APK 里：放到应用外部文件目录的 spike.nshpkg，或用 intent extra nshpkg 指向本地文件。
     * 验签失败、公钥缺失或文件不存在时，回退到 assets/nsh。
     */
    private fun openSignedPackage(): NshPackage? {
        val root = runCatching {
            assets.open("nsh-trust/root.pub").bufferedReader().use { it.readText().trim() }
        }.getOrNull()
        if (root.isNullOrBlank()) {
            Log.w(TAG, "no pinned nsh root, using the bundled assets")
            return null
        }
        val store = NshTrust(File(filesDir, "nsh-trust"))
        trust = store
        if (!store.addRoot(root)) {
            Log.e(TAG, "pinned nsh root was rejected")
            return null
        }
        val candidates = listOfNotNull(
            intent.getStringExtra(EXTRA_PACKAGE)?.let(::File),
            getExternalFilesDir(null)?.let { File(it, "spike.nshpkg") },
        )
        for (file in candidates) {
            if (!file.isFile) continue
            try {
                Log.i(TAG, "opening signed package ${file.absolutePath}")
                return store.openPackage(file)
            } catch (error: NshPackage.RefusedException) {
                Log.w(TAG, "signed package refused: ${error.message}")
            } catch (error: Exception) {
                Log.w(TAG, "signed package failed: ${error.message}")
            }
        }
        return null
    }

    override fun onDestroy() {
        if (::nsh.isInitialized) nsh.destroy()
        opened?.close()
        trust?.close()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "NshSpike"
        const val EXTRA_PACKAGE = "nshpkg"
    }
}
