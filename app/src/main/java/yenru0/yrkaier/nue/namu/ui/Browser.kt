package yenru0.yrkaier.nue.namu.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import java.io.File
import yenru0.yrkaier.nue.namu.data.Revision
import yenru0.yrkaier.nue.namu.data.Settings
import yenru0.yrkaier.nue.namu.wiki.FullscreenVideo
import yenru0.yrkaier.nue.namu.wiki.NamuUrl
import yenru0.yrkaier.nue.namu.wiki.WikiWebView

class Failure(val url: String, val crashed: Boolean)

class Page(val url: String, val offline: Revision?) {
    val title = offline?.title ?: NamuUrl.articleTitle(url)
    val rawTitle = NamuUrl.rawTitle(url)
    val originalUrl = offline?.url ?: url
}

@Stable
class Browser(
    private val context: Context, private val activity: Activity?, private val offlineFile: (String) -> File?, address: MutableState<String>,
) {
    var url by address
        private set
    var canGoBack by mutableStateOf(false)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var failure by mutableStateOf<Failure?>(null)
        private set
    var video by mutableStateOf<FullscreenVideo?>(null)
        private set
    var web by mutableStateOf(createWeb())
        private set

    private fun createWeb(): WikiWebView = WikiWebView(
        context, offlineFile,
        onUrl = { address, back -> url = address; canGoBack = back },
        onProgress = { progress = it },
        onFail = { address, crashed ->
            failure = Failure(address.ifEmpty { url }, crashed)
            if (crashed) replaceCrashed()
        },
        onFullscreen = ::showVideo,
    )

    private fun replaceCrashed() {
        detachVideo()
        video = null
        progress = 0
        canGoBack = false
        web = createWeb()
    }

    private fun detachVideo() {
        video?.view?.let { (it.parent as? ViewGroup)?.removeView(it) }
    }

    // Compose로 붙이면 한 프레임 늦고, 그동안 페이지가 숨김 상태가 되어 유튜브가 재생을 멈춘다.
    private fun showVideo(next: FullscreenVideo?) {
        detachVideo()
        next?.view?.let {
            it.setBackgroundColor(Color.BLACK)
            (activity?.window?.decorView as? ViewGroup)?.addView(it, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        video = next
    }

    fun open(target: String) {
        failure = null
        web.loadUrl(target)
    }

    fun reload() = open(url)

    fun goBack() {
        failure = null
        web.goBack()
    }
}

@Composable
fun rememberBrowser(settings: Settings, night: Boolean, offlineFile: (String) -> File?): Browser {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val address = rememberSaveable { mutableStateOf(NamuUrl.HOME) }
    val browser = remember {
        Browser(context, activity, offlineFile, address).apply {
            web.adBlock = settings.adBlock
            web.loadUrl(url)
        }
    }
    val web = browser.web
    DisposableEffect(web) { onDispose { web.destroy() } }
    LifecycleStartEffect(web) {
        web.onResume()
        onStopOrDispose { web.onPause() }
    }
    LaunchedEffect(web, night) { web.night = night }
    LaunchedEffect(web, settings.adBlock) { web.adBlock = settings.adBlock }
    LaunchedEffect(web, settings.siteHeader) { web.siteHeader = settings.siteHeader }
    LaunchedEffect(web, settings.textZoom) { web.settings.textZoom = settings.textZoom }
    return browser
}
