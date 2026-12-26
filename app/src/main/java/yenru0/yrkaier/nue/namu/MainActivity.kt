package yenru0.yrkaier.nue.namu

import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import yenru0.yrkaier.nue.namu.data.NightMode
import yenru0.yrkaier.nue.namu.ui.App
import yenru0.yrkaier.nue.namu.ui.NueTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        setContent {
            val vm: MainViewModel = viewModel()
            val night = when (vm.settings.nightMode) {
                NightMode.SYSTEM -> isSystemInDarkTheme()
                NightMode.OFF -> false
                NightMode.ON -> true
            }
            LaunchedEffect(night) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { night }
                enableEdgeToEdge(bars, bars)
            }
            NueTheme(night) { App(vm, night) }
        }
    }
}
