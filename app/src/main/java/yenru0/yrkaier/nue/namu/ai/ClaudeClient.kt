package yenru0.yrkaier.nue.namu.ai

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.helpers.BetaMessageAccumulator
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.BetaTool
import com.anthropic.models.beta.messages.BetaToolChoiceNone
import com.anthropic.models.beta.messages.BetaToolResultBlockParam
import com.anthropic.models.beta.messages.MessageCreateParams
import kotlin.jvm.optionals.getOrNull
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.search.SearchTool

internal class ClaudeClient(private val provider: Provider, private val model: String) : ChatClient {
    override fun chat(request: ChatRequest): Flow<SummaryEvent> = flow {
        val search = request.search
        val client = AnthropicOkHttpClient.builder().apiKey(provider.key)
            .apply { if (provider.baseUrl.isNotEmpty()) baseUrl(provider.baseUrl) }.build()
        try {
            var params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16_000L)
                .system(request.searchSystem)
                .addUserMessage(request.prompt)
                .apply {
                    // 4.x의 일부 모델은 effort를 받지 않는다.
                    if (Regex("claude-[a-z]+-5.*").matches(model)) {
                        outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
                    }
                    if (FALLBACK.matches(model)) {
                        fallbacksDefault()
                        addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                    }
                    if (search != null) addTool(SEARCH)
                    if (search != null && search.pages > 0) addTool(READ)
                }
                .build()

            var text = ""
            var input = 0L
            var output = 0L
            val meter = TokenMeter()
            var sent = request.searchSystem + request.prompt
            while (true) {
                emit(meter.start(sent))
                val accumulator = BetaMessageAccumulator.create()
                client.beta().messages().createStreaming(params).use { response ->
                    for (event in response.stream().iterator()) {
                        currentCoroutineContext().ensureActive()
                        accumulator.accumulate(event)
                        event.messageStart().getOrNull()?.let { emit(meter.input(it.message().usage().inputTokens())) }
                        val delta = event.contentBlockDelta().getOrNull()?.delta() ?: continue
                        val part = delta.text().getOrNull()?.text()
                        if (part != null) emit(SummaryEvent.Delta(part))
                        (part ?: delta.thinking().getOrNull()?.thinking() ?: delta.inputJson().getOrNull()?.partialJson())
                            ?.let(meter::receive)?.let { emit(it) }
                    }
                }

                // 끝(message_stop)을 받기 전에 연결이 닫히면 IllegalStateException이 난다.
                val message = try {
                    accumulator.message()
                } catch (e: IllegalStateException) {
                    throw SummaryException(Strings.truncated, e)
                }
                when (message.stopReason().getOrNull()) {
                    BetaStopReason.REFUSAL -> throw SummaryException(Strings.refused)
                    BetaStopReason.MAX_TOKENS -> throw SummaryException(Strings.tooLong)
                    else -> Unit
                }
                text += message.content().mapNotNull { it.text().getOrNull()?.text() }.joinToString("")
                input += message.usage().inputTokens()
                output += message.usage().outputTokens()
                emit(meter.finish(message.usage().inputTokens(), message.usage().outputTokens()))
                val calls = message.content().mapNotNull { it.toolUse().getOrNull() }
                if (search == null || message.stopReason().getOrNull() != BetaStopReason.TOOL_USE || calls.isEmpty()) break

                text = keptCards(text)
                val results = calls.map { call ->
                    val arguments = call._input().asObject().getOrNull()
                    val query = arguments?.get("query")?.asString()?.getOrNull().orEmpty()
                    val number = arguments?.get("number")?.asNumber()?.getOrNull()?.toInt() ?: 0
                    emit(search.started(call.name(), query, number, text))
                    val result = search.call(call.name(), query, number)
                    sent += result
                    BetaContentBlockParam.ofToolResult(BetaToolResultBlockParam.builder().toolUseId(call.id()).content(result).build())
                }
                params = params.toBuilder().addMessage(message).addUserMessageOfContentBlockParams(results)
                    .apply { if (search.exhausted) toolChoice(BetaToolChoiceNone.builder().build()) }.build()
            }
            if (text.isBlank()) throw SummaryException(Strings.emptyResponse)
            emit(SummaryEvent.Done(text.trim(), input, output))
        } catch (e: UnauthorizedException) {
            throw SummaryException(Strings.badKey, e)
        } catch (e: PermissionDeniedException) {
            throw SummaryException(Strings.modelDenied(model), e)
        } catch (e: RateLimitException) {
            throw SummaryException(Strings.rateLimited, e)
        } catch (e: AnthropicServiceException) {
            throw SummaryException(Strings.apiError(e.statusCode(), e.message), e)
        } catch (e: AnthropicIoException) {
            throw SummaryException(Strings.offline, e)
        } finally {
            client.close()
        }
    }

    private companion object {
        val FALLBACK = Regex("claude-(opus-5(-5|-6)?|sonnet-5-[56]|fable-5-[12])")

        val SEARCH = tool(SearchTool.NAME, SearchTool.DESCRIPTION, "query", "string", SearchTool.QUERY)
        val READ = tool(SearchTool.READ, SearchTool.READ_DESCRIPTION, "number", "integer", SearchTool.NUMBER)

        fun tool(name: String, description: String, argument: String, type: String, about: String): BetaTool {
            val properties = BetaTool.InputSchema.Properties.builder()
                .putAdditionalProperty(argument, JsonValue.from(mapOf("type" to type, "description" to about))).build()
            return BetaTool.builder().name(name).description(description)
                .inputSchema(BetaTool.InputSchema.builder().properties(properties).required(listOf(argument)).build()).build()
        }
    }
}
