package com.emilioeh.cudo.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.emilioeh.cudo.data.BoardStore
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = BoardStore(File(filesDir, "boards"))
        setContent {
            CudoTheme {
                CudoApp(store)
            }
        }
    }
}
