package net.pujakarya.dmgdashboard

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.pujakarya.dmgdashboard.ui.AppRoot
import net.pujakarya.dmgdashboard.ui.LocalLang
import net.pujakarya.dmgdashboard.ui.theme.DmgTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always light, so the status bar icons stay dark even when the phone is in dark mode.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            val windowSize = calculateWindowSizeClass(this)
            val state by vm.state.collectAsStateWithLifecycle()
            DmgTheme {
                CompositionLocalProvider(LocalLang provides state.lang) {
                    // Folded cover screen = Compact; unfolded inner screen = Medium/Expanded -> two panes.
                    AppRoot(vm, state, expanded = windowSize.widthSizeClass != WindowWidthSizeClass.Compact)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }
}
