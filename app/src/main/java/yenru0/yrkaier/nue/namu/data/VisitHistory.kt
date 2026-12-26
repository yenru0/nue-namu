package yenru0.yrkaier.nue.namu.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VisitHistory(private val store: ArticleStore, private val scope: CoroutineScope) {
    var visits by mutableStateOf<List<Visit>>(emptyList())
        private set
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    private var last: Pair<String, Long>? = null

    suspend fun refreshCounts() {
        counts = withContext(Dispatchers.IO) { store.visitCounts() }
    }

    fun visit(title: String, url: String) {
        val now = System.currentTimeMillis()
        val previous = last
        last = title to now
        if (previous != null && previous.first == title && now - previous.second < 10 * 60_000) return
        scope.launch {
            withContext(Dispatchers.IO) { store.visit(title, url) }
            refreshCounts()
        }
    }

    fun load(frequent: Boolean = false) {
        scope.launch { visits = withContext(Dispatchers.IO) { store.history(frequent) } }
    }

    fun clear() {
        scope.launch {
            withContext(Dispatchers.IO) { store.clearHistory() }
            forget()
        }
    }

    fun forget() {
        visits = emptyList()
        counts = emptyMap()
    }
}
