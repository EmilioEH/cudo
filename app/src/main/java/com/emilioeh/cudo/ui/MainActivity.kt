package com.emilioeh.cudo.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.emilioeh.cudo.data.BoardStore
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = BoardStore(File(filesDir, "boards"))
        // The logo opening: the long one after installing or updating, the short one on later cold
        // starts, nothing when coming back to Cudo while it runs. The boards load behind it.
        val opening = LogoOpening.choose(this, coldStart = savedInstanceState == null)
        setContent {
            CudoTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    CudoApp(store)
                    var playing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(opening) }
                    val again = LogoOpening.replay
                    androidx.compose.runtime.LaunchedEffect(again) { if (again != null) playing = again }
                    androidx.compose.runtime.key(playing, again) {
                        LogoOpeningOverlay(playing) {
                            playing = null
                            LogoOpening.replay = null
                        }
                    }
                }
            }
        }
    }
}
