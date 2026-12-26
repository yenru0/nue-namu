package yenru0.yrkaier.nue.namu.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import yenru0.yrkaier.nue.namu.MainViewModel
import yenru0.yrkaier.nue.namu.data.Source
import yenru0.yrkaier.nue.namu.graph.GraphScreen
import yenru0.yrkaier.nue.namu.ui.library.HistoryScreen
import yenru0.yrkaier.nue.namu.ui.library.LibraryScreen
import yenru0.yrkaier.nue.namu.ui.library.SourceScreen
import yenru0.yrkaier.nue.namu.ui.search.SearchScreen
import yenru0.yrkaier.nue.namu.ui.settings.SettingsScreen
import yenru0.yrkaier.nue.namu.wiki.NamuUrl

enum class Overlay { SEARCH, LIBRARY, GRAPH, HISTORY, SETTINGS }

@Composable
internal fun AppOverlay(overlay: Overlay?, vm: MainViewModel, browser: Browser, page: Page, onOpen: (String) -> Unit, onShow: (Overlay?) -> Unit) {
    var viewing by remember { mutableStateOf<Source?>(null) }
    val close = { onShow(null) }
    AnimatedContent(
        overlay, label = "overlay",
        transitionSpec = { fadeIn() + slideInVertically { it / 12 } togetherWith fadeOut() + slideOutVertically { it / 12 } },
    ) { current ->
        when (current) {
            Overlay.SEARCH -> SearchScreen(
                vm.settings.searchAtBottom, vm.trending, vm.history.visits,
                suggest = browser.web::siteSuggestions, local = vm.library::suggest,
                onWhy = vm.reason::explain, onGo = { onOpen(NamuUrl.go(it)) }, onSearch = { onOpen(NamuUrl.search(it)) },
                onVisit = { onOpen(it.url) }, onRandom = { onOpen(NamuUrl.RANDOM) }, onClose = { close(); browser.web.closeSuggestions() },
            )
            Overlay.LIBRARY -> LibraryScreen(
                vm.library, vm.history.counts, onOpen = { onOpen(vm.library.offlineUrl(it)) }, onOpenSource = { viewing = it },
                onGraph = { onShow(Overlay.GRAPH) }, onDeleteStored = vm::delete, onClose = close,
            )
            Overlay.GRAPH -> GraphScreen(page.title, vm.history.counts, vm.library::links, { onOpen(NamuUrl.go(it)) }, close)
            Overlay.HISTORY -> HistoryScreen(vm.history.visits, vm.history::load, vm.history::clear, { onOpen(it.url) }, close)
            Overlay.SETTINGS -> SettingsScreen(vm.settings, vm.library, close)
            null -> Unit
        }
    }
    viewing?.let { source -> SourceScreen(source, vm.library::sourceText) { viewing = null } }
}
