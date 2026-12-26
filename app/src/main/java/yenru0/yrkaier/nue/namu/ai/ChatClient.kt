package yenru0.yrkaier.nue.namu.ai

import kotlinx.coroutines.flow.Flow
import yenru0.yrkaier.nue.namu.search.SearchTool

sealed interface SummaryEvent {
    data class Searching(val query: String, val kept: String) : SummaryEvent
    data class Reading(val page: String, val kept: String) : SummaryEvent
    data class Delta(val text: String) : SummaryEvent
    data class Tokens(val input: Long, val output: Long) : SummaryEvent
    data class Done(val text: String, val inputTokens: Long, val outputTokens: Long) : SummaryEvent
}

open class SummaryException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal class ChatRequest(val system: String, val prompt: String, val search: SearchTool? = null, private val searchRules: String = "") {
    val searchSystem get() = if (search == null) system else "$system\n\n${Prompts.tools(search.searches, searchRules)}"
}

internal interface ChatClient {
    fun chat(request: ChatRequest): Flow<SummaryEvent>

    companion object {
        fun of(provider: Provider, model: String): ChatClient = when (provider.kind) {
            ApiKind.ANTHROPIC -> ClaudeClient(provider, model)
            ApiKind.OPENAI -> OpenAiClient(provider, model)
        }
    }
}

internal fun keptCards(text: String) = if ("\"component\"" in text) text.trimEnd() + "\n" else ""

internal fun SearchTool.started(name: String, query: String, number: Int, kept: String) =
    pageTitle(name, number)?.let { SummaryEvent.Reading(it, kept) } ?: SummaryEvent.Searching(query, kept)
