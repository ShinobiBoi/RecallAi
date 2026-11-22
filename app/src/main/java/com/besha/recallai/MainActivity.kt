package com.besha.recallai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.ui.MainViewModel
import com.besha.recallai.ui.RecallRoot
import com.besha.recallai.ui.theme.RecallTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash is plain brand indigo and leaves on the first frame,
        // which is the Compose SplashScreen on the same colour.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RecallTheme {
                val rootState by viewModel.rootState.collectAsStateWithLifecycle()
                RecallRoot(rootState = rootState)
            }
        }
    }
}
