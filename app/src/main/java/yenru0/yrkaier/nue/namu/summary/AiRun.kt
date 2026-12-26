package yenru0.yrkaier.nue.namu.summary

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.SummaryEvent
import yenru0.yrkaier.nue.namu.data.Settings
import yenru0.yrkaier.nue.namu.search.SearchTool

abstract class AiRun(protected val settings: Settings) {
    var open by mutableStateOf(false)
        protected set
    var tokens by mutableStateOf<SummaryEvent.Tokens?>(null)
        protected set
    var since by mutableLongStateOf(0L)
        private set
    protected var job: Job? = null

    abstract fun stop()

    protected fun startMeter() {
        tokens = null
        since = SystemClock.elapsedRealtime()
    }

    protected fun engines() = settings.searches.map { it.kind.label to it.endpoint }

    protected fun searchTool() = engines().ifEmpty { null }?.let { SearchTool(it) }

    protected fun searchInfo(tool: SearchTool?): String = when {
        tool == null -> ""
        tool.unsupported -> " · " + Strings.searchUnsupported
        tool.count > 0 -> " · " + Strings.searched(tool.count) + tool.error?.let { " · " + Strings.searchFailed(it) }.orEmpty()
        else -> ""
    }
}
