package yenru0.yrkaier.nue.namu.ai

import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.search.SearchEndpoint
import yenru0.yrkaier.nue.namu.search.SearchTool
import yenru0.yrkaier.nue.namu.search.WebSource

class SummarizerTest {
    private val server = MockWebServer()
    private var status = 200
    private var contentType = "text/event-stream"
    private var response = ""
    private var requestBody = ""
    private var path: String? = null
    private var auth: String? = null
    private var betaHeader: String? = null

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requestBody = request.body.readUtf8()
                path = request.path
                auth = request.getHeader("Authorization")
                betaHeader = request.getHeader("anthropic-beta")
                return MockResponse().setResponseCode(status).setHeader("content-type", contentType).setBody(response)
            }
        }
        server.start()
    }

    @After fun stop() = server.shutdown()

    private fun run(model: String = "claude-opus-5-6", kind: ApiKind = ApiKind.ANTHROPIC) = runBlocking {
        val base = server.url(if (kind == ApiKind.OPENAI) "/v1" else "/").toString()
        Summarizer.summarize(Provider("p", kind, base, "test"), model, "리눅스", "본문입니다").filter { it !is SummaryEvent.Tokens }.toList()
    }

    private fun sse(vararg events: String) = events.joinToString("") {
        val type = Regex("\"type\":\"([^\"]+)\"").find(it)!!.groupValues[1]
        "event: $type\ndata: $it\n\n"
    }

    private val start = """{"type":"message_start","message":{"id":"m","type":"message","role":"assistant","model":"claude-opus-5-6","content":[],"stop_reason":null,"stop_sequence":null,"usage":{"input_tokens":12,"output_tokens":1}}}"""
    private fun end(reason: String) =
        """{"type":"message_delta","delta":{"stop_reason":"$reason","stop_sequence":null},"usage":{"output_tokens":7}}"""
    private val stop = """{"type":"message_stop"}"""
    private fun delta(text: String) =
        """{"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"$text"}}"""

    @Test fun streamsAndFinishes() {
        response = sse(
            start,
            """{"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}""",
            delta("리눅스는 "), delta("커널이다."),
            """{"type":"content_block_stop","index":0}""",
            end("end_turn"), stop,
        )
        assertEquals(
            listOf(
                SummaryEvent.Delta("리눅스는 "), SummaryEvent.Delta("커널이다."),
                SummaryEvent.Done("리눅스는 커널이다.", 12, 7),
            ),
            run(),
        )
        assertTrue(requestBody.contains("claude-opus-5-6") && requestBody.contains("본문입니다"))
        assertTrue(requestBody.contains("\"fallbacks\":\"default\""))
        assertTrue(betaHeader!!.contains("server-side-fallback"))
    }

    @Test fun haikuSendsNoFallback() {
        response = sse(start, end("refusal"), stop)
        val e = assertThrows(SummaryException::class.java) { run("claude-haiku-5-5") }
        assertTrue(e.message!!.contains("거절"))
        assertFalse(requestBody.contains("fallbacks"))
    }

    @Test fun invalidKey() {
        status = 401
        contentType = "application/json"
        response = """{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"""
        val e = assertThrows(SummaryException::class.java) { run() }
        assertTrue(e.message!!.contains("API 키"))
    }

    @Test fun truncatedStream() {
        response = sse(start)
        assertTrue(assertThrows(SummaryException::class.java) { run() }.message!!.contains("끊겼습니다"))
        response = ""
        assertTrue(assertThrows(SummaryException::class.java) { run() }.message!!.contains("끊겼습니다"))
    }

    private fun chunk(delta: String, finish: String = "null") = "data: {\"choices\":[{\"index\":0,\"delta\":$delta,\"finish_reason\":$finish}]}\n\n"

    @Test fun openAiCompatible() {
        response = chunk("""{"role":"assistant","content":null,"reasoning_content":"생각"}""") + ": keep-alive\n\n" +
            chunk("""{"content":"리눅스는 "}""") + chunk("""{"content":"커널이다."}""") + chunk("{}", "\"stop\"") +
            "data: {\"choices\":[],\"usage\":{\"prompt_tokens\":12,\"completion_tokens\":7}}\n\ndata: [DONE]\n\n"
        assertEquals(
            listOf(SummaryEvent.Delta("리눅스는 "), SummaryEvent.Delta("커널이다."), SummaryEvent.Done("리눅스는 커널이다.", 12, 7)),
            run("qwen-max", ApiKind.OPENAI),
        )
        assertEquals("/v1/chat/completions", path)
        assertEquals("Bearer test", auth)
        assertTrue(requestBody.contains("\"model\":\"qwen-max\"") && requestBody.contains("본문입니다"))
    }

    @Test fun openAiErrors() {
        response = chunk("""{"content":"리눅스는 "}""")
        assertTrue(assertThrows(SummaryException::class.java) { run("m", ApiKind.OPENAI) }.message!!.contains("끊겼습니다"))
        status = 404
        response = """{"error":{"message":"model not found"}}"""
        assertTrue(assertThrows(SummaryException::class.java) { run("m", ApiKind.OPENAI) }.message!!.contains("model not found"))
        status = 200
        response = "<html>"
        assertThrows(SummaryException::class.java) { run("m", ApiKind.OPENAI) }
    }

    @Test fun listsModels() {
        contentType = "application/json"
        response = """{"object":"list","data":[{"id":"qwen-max"},{"id":"models/gemini"}]}"""
        val provider = Provider("p", ApiKind.OPENAI, server.url("/v1/").toString(), "test")
        assertEquals(listOf("gemini", "qwen-max"), runBlocking { listModels(provider) })
        assertEquals("/v1/models", path)
    }

    @Test fun cardsAskForA2ui() {
        response = chunk("""{"content":"x"}""", "\"stop\"")
        val provider = Provider("p", ApiKind.OPENAI, server.url("/v1").toString(), "test")
        runBlocking { Summarizer.summarize(provider, "m", "리눅스", "본문입니다", listOf("커널")).filter { it !is SummaryEvent.Tokens }.toList() }
        assertTrue(requestBody.contains("createSurface") && requestBody.contains("<links>\\n커널"))
        run("m", ApiKind.OPENAI)
        assertFalse(requestBody.contains("createSurface") || requestBody.contains("links"))
    }

    private fun withSearch(vararg responses: MockResponse, kind: ApiKind = ApiKind.OPENAI, check: (List<SummaryEvent>, SearchTool, List<String>) -> Unit) {
        val model = MockWebServer().apply { responses.forEach(::enqueue); start() }
        val web = MockWebServer().apply { repeat(5) { enqueue(MockResponse().setBody("""[{"title":"뉴스","url":"https://n.kr/1","body":"새 소식"}]""")) }; start() }
        val tool = SearchTool(listOf("검색" to SearchEndpoint(web.url("/").toString())))
        val base = model.url(if (kind == ApiKind.OPENAI) "/v1" else "/").toString()
        val events = runBlocking { Summarizer.summarize(Provider("p", kind, base, "test"), "claude-haiku-5-5", "리눅스", "본문입니다", null, tool).filter { it !is SummaryEvent.Tokens }.toList() }
        check(events, tool, List(model.requestCount) { model.takeRequest().body.readUtf8() })
        model.shutdown()
        web.shutdown()
    }

    private fun reply(body: String, code: Int = 200) = MockResponse().setResponseCode(code)
        .setHeader("content-type", if (code == 200) "text/event-stream" else "application/json").setBody(body)

    @Test fun modelSearchesThroughTool() = withSearch(
        reply(
            chunk("""{"content":"찾아보겠습니다.","reasoning_content":"흠"}""") +
                chunk("""{"tool_calls":[{"index":0,"id":"c1","type":"function","function":{"name":"web_search","arguments":""}}]}""") +
                chunk("""{"tool_calls":[{"index":0,"function":{"arguments":"{\"query\":"}}]}""") +
                chunk("""{"tool_calls":[{"index":0,"function":{"arguments":"\"리눅스 7\"}"}}]}""") + chunk("{}", "\"tool_calls\""),
        ),
        reply(chunk("""{"content":"커널이다. [1]"}""", "\"stop\"")),
    ) { events, tool, requests ->
        assertEquals(
            listOf(
                SummaryEvent.Delta("찾아보겠습니다."), SummaryEvent.Searching("리눅스 7", ""),
                SummaryEvent.Delta("커널이다. [1]"), SummaryEvent.Done("커널이다. [1]", 0, 0),
            ),
            events,
        )
        assertEquals(listOf(WebSource("뉴스", "https://n.kr/1")), tool.sources)
        assertTrue(requests[0].contains("\"tools\"") && requests[0].contains("web_search로"))
        assertTrue(requests[1].contains("새 소식") && requests[1].contains("\"tool_call_id\":\"c1\"") && requests[1].contains("\"reasoning_content\":\"흠\""))
    }

    @Test fun returnsGeminiSignature() = withSearch(
        reply(
            chunk("""{"tool_calls":[{"index":0,"id":"a","type":"function","extra_content":{"google":{"thought_signature":"SIG"}},"function":{"name":"web_search","arguments":"{\"query\":\"가\"}"}}]}""") +
                chunk("""{"tool_calls":[{"index":0,"id":"b","type":"function","function":{"name":"web_search","arguments":"{\"query\":\"나\"}"}}]}""", "\"tool_calls\""),
        ),
        reply(chunk("""{"content":"끝"}""", "\"stop\"")),
    ) { events, _, requests ->
        assertEquals(listOf("가", "나"), events.filterIsInstance<SummaryEvent.Searching>().map { it.query })
        assertTrue(requests[1].contains("\"thought_signature\":\"SIG\"") && requests[1].contains("\"tool_call_id\":\"b\""))
    }

    @Test fun fixesGeminiAddress() {
        for (path in listOf("", "/v1beta", "/v1", "/v1beta/openai/")) {
            assertEquals("https://generativelanguage.googleapis.com/v1beta/openai", Provider("g", ApiKind.OPENAI, "https://generativelanguage.googleapis.com$path").address)
        }
    }

    @Test fun fallsBackWithoutToolSupport() = withSearch(
        reply("""{"error":{"message":"No endpoints found that support tool use"}}""", 404),
        reply(chunk("""{"content":"커널이다."}""", "\"stop\"")),
    ) { events, tool, requests ->
        assertEquals(SummaryEvent.Done("커널이다.", 0, 0), events.last())
        assertTrue(tool.unsupported)
        assertFalse(requests[1].contains("web_search"))
    }

    @Test fun stopsSearchingAtLimit() {
        val call = reply(chunk("""{"tool_calls":[{"index":0,"id":"c","function":{"name":"web_search","arguments":"{\"query\":\"가\"}"}}]}""", "\"tool_calls\""))
        withSearch(call, call, call, reply(chunk("""{"content":"끝"}""", "\"stop\""))) { events, tool, requests ->
            assertEquals(SearchTool.MAX, tool.count)
            assertEquals(SummaryEvent.Done("끝", 0, 0), events.last())
            assertTrue(requests.last().contains("\"tool_choice\":\"none\""))
        }
    }

    @Test fun claudeSearchesThroughTool() = withSearch(
        reply(
            sse(
                start,
                """{"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"t1","name":"web_search","input":{}}}""",
                """{"type":"content_block_delta","index":0,"delta":{"type":"input_json_delta","partial_json":"{\"query\":\"리눅스 7\"}"}}""",
                """{"type":"content_block_stop","index":0}""", end("tool_use"), stop,
            ),
        ),
        reply(
            sse(
                start, """{"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}""", delta("커널이다."),
                """{"type":"content_block_stop","index":0}""", end("end_turn"), stop,
            ),
        ),
        kind = ApiKind.ANTHROPIC,
    ) { events, _, requests ->
        assertEquals(
            listOf(SummaryEvent.Searching("리눅스 7", ""), SummaryEvent.Delta("커널이다."), SummaryEvent.Done("커널이다.", 24, 14)), events,
        )
        assertTrue(requests[1].contains("새 소식") && requests[1].contains("\"tool_use_id\":\"t1\""))
    }

    @Test fun researchPlansSearchesAndReads() {
        val model = MockWebServer().apply {
            enqueue(reply(chunk("""{"content":"1. 최근 상황 | 리눅스 7\n2. 비판 | \"리눅스 비판\"\n잡담"}""", "\"stop\"")))
            enqueue(reply(chunk("""{"tool_calls":[{"index":0,"id":"c","function":{"name":"read_result","arguments":"{\"number\":1}"}}]}""", "\"tool_calls\"")))
            enqueue(reply(chunk("""{"content":"새 사실. [1]"}""", "\"stop\"")))
            start()
        }
        val web = MockWebServer().apply {
            enqueue(MockResponse().setBody("""[{"title":"뉴스","url":"https://n.kr/1","body":"발췌"},{"title":"구글","url":"https://news.google.com/a","body":"제목뿐"}]"""))
            enqueue(MockResponse().setBody("""[{"title":"뉴스","url":"https://n.kr/1","body":"발췌"}]"""))
            start()
        }
        val tool = SearchTool(listOf("검색" to SearchEndpoint(web.url("/").toString())), searches = 9, pages = 12, maxCalls = 7) { "본문입니다. ".repeat(40) }
        val events = runBlocking {
            Summarizer.research(Provider("p", ApiKind.OPENAI, model.url("/v1").toString(), "test"), "m", "리눅스", "본문", listOf("커널"), tool)
                .filter { it !is SummaryEvent.Tokens }.toList()
        }
        assertEquals(
            listOf(SummaryEvent.Searching("리눅스 7", ""), SummaryEvent.Searching("리눅스 비판", ""), SummaryEvent.Reading("뉴스", ""), SummaryEvent.Reading("뉴스", ""),
                SummaryEvent.Delta("새 사실. [1]"), SummaryEvent.Done("새 사실. [1]", 0, 0)),
            events,
        )
        val requests = List(3) { model.takeRequest().body.readUtf8() }
        assertFalse(requests[0].contains("\"tools\""))
        assertTrue(requests[1].contains("KeyPoints") && requests[1].contains("[2] 구글") && requests[1].contains("본문입니다. 본문입니다."))
        assertTrue(requests[2].contains("이미 읽은 결과입니다"))
        assertEquals(listOf(2, 2, 1), listOf(tool.sources.size, tool.count, tool.pageCount))
        assertEquals(listOf("가", "가 최근", "가 배경 이유"), Summarizer.queries("모르겠습니다", "가"))
        model.shutdown(); web.shutdown()
    }

    @Test fun metersTokens() {
        val meter = TokenMeter()
        assertEquals(SummaryEvent.Tokens(5, 0), meter.start("abcd" + "가나다라마"))
        assertEquals(SummaryEvent.Tokens(5, 4), meter.receive("가나다라마"))
        assertEquals(null, meter.receive("abcd"))
        assertEquals(SummaryEvent.Tokens(5, 5), meter.finish(0, 0))
        assertEquals(SummaryEvent.Tokens(6, 5), meter.start("abcd"))
        assertEquals(SummaryEvent.Tokens(105, 25), meter.finish(100, 20))
        assertEquals("3초 · ↑ 12.3k · ↓ 456 토큰", Strings.liveUsage(3, 12_345, 456))
    }
}
