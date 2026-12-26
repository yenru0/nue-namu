package yenru0.yrkaier.nue.namu.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import yenru0.yrkaier.nue.namu.search.SearchEndpoint
import yenru0.yrkaier.nue.namu.search.SearchTool
import yenru0.yrkaier.nue.namu.wiki.HotDetail

object Summarizer {
    private const val FIRST_SEARCHES = 6
    private const val FIRST_PAGES = 8

    fun summarize(
        provider: Provider, model: String, title: String, body: String, links: List<String>? = null, search: SearchTool? = null,
    ): Flow<SummaryEvent> = ask(
        provider, model,
        ChatRequest(
            Prompts.RULES + "\n" + if (links != null) A2ui.PROMPT else Prompts.TEXT,
            Prompts.article(title, body, links) + "위 문서를 요약해 주세요.",
            search, Prompts.SUMMARY_SEARCH + if (links != null) A2ui.SEARCH_PROMPT else Prompts.SUMMARY_SEARCH_TEXT,
        ),
    )

    fun reason(provider: Provider, model: String, term: String, detail: HotDetail?, search: SearchTool? = null): Flow<SummaryEvent> = ask(
        provider, model,
        ChatRequest(Prompts.REASON, Prompts.post(term, detail) + "이 검색어가 실시간 검색어에 오른 이유를 정리해 주세요.", search, Prompts.REASON_SEARCH),
    )

    fun research(provider: Provider, model: String, title: String, body: String, links: List<String>?, search: SearchTool): Flow<SummaryEvent> = flow {
        var used = SummaryEvent.Tokens(0, 0)
        var plan = SummaryEvent.Done("", 0, 0)
        val planning = ChatRequest("${Prompts.PLAN}\n${Prompts.today()}", Prompts.article(title, body, null) + "조사할 검색어를 정해 주세요.")
        ask(provider, model, planning).collect { event ->
            when (event) {
                is SummaryEvent.Tokens -> { used = event; emit(event) }
                is SummaryEvent.Done -> plan = event
                else -> Unit
            }
        }

        gather(queries(plan.text, title), search)
        if (search.sources.isEmpty()) {
            emit(plan.copy(text = ""))
            return@flow
        }

        val format = if (links != null) A2ui.PROMPT + "\n" + A2ui.RESEARCH_PROMPT else Prompts.TEXT + "\n" + Prompts.RESEARCH_TEXT
        val writing = ChatRequest(
            "${Prompts.RESEARCH}\n${Prompts.today()}\n\n$format",
            Prompts.article(title, body, links) + "<sources>\n${search.evidence()}\n</sources>\n\n문서와 자료를 합쳐 정리해 주세요.",
            search, Prompts.RESEARCH_SEARCH,
        )
        val base = used
        ask(provider, model, writing).collect { event ->
            emit(
                when (event) {
                    is SummaryEvent.Tokens -> SummaryEvent.Tokens(base.input + event.input, base.output + event.output)
                    is SummaryEvent.Done -> event.copy(inputTokens = plan.inputTokens + event.inputTokens, outputTokens = plan.outputTokens + event.outputTokens)
                    else -> event
                },
            )
        }
    }

    private suspend fun FlowCollector<SummaryEvent>.gather(queries: List<String>, search: SearchTool) {
        val results = queries.mapIndexedNotNull { i, query ->
            if (i > 0) delay(1500)
            emit(SummaryEvent.Searching(query, ""))
            withContext(Dispatchers.IO) { search.find(query) }
        }
        for (numbers in SearchTool.choose(results, search.sources, FIRST_PAGES).chunked(3)) {
            emit(SummaryEvent.Reading(search.sources[numbers.first() - 1].title, ""))
            withContext(Dispatchers.IO) { search.load(numbers) }
        }
    }

    fun researchTool(engines: List<Pair<String, SearchEndpoint>>) =
        SearchTool(engines, searches = FIRST_SEARCHES + 3, pages = FIRST_PAGES + 4, maxCalls = 7)

    internal fun queries(plan: String, title: String): List<String> = plan.lines()
        .filter { '|' in it }.map { it.substringAfterLast('|').trim().trim('"', '`', '*', ' ') }
        .filter { it.length in 2..80 }.distinct().take(FIRST_SEARCHES).ifEmpty { listOf(title, "$title 최근", "$title 배경 이유") }

    private fun ask(provider: Provider, model: String, request: ChatRequest) = ChatClient.of(provider, model).chat(request).flowOn(Dispatchers.IO)
}
