package com.rahul.vidhub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rahul.vidhub.player.PlayerActivity
import com.rahul.vidhub.ui.LibraryScreen
import com.rahul.vidhub.ui.LibraryViewModel
import com.rahul.vidhub.ui.VidHubTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: LibraryViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val amoled by vm.amoled.collectAsStateWithLifecycle()
            VidHubTheme(themeMode = themeMode, amoled = amoled) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LibraryScreen(
                        vm = vm,
                        onPlay = { item -> startActivity(PlayerActivity.videoIntent(this, item)) },
                        onPlayLink = { url -> startActivity(PlayerActivity.linkIntent(this, url)) }
                    )
                }
            }
        }
    }
}
