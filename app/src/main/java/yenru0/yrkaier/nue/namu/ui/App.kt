package yenru0.yrkaier.nue.namu.ui

import android.content.Intent
import android.net.ConnectivityManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import yenru0.yrkaier.nue.namu.MainViewModel
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.AutoSave
import yenru0.yrkaier.nue.namu.data.describe
import yenru0.yrkaier.nue.namu.summary.SummaryRunner
import yenru0.yrkaier.nue.namu.ui.search.SearchPill
import yenru0.yrkaier.nue.namu.ui.summary.PresetSheet
import yenru0.yrkaier.nue.namu.ui.summary.ReasonSheet
import yenru0.yrkaier.nue.namu.ui.summary.SummarySheet
import yenru0.yrkaier.nue.namu.wiki.NamuUrl
import yenru0.yrkaier.nue.namu.wiki.TocItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: MainViewModel, night: Boolean) {
    val settings = vm.settings
    val library = vm.library
    val summary = vm.summary
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val browser = rememberBrowser(settings, night, library::offlineFile)
    val saver = remember(browser) { PageSaver(library, browser, context.cacheDir) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    var choosing by remember { mutableStateOf(false) }
    var toc by remember { mutableStateOf<List<TocItem>?>(null) }
    val page = Page(browser.url, library.revisionAt(browser.url))

    fun open(target: String) {
        overlay = null
        browser.open(target)
    }

    fun show(next: Overlay?) {
        if (next == Overlay.HISTORY) vm.history.load()
        overlay = next
    }

    fun openOutside(link: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, link.toUri())) }
            .onFailure { scope.launch { snackbar.showSnackbar(Strings.noBrowser) } }
    }

    fun summarize(force: Boolean = false, sameModel: Boolean = false) {
        val title = page.title ?: return
        summary.summarize(title, force, sameModel, saved = page.offline != null) {
            if (page.offline != null) library.page(page.offline) else browser.web.capture(withHtml = false)
        }
    }

    LaunchedEffect(browser.web) { saver.reset() }
    LaunchedEffect(page.title) {
        if (page.title != null) vm.history.visit(page.title, page.originalUrl)
    }
    LaunchedEffect(overlay) {
        if (overlay == Overlay.SEARCH) {
            vm.history.load()
            browser.web.siteSuggestions("")?.let { if (it.isNotEmpty()) vm.trending = it }
        }
    }
    AutoSaveEffect(saver, browser, page, settings.autoSave, snackbar)
    SummaryDoneEffect(summary, snackbar)
    BackHandler(browser.canGoBack, browser::goBack)

    val search = @Composable {
        SearchPill({ show(Overlay.SEARCH) }, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            AppMenu(page, night, ::open, browser::reload, { settings.nightMode = it }, ::show)
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            val status = if (page.offline != null) Strings.savedCopy(describe(page.offline)) else if (page.rawTitle != null) Strings.sourceStatus else null
            TopBar(status, browser.progress, search.takeIf { !settings.searchAtBottom })
        },
        bottomBar = {
            BottomBar(search.takeIf { settings.searchAtBottom }) {
                BarAction(Strings.toc, R.drawable.ic_toc, page.title != null) { scope.launch { toc = browser.web.toc() } }
                SaveAction(saver, page, browser.failure == null) {
                    scope.launch { snackbar.showSnackbar(if (page.rawTitle != null) saver.saveSource(page) else saver.save(page)) }
                }
                val running = summary.state?.running == true
                BarAction(
                    if (running) Strings.summarizing else Strings.aiSummary, R.drawable.ic_auto_awesome, page.title != null || running,
                    busy = running, onLongClick = { choosing = true },
                ) {
                    if (running || page.title != null && summary.state?.title == page.title) summary.show() else summarize()
                }
                BarAction(Strings.library, R.drawable.ic_bookmarks) { show(Overlay.LIBRARY) }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            key(browser.web) { AndroidView({ browser.web }, Modifier.fillMaxSize()) }
            browser.failure?.let { failure ->
                val name = NamuUrl.articleTitle(failure.url) ?: NamuUrl.goQuery(failure.url)
                val saved = library.documents.firstOrNull { it.title == name }?.revisions?.firstOrNull()
                FailurePane(failure, saved, { open(failure.url) }) { open(library.offlineUrl(it)) }
            }
        }
    }

    summary.state?.takeIf { summary.open }?.let { state ->
        ModalBottomSheet(onDismissRequest = summary::close) {
            SummarySheet(
                summary, state,
                onRetry = { if (!summary.retry(state.title)) summarize(force = true) },
                onResearch = if (settings.searches.isEmpty()) null else summary::research,
                onLink = ::openOutside,
                onOpen = { summary.close(); open(NamuUrl.go(it)) },
                onSettings = { summary.close(); show(Overlay.SETTINGS) },
            )
        }
    }

    if (choosing) ModalBottomSheet(onDismissRequest = { choosing = false }) {
        PresetSheet(settings.ai, { settings.ai = it }, { choosing = false; show(Overlay.SETTINGS) }) {
            settings.ai = settings.ai.copy(selected = it.label)
            choosing = false
            summarize(sameModel = true)
        }
    }

    toc?.let { items ->
        ModalBottomSheet(onDismissRequest = { toc = null }) { TocSheet(items) { browser.web.goTo(it); toc = null } }
    }

    AppOverlay(overlay, vm, browser, page, ::open, ::show)

    vm.reason.state?.takeIf { vm.reason.open }?.let { state ->
        ModalBottomSheet(onDismissRequest = vm.reason::close) {
            ReasonSheet(vm.reason, state, { vm.reason.close(); open(NamuUrl.go(state.term)) }, ::openOutside)
        }
    }

    browser.video?.let { FullscreenMode(it) }
}

@Composable
private fun RowScope.SaveAction(saver: PageSaver, page: Page, loaded: Boolean, onSave: () -> Unit) {
    val done = saver.autoSavedUrl == page.url
    val label = when {
        saver.saving -> Strings.saving
        page.rawTitle != null -> Strings.saveSource
        done -> Strings.saved
        else -> Strings.save
    }
    val savable = page.rawTitle != null || page.title != null && page.offline?.auto != false
    BarAction(label, if (done) R.drawable.ic_download_done else R.drawable.ic_download, !saver.saving && loaded && savable, busy = saver.saving, onClick = onSave)
}

@Composable
private fun AutoSaveEffect(saver: PageSaver, browser: Browser, page: Page, mode: AutoSave, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    LaunchedEffect(browser.web, page.url, mode, browser.failure) {
        if (mode == AutoSave.OFF || page.title == null || page.offline != null || browser.failure != null || NamuUrl.isHome(page.url)) return@LaunchedEffect
        val network = context.getSystemService(ConnectivityManager::class.java)
        try {
            saver.autoSave(page) { mode != AutoSave.WIFI || !network.isActiveNetworkMetered }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            snackbar.showSnackbar(Strings.autoSaveFailed(e.message))
        }
    }
}

@Composable
private fun SummaryDoneEffect(summary: SummaryRunner, snackbar: SnackbarHostState) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ready = summary.state?.takeIf { !it.running && !summary.open }
    LaunchedEffect(ready != null) {
        val done = ready ?: return@LaunchedEffect
        lifecycle.withResumed {}
        val result = snackbar.showSnackbar(Strings.summaryDone(done.title, done.error != null), Strings.show, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) summary.show()
    }
}
