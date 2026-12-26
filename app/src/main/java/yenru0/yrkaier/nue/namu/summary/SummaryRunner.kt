package yenru0.yrkaier.nue.namu.summary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.A2ui
import yenru0.yrkaier.nue.namu.ai.Preset
import yenru0.yrkaier.nue.namu.ai.Provider
import yenru0.yrkaier.nue.namu.ai.Summarizer
import yenru0.yrkaier.nue.namu.ai.SummaryEvent
import yenru0.yrkaier.nue.namu.ai.SummaryException
import yenru0.yrkaier.nue.namu.data.ArticleStore
import yenru0.yrkaier.nue.namu.data.Settings
import yenru0.yrkaier.nue.namu.data.formatDate
import yenru0.yrkaier.nue.namu.search.Citations
import yenru0.yrkaier.nue.namu.search.SearchTool
import yenru0.yrkaier.nue.namu.wiki.CapturedPage
import yenru0.yrkaier.nue.namu.wiki.NamuUrl

class SummaryRunner(
    settings: Settings, private val store: ArticleStore, private val background: BackgroundWork, private val scope: CoroutineScope,
) : AiRun(settings) {
    var state by mutableStateOf<SummaryState?>(null)
        private set
    private var before: SummaryState? = null
    private var summarized: Pair<CapturedPage, Boolean>? = null

    fun show() { if (state != null) open = true }

    fun close() {
        open = false
        if (state?.running != true) state = null
    }

    override fun stop() {
        job?.cancel()
        state = before
        if (state == null) open = false
    }

    fun retry(title: String): Boolean {
        val (page, cacheable) = summarized ?: return false
        summarize(title, force = true, saved = cacheable) { page }
        return true
    }

    private suspend fun receive(title: String, provider: Provider, preset: Preset, page: CapturedPage, cards: Boolean, tool: SearchTool?): SummaryEvent.Done {
        val links = page.links.filterNot(NamuUrl::isMeta)
        val text = StringBuilder()
        var done: SummaryEvent.Done? = null
        Summarizer.summarize(provider, preset.model, title, page.text, links.take(80).takeIf { cards }, tool).collect { event ->
            when (event) {
                is SummaryEvent.Done -> done = event
                is SummaryEvent.Tokens -> tokens = event
                is SummaryEvent.Reading -> Unit
                is SummaryEvent.Searching -> {
                    text.clear().append(event.kept)
                    state = SummaryState(title, cards = if (cards) summaryCards(event.kept, page.links) else emptyList(), running = true, progress = Strings.searchingFor(event.query))
                }
                is SummaryEvent.Delta -> {
                    text.append(event.text)
                    if (!cards) state = SummaryState(title, Citations.strip(text.toString()), running = true)
                    else if ('}' in event.text) state = SummaryState(title, cards = summaryCards(text.toString(), page.links), running = true)
                }
            }
        }
        return done ?: throw SummaryException(Strings.truncated)
    }

    fun summarize(title: String, force: Boolean = false, sameModel: Boolean = false, saved: Boolean = false, load: suspend () -> CapturedPage?) {
        job?.cancel()
        state = SummaryState(title, running = true)
        before = null
        summarized = null
        open = true
        startMeter()
        job = scope.launch {
            try {
                val page = load()
                if (page == null || page.text.isBlank()) throw SummaryException(Strings.noArticleText)
                val cacheable = saved || page.modified.isNotEmpty()
                summarized = page to cacheable
                if (!force && cacheable) {
                    withContext(Dispatchers.IO) { store.summary(title, page.modified) }?.takeIf { !sameModel || it.model == settings.ai.current?.label }?.let {
                        state = finishedSummary(title, it.text, page.links, Strings.cachedSummary(it.model, formatDate(it.createdAt)))
                        return@launch
                    }
                }
                val (provider, preset) = selected()
                val tool = searchTool()
                var done = background.run { receive(title, provider, preset, page, cards = settings.summaryCards, tool) }
                if (settings.summaryCards && '{' in done.text && A2ui.parse(done.text).isEmpty()) {
                    state = SummaryState(title, running = true)
                    val again = background.run { receive(title, provider, preset, page, cards = false, tool = null) }
                    done = again.copy(inputTokens = done.inputTokens + again.inputTokens, outputTokens = done.outputTokens + again.outputTokens)
                }
                val sources = tool?.sources.orEmpty()
                val text = done.text.replace("WebSources", "") + if (sources.isEmpty()) "" else A2ui.sourcesLine(sources)
                if (cacheable) withContext(Dispatchers.IO) { store.saveSummary(title, page.modified, text, preset.label) }
                state = finishedSummary(title, text, page.links, Strings.usage(preset.label, done.inputTokens, done.outputTokens) + searchInfo(tool))
            } catch (e: CancellationException) {
                throw e
            } catch (e: SummaryException) {
                state = state?.copy(running = false, error = e.message)
            } catch (e: Exception) {
                state = state?.copy(running = false, error = Strings.summaryFailed(e.message))
            }
        }
    }

    private fun selected(): Pair<Provider, Preset> {
        val preset = settings.ai.current ?: throw SummaryException(Strings.addPresetFirst)
        val provider = settings.ai.provider(preset.provider)?.takeIf { !it.needsKey } ?: throw SummaryException(Strings.enterKeyFirst(preset.provider))
        return provider to preset
    }

    fun research() {
        val before = state?.takeIf { !it.running }?.copy(error = null) ?: return
        val (page, cacheable) = summarized ?: return
        job?.cancel()
        val waiting = before.copy(running = true, progress = Strings.researching)
        state = waiting
        this.before = before
        open = true
        startMeter()
        job = scope.launch {
            val tool = Summarizer.researchTool(engines())
            fun complete(text: String) = text.replace("WebSources", "") + A2ui.sourcesLine(tool.sources)
            try {
                val (provider, preset) = selected()
                val links = page.links.filterNot(NamuUrl::isMeta).take(80).takeIf { settings.summaryCards }
                val text = StringBuilder()
                background.run { Summarizer.research(provider, preset.model, before.title, page.text, links, tool).collect { event ->
                    when (event) {
                        is SummaryEvent.Searching -> { text.clear().append(event.kept); state = waiting.copy(progress = Strings.searchingFor(event.query)) }
                        is SummaryEvent.Tokens -> tokens = event
                        is SummaryEvent.Reading -> { text.clear().append(event.kept); state = waiting.copy(progress = Strings.readingPage(event.page)) }
                        is SummaryEvent.Delta -> {
                            text.append(event.text)
                            if (tool.sources.isNotEmpty() && '}' in event.text) {
                                val cards = summaryCards(complete(text.toString()), page.links)
                                if (cards.isNotEmpty()) state = SummaryState(before.title, cards = cards, running = true, progress = Strings.researching)
                            }
                        }
                        is SummaryEvent.Done -> {
                            if (tool.sources.isEmpty()) throw SummaryException(
                                if (tool.unsupported) Strings.searchUnsupported else tool.error?.let(Strings::searchFailed) ?: Strings.researchEmpty,
                            )
                            if ("\"component\"" in event.text && A2ui.parse(event.text).isEmpty()) throw SummaryException(Strings.researchBroken)
                            val result = complete(event.text)
                            if (cacheable) withContext(Dispatchers.IO) { store.saveSummary(before.title, page.modified, result, preset.label) }
                            state = finishedSummary(
                                before.title, result, page.links,
                                Strings.usage(preset.label, event.inputTokens, event.outputTokens) + " · " + Strings.researched(tool.count, tool.pageCount),
                            )
                        }
                    }
                } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = before.copy(error = if (e is SummaryException) e.message else Strings.summaryFailed(e.message))
            }
        }
    }
}
