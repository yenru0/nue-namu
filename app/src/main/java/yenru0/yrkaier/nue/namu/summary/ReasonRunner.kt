package yenru0.yrkaier.nue.namu.summary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.Summarizer
import yenru0.yrkaier.nue.namu.ai.SummaryEvent
import yenru0.yrkaier.nue.namu.ai.SummaryException
import yenru0.yrkaier.nue.namu.data.Settings
import yenru0.yrkaier.nue.namu.search.Citations
import yenru0.yrkaier.nue.namu.search.WebSource
import yenru0.yrkaier.nue.namu.wiki.HotReason

class ReasonRunner(settings: Settings, private val background: BackgroundWork, private val scope: CoroutineScope) : AiRun(settings) {
    var state by mutableStateOf<ReasonState?>(null)
        private set
    private val reasons = HashMap<String, Pair<String, List<WebSource>>>()

    fun close() { open = false }

    fun forget() = reasons.clear()

    override fun stop() {
        job?.cancel()
        state = state?.copy(summary = "", summarizing = false, searching = null)
    }

    fun explain(term: String) {
        open = true
        if (state?.term == term && job?.isActive == true) return
        job?.cancel()
        state = ReasonState(term)
        job = scope.launch {
            val detail = try {
                HotReason.find(term)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = ReasonState(term, loading = false, error = Strings.channelFailed(e.message))
                if (settings.searches.isEmpty()) return@launch
                null
            }
            val found = ReasonState(term, loading = false, detail = detail, error = state?.error)
            state = found
            if (detail == null && settings.searches.isEmpty()) return@launch
            val key = detail?.post?.url.orEmpty() + term
            reasons[key]?.let { (text, sources) -> state = found.copy(summary = text, sources = sources); return@launch }
            val preset = settings.ai.current
            val provider = preset?.let { settings.ai.provider(it.provider) }?.takeIf { !it.needsKey }
            if (preset == null || provider == null) {
                state = found.copy(note = Strings.reasonNeedsKey)
                return@launch
            }
            if (settings.searches.isEmpty() && detail != null && detail.text.isEmpty() && detail.comments.isEmpty()) {
                state = found.copy(note = Strings.reasonOnlyImages)
                return@launch
            }
            state = found.copy(summarizing = true)
            startMeter()
            try {
                val text = StringBuilder()
                val tool = searchTool()
                background.run { Summarizer.reason(provider, preset.model, term, detail, tool).collect { event ->
                    when (event) {
                        is SummaryEvent.Reading -> Unit
                        is SummaryEvent.Tokens -> tokens = event
                        is SummaryEvent.Searching -> {
                            text.clear()
                            state = found.copy(summarizing = true, searching = event.query)
                        }
                        is SummaryEvent.Delta -> state = found.copy(summary = Citations.strip(text.append(event.text).toString()), summarizing = true)
                        is SummaryEvent.Done -> {
                            val marks = Citations(tool?.sources.orEmpty())
                            val shown = if (tool?.sources.isNullOrEmpty()) event.text else marks.apply(event.text)
                            reasons[key] = shown to marks.used
                            state = found.copy(summary = shown, sources = marks.used, note = preset.label + searchInfo(tool))
                        }
                    }
                } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = found.copy(note = if (e is SummaryException) e.message else Strings.summaryFailed(e.message))
            }
        }
    }
}
