package com.rahul.vidhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rahul.vidhub.data.Prefs
import com.rahul.vidhub.player.PlayerActivity
import com.rahul.vidhub.ui.LibraryScreen
import com.rahul.vidhub.ui.LibraryViewModel
import com.rahul.vidhub.ui.UiSettings
import com.rahul.vidhub.ui.VidHubTheme

class MainActivity : ComponentActivity() {
    private val settings by lazy { UiSettings(Prefs(this)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: LibraryViewModel = viewModel()
            VidHubTheme(settings = settings) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LibraryScreen(
                        vm = vm,
                        settings = settings,
                        onPlay = { item, fromStart ->
                            // The visible (sorted, filtered) list becomes the play queue.
                            val list = vm.items.value
                            val i = list.indexOfFirst { it.key == item.key }
                            val (queue, at) = if (i >= 0) list to i else listOf(item) to 0
                            startActivity(PlayerActivity.libraryIntent(this, queue, at, fromStart))
                        },
                        onPlayLink = { url -> startActivity(PlayerActivity.linkIntent(this, url)) },
                        onSearch = { q -> startActivity(PlayerActivity.searchIntent(this, q)) }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The player can change look-and-feel settings; pick them up when coming back.
        settings.reload()
    }
}
