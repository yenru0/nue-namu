package yenru0.yrkaier.nue.namu.wiki

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

class FullscreenVideo(val view: View, val exit: () -> Unit)

data class TocItem(val id: String, val level: Int, val text: String)

@SuppressLint("SetJavaScriptEnabled")
class WikiWebView(
    context: Context,
    private val offlineFile: (path: String) -> File?,
    private val onUrl: (url: String, canGoBack: Boolean) -> Unit,
    private val onProgress: (Int) -> Unit,
    private val onFail: (url: String, crashed: Boolean) -> Unit,
    private val onFullscreen: (FullscreenVideo?) -> Unit,
) : WebView(context) {
    private val script = context.assets.open("nue.js").bufferedReader().use { it.readText() }

    var night = false
        set(value) {
            field = value
            setBackgroundColor(if (value) Color.BLACK else Color.WHITE)
            inject()
        }

    @Volatile
    var adBlock = true
        set(value) {
            field = value
            inject()
        }

    var siteHeader = false
        set(value) {
            field = value
            inject()
        }

    init {
        // 높이가 WRAP_CONTENT이면 WebView가 CSS vh를 0으로 계산한다.
        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) = onProgress(newProgress)
            private var scroll = 0

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                scroll = scrollY
                onFullscreen(FullscreenVideo(view, callback::onCustomViewHidden))
            }

            override fun onHideCustomView() {
                onFullscreen(null)
                postDelayed({ scrollTo(0, scroll) }, 300)
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame || NamuUrl.isNamu(request.url.toString())) return false
                if (request.url.scheme == "http" || request.url.scheme == "https") {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                    } catch (_: ActivityNotFoundException) {
                    }
                }
                return true
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (adBlock && AdBlock.blocks(request.url.host)) {
                    return WebResourceResponse("text/plain", "utf-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                }
                if (request.url.host != NamuUrl.OFFLINE_HOST) return null
                val path = request.url.path.orEmpty()
                val file = if (path.startsWith("/rev/") && !request.isForMainFrame) null else offlineFile(path)
                file ?: return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), null)
                val html = file.extension == "html"
                return WebResourceResponse(
                    if (html) "text/html" else PageArchive.mimeType(file.name),
                    if (html || file.extension == "css") "utf-8" else null,
                    200, "OK",
                    mapOf(
                        "Content-Security-Policy" to
                            "default-src 'none'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https://i.namu.wiki",
                        "X-Content-Type-Options" to "nosniff",
                    ),
                    file.inputStream(),
                )
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) onFail(request.url.toString(), false)
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                onFail(view.url.orEmpty(), true)
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) = onUrl(url, canGoBack())
            override fun onPageCommitVisible(view: WebView, url: String) = inject()
            override fun onPageFinished(view: WebView, url: String) = inject()

            // 나무위키는 SPA라 문서 이동이 여기로만 통지된다.
            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) = onUrl(url, canGoBack())
        }
    }

    private fun scriptable() = url.orEmpty().let { NamuUrl.isNamu(it) || NamuUrl.offlineName(it) != null }

    private fun inject() {
        if (scriptable()) evaluateJavascript("$script\n__nue.setNight($night);__nue.setHeader($siteHeader);__nue.setAdBlock($adBlock)", null)
    }

    suspend fun capture(withHtml: Boolean): CapturedPage? {
        val json = JSONObject(call("extract($withHtml)") ?: return null)
        return CapturedPage(
            json.getString("modified"), json.getString("revision"), json.getString("text"),
            json.optString("html"), json.optString("css"), json.getJSONArray("links").let { a -> List(a.length(), a::getString) },
        )
    }

    suspend fun source(): CapturedPage? {
        val json = JSONObject(call("source()") ?: return null)
        return CapturedPage("", json.getString("revision"), json.getString("text"))
    }

    suspend fun toc(): List<TocItem> {
        val json = JSONArray(call("toc()") ?: return emptyList())
        return List(json.length()) { i -> json.getJSONObject(i).run { TocItem(getString("id"), getInt("level"), getString("text")) } }
    }

    suspend fun siteSuggestions(query: String): List<String>? {
        if (!NamuUrl.isNamu(url.orEmpty())) return null
        val before = call("suggest(${JSONObject.quote(query)})") ?: return null
        var names = before
        for (i in 1..15) {
            delay(100)
            names = call("suggestions()") ?: return null
            if (names != before) break
        }
        val json = JSONArray(names)
        return List(json.length()) { json.getString(it) }.distinct()
    }

    fun closeSuggestions() {
        if (NamuUrl.isNamu(url.orEmpty())) evaluateJavascript("window.__nue && __nue.closeSuggestions()", null)
    }

    fun goTo(item: TocItem) = evaluateJavascript("__nue.go(${JSONObject.quote(item.id)})", null)

    suspend fun loadLazyImages() {
        repeat(40) {
            if (eval(LOAD_IMAGES_JS) == "0") return
            delay(250)
        }
    }

    suspend fun archiveTo(file: File): Boolean = suspendCancellableCoroutine { cont ->
        saveWebArchive(file.absolutePath, false) { path -> cont.resume(path != null) }
    }

    private suspend fun call(function: String): String? =
        if (!scriptable()) null else JSONTokener(eval("$script\n__nue.$function")).nextValue() as? String

    private suspend fun eval(js: String): String = suspendCancellableCoroutine { cont ->
        evaluateJavascript(js) { cont.resume(it) }
    }

    private companion object {
        const val LOAD_IMAGES_JS = """(function () {
            var left = 0;
            document.querySelectorAll('img').forEach(function (img) {
                if (img.loading === 'lazy') img.loading = 'eager';
                if (!img.complete) left++;
            });
            return left;
        })()"""
    }
}
