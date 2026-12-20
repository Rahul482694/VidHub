package com.rahul.vidhub.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.VideoItem
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.VidHubTheme
import com.rahul.vidhub.ui.displayNameFor

/**
 * Full-screen player. It wraps its content in the same [VidHubTheme] as the library,
 * reading the same saved settings, so both screens always look alike.
 */
class PlayerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The library (or link sheet) fills PlaybackQueue; an external VIEW intent makes a one-item queue.
        val data = intent?.data
        if (data != null && intent.action == Intent.ACTION_VIEW) {
            PlaybackQueue.items = listOf(
                QueueItem(data.toString(), intent.getStringExtra(EXTRA_TITLE) ?: displayNameFor(this, data))
            )
            PlaybackQueue.startIndex = 0
            PlaybackQueue.fromStart = false
        }
        if (PlaybackQueue.items.isEmpty()) {
            finish()
            return
        }
        val queue = PlaybackQueue.items
        val startIndex = PlaybackQueue.startIndex.coerceIn(0, queue.lastIndex)
        val fromStart = PlaybackQueue.fromStart

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        hideSystemBars()

        val settings = UiSettings(Prefs(this))
        setContent {
            VidHubTheme(settings = settings) {
                PlayerScreen(
                    activity = this@PlayerActivity,
                    settings = settings,
                    initialQueue = queue,
                    startIndex = startIndex,
                    fromStart = fromStart,
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onDestroy() {
        super.onDestroy()
        PlayerState.autoPip = false
        PlayerState.inPip.value = false
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** Picture-in-picture when leaving with the home button. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= 26 && PlayerState.autoPip) enterPip()
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= 26) {
            runCatching {
                enterPictureInPictureMode(
                    android.app.PictureInPictureParams.Builder()
                        .setAspectRatio(android.util.Rational(16, 9))
                        .build()
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PlayerState.inPip.value = isInPictureInPictureMode
    }

    companion object {
        private const val EXTRA_TITLE = "title"

        /** Play videos from the device library, with the rest of the list as the queue. */
        fun libraryIntent(context: Context, items: List<VideoItem>, index: Int, fromStart: Boolean): Intent {
            PlaybackQueue.items = items.map { QueueItem(it.uri.toString(), it.fileName) }
            PlaybackQueue.startIndex = index
            PlaybackQueue.fromStart = fromStart
            return Intent(context, PlayerActivity::class.java)
        }

        /** Play a pasted link (direct file, HLS/DASH, or any site yt-dlp supports). */
        fun linkIntent(context: Context, url: String): Intent {
            PlaybackQueue.items = listOf(QueueItem(url, url))
            PlaybackQueue.startIndex = 0
            PlaybackQueue.fromStart = false
            return Intent(context, PlayerActivity::class.java)
        }

        /** Search with yt-dlp (YouTube by default) and pick a result. */
        fun searchIntent(context: Context, query: String): Intent {
            PlaybackQueue.items = listOf(QueueItem("ytsearch20:$query", query))
            PlaybackQueue.startIndex = 0
            PlaybackQueue.fromStart = false
            return Intent(context, PlayerActivity::class.java)
        }
    }
}

/** Small process-wide flags shared between the activity and the screen. */
object PlayerState {
    val inPip = androidx.compose.runtime.mutableStateOf(false)
    @Volatile var autoPip: Boolean = false
}
