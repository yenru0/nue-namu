package yenru0.yrkaier.nue.namu

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import yenru0.yrkaier.nue.namu.data.ArticleStore
import yenru0.yrkaier.nue.namu.data.Library
import yenru0.yrkaier.nue.namu.data.Settings
import yenru0.yrkaier.nue.namu.data.Stored
import yenru0.yrkaier.nue.namu.data.VisitHistory
import yenru0.yrkaier.nue.namu.summary.BackgroundWork
import yenru0.yrkaier.nue.namu.summary.ReasonRunner
import yenru0.yrkaier.nue.namu.summary.SummaryRunner

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ArticleStore(app)
    private val background = BackgroundWork(app)
    val settings = Settings(app)
    val library = Library(store, settings, viewModelScope, app.contentResolver)
    val history = VisitHistory(store, viewModelScope)
    val summary = SummaryRunner(settings, store, background, viewModelScope)
    val reason = ReasonRunner(settings, background, viewModelScope)
    var trending by mutableStateOf<List<String>>(emptyList())

    init {
        viewModelScope.launch {
            library.refresh()
            history.refreshCounts()
        }
    }

    fun delete(kinds: Set<Stored>) {
        viewModelScope.launch {
            library.delete(kinds)
            if (Stored.SUMMARY in kinds) reason.forget()
            if (Stored.HISTORY in kinds) history.forget()
            library.refresh()
        }
    }
}
