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
import androidx.media3.common.util.UnstableApi
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.data.VideoItem
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.VidHubTheme
import com.rahul.vidhub.ui.displayNameFor

/**
 * Full-screen player. It wraps its content in the same [VidHubTheme] as the library,
 * reading the same saved settings, so both screens always look alike.
 */
@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (uri == null) {
            finish()
            return
        }
        val name = intent.getStringExtra(EXTRA_TITLE) ?: displayNameFor(this, uri)
        val fromStart = intent.getBooleanExtra(EXTRA_FROM_START, false)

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
                    uri = uri,
                    fileName = name,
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

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_FROM_START = "from_start"

        /** Play a video from the device library. */
        fun videoIntent(context: Context, item: VideoItem, fromStart: Boolean = false): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                data = item.uri
                putExtra(EXTRA_TITLE, item.fileName)
                putExtra(EXTRA_FROM_START, fromStart)
            }

        /** Play a pasted http(s) link: direct file, HLS or DASH. */
        fun linkIntent(context: Context, url: String): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                data = Uri.parse(url)
            }
    }
}
