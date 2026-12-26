package yenru0.yrkaier.nue.namu.ai

import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.search.SearchTool

private class HttpException(val code: Int, message: String) : SummaryException(message)

internal class OpenAiClient(private val provider: Provider, private val model: String) : ChatClient {
    override fun chat(request: ChatRequest): Flow<SummaryEvent> = channelFlow {
        try {
            val message = { role: String, text: String -> JSONObject().put("role", role).put("content", text) }
            var tool = request.search
            val meter = TokenMeter()
            val history = ArrayList<JSONObject>()
            var text = ""
            var input = 0L
            var output = 0L
            while (true) {
                val body = JSONObject().put("model", model).put("stream", true)
                    .put("stream_options", JSONObject().put("include_usage", true))
                    .put("messages", JSONArray(listOf(message("system", if (tool != null) request.searchSystem else request.system), message("user", request.prompt)) + history))
                if (tool != null) {
                    body.put("tools", JSONArray(listOfNotNull(SEARCH, READ.takeIf { tool.pages > 0 })))
                    if (tool.exhausted) body.put("tool_choice", "none")
                }
                val turn = try {
                    turn(body, meter)
                } catch (e: HttpException) {
                    if (tool == null || history.isNotEmpty() || e.code !in setOf(400, 404, 422)) throw e
                    tool.unsupported = true
                    tool = null
                    continue
                }
                text += turn.text.toString()
                input += turn.input
                output += turn.output
                if (tool == null || turn.calls.isEmpty() || tool.exhausted) break

                history += message("assistant", turn.text.toString()).apply { if (turn.text.isEmpty()) put("content", JSONObject.NULL) }.put("tool_calls", JSONArray(turn.calls.map {
                    JSONObject().put("id", it.id).put("type", "function")
                        .put("function", JSONObject().put("name", it.name).put("arguments", it.arguments.toString()))
                        .putOpt("extra_content", it.extra) // Gemini는 서명을 돌려받지 못하면 거절한다
                })).apply { if (turn.reasoning.isNotEmpty()) put("reasoning_content", turn.reasoning.toString()) } // DeepSeek은 돌려받지 못하면 거절한다
                text = keptCards(text)
                for (call in turn.calls) {
                    val arguments = runCatching { JSONObject(call.arguments.toString()) }.getOrDefault(JSONObject())
                    val query = arguments.optString("query")
                    val number = arguments.optInt("number")
                    send(tool.started(call.name, query, number, text))
                    history += message("tool", tool.call(call.name, query, number)).put("tool_call_id", call.id)
                }
            }
            if (text.isBlank()) throw SummaryException(Strings.emptyResponse)
            send(SummaryEvent.Done(text.trim(), input, output))
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw SummaryException(Strings.connectFailed(provider.baseUrl), e)
        } catch (e: JSONException) {
            throw SummaryException(Strings.unknownResponse, e)
        }
    }

    private suspend fun ProducerScope<SummaryEvent>.turn(body: JSONObject, meter: TokenMeter): Turn {
        send(meter.start(body.getJSONArray("messages").let { a -> List(a.length()) { a.getJSONObject(it).optString("content") } }.joinToString("")))
        val connection = openConnection(provider, "/chat/completions")
        // 읽기는 취소에 반응하지 않으므로, 취소되면 연결을 끊어 깨운다.
        val watcher = launch { try { awaitCancellation() } finally { connection.disconnect() } }
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = connection.responseCode
            if (code != 200) {
                throw HttpException(code, httpError(code, connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty(), model))
            }

            val turn = Turn()
            connection.inputStream.bufferedReader().use { reader ->
                for (line in reader.lineSequence()) {
                    val data = line.takeIf { it.startsWith("data:") }?.removePrefix("data:")?.trim() ?: continue
                    if (data == "[DONE]") break
                    val event = JSONObject(data)
                    if (event.optJSONObject("error") != null) throw SummaryException(Strings.apiError(errorDetail(data)))
                    val delta = turn.read(event) ?: continue
                    if (delta.text.isNotEmpty()) send(SummaryEvent.Delta(delta.text))
                    meter.receive(delta.text + delta.unseen)?.let { send(it) }
                }
            }
            send(meter.finish(turn.input, turn.output))
            when (turn.finish) {
                null, "" -> throw SummaryException(Strings.truncated)
                "length" -> throw SummaryException(Strings.tooLong)
                "content_filter" -> throw SummaryException(Strings.refused)
            }
            return turn
        } finally {
            watcher.cancel()
        }
    }

    private class Call(val index: Int, var id: String, var name: String = "", val arguments: StringBuilder = StringBuilder(), var extra: JSONObject? = null)

    private class Delta(val text: String, val unseen: String)

    private class Turn {
        val text = StringBuilder()
        val reasoning = StringBuilder()
        val calls = ArrayList<Call>()
        var finish: String? = null
        var input = 0L
        var output = 0L

        fun read(event: JSONObject): Delta? {
            event.optJSONObject("usage")?.let { input = it.optLong("prompt_tokens"); output = it.optLong("completion_tokens") }
            val choice = event.optJSONArray("choices")?.optJSONObject(0) ?: return null
            choice.string("finish_reason")?.let { finish = it }
            val delta = choice.optJSONObject("delta") ?: return null
            val part = delta.string("content").orEmpty()
            text.append(part)
            reasoning.append(delta.string("reasoning_content").orEmpty())
            val thought = delta.string("reasoning_content") ?: delta.string("reasoning").orEmpty()
            return Delta(part, thought + readCalls(delta.optJSONArray("tool_calls")))
        }

        private fun readCalls(pieces: JSONArray?): String {
            val received = StringBuilder()
            for (i in 0 until (pieces?.length() ?: 0)) {
                val piece = pieces!!.getJSONObject(i)
                val index = piece.optInt("index", i)
                val id = piece.string("id").orEmpty()
                val call = calls.lastOrNull { it.index == index && (id.isEmpty() || it.id.isEmpty() || it.id == id) } ?: Call(index, id).also(calls::add)
                if (id.isNotEmpty()) call.id = id
                piece.optJSONObject("extra_content")?.let { call.extra = it }
                val function = piece.optJSONObject("function") ?: continue
                function.string("name")?.let { if (it.isNotEmpty()) call.name = it }
                val arguments = function.string("arguments").orEmpty()
                call.arguments.append(arguments)
                received.append(arguments)
            }
            return received.toString()
        }

        private fun JSONObject.string(name: String): String? = if (isNull(name)) null else get(name).toString()
    }

    private companion object {
        val SEARCH = tool(SearchTool.NAME, SearchTool.DESCRIPTION, "query", "string", SearchTool.QUERY)
        val READ = tool(SearchTool.READ, SearchTool.READ_DESCRIPTION, "number", "integer", SearchTool.NUMBER)

        fun tool(name: String, description: String, argument: String, type: String, about: String): JSONObject {
            val properties = JSONObject().put(argument, JSONObject().put("type", type).put("description", about))
            val parameters = JSONObject().put("type", "object").put("properties", properties).put("required", JSONArray(listOf(argument)))
            return JSONObject().put("type", "function")
                .put("function", JSONObject().put("name", name).put("description", description).put("parameters", parameters))
        }
    }
}
