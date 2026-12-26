package yenru0.yrkaier.nue.namu.search

import java.io.IOException
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WebSearchTest {
    private fun one(body: String) = SearchParser.parse(body).single().let { listOf(it.title, it.url, it.text) }

    @Test fun readsManyFormats() {
        val expected = listOf("제목", "https://a.kr/1", "본문 & 글")
        assertEquals(expected, one("""{"results":[{"title":"제목","href":"https://a.kr/1","body":"본문 &amp; 글"}]}"""))
        assertEquals(expected, one("""[{"title":"제목","href":"https://a.kr/1","body":"본문 & 글"}]"""))
        assertEquals(expected, one("""{"query":"q","results":[{"url":"https://a.kr/1","title":"제목","content":"본문 & 글","publishedDate":null}],"infoboxes":[]}"""))
        assertEquals(expected, one("""{"web":{"results":[{"title":"제목","url":"https://a.kr/1","description":"<b>본문</b> &amp; 글","profile":{"name":"a","url":"https://a.kr"}}]}}"""))
        assertEquals(
            listOf("제목", "https://a.kr/1", "Sat, 26 Dec 2026 | 신문"),
            one("<?xml version=\"1.0\"?><rss><channel><title>x</title><item><title>제목</title><link>https://a.kr/1</link><pubDate>Sat, 26 Dec 2026</pubDate><description>&lt;a href=\"https://a.kr\"&gt;제목&lt;/a&gt;&amp;nbsp;신문</description></item></channel></rss>"),
        )
        assertThrows(IOException::class.java) { SearchParser.parse("not json") }
        assertEquals(0, SearchParser.parse("""{"results":[]}""").size)
    }

    @Test fun acceptsHttpOnlyAtHome() {
        for (url in listOf("https://s.kr/search?q={query}", "http://192.168.0.5:8000/search/text?query={query}", "http://100.100.1.1/", "http://pc.local:80/")) assertTrue(url, SearchEndpoint.isValidUrl(url))
        for (url in listOf("http://s.kr/?q={query}", "http://192.168.evil.com/", "http://8.8.8.8/", "ftp://192.168.0.1/", "abc", "")) assertFalse(url, SearchEndpoint.isValidUrl(url))
    }

    @Test fun sendsQueryAndKey() {
        val server = MockWebServer().apply { repeat(3) { enqueue(MockResponse().setBody("[]")) }; start() }
        SearchEndpoint(server.url("/s").toString() + "?q={query}&f=json").search("가 나")
        server.takeRequest().let { assertEquals("GET", it.method); assertEquals("/s?q=%EA%B0%80+%EB%82%98&f=json", it.path); assertEquals(null, it.getHeader("Authorization")) }
        SearchEndpoint(server.url("/s").toString(), "k").search("가")
        server.takeRequest().let { assertEquals("{\"query\":\"가\"}", it.body.readUtf8()); assertEquals("Bearer k", it.getHeader("Authorization")) }
        SearchEndpoint(server.url("/s").toString(), "X-Token: k").search("가")
        assertEquals("k", server.takeRequest().getHeader("X-Token"))
        server.shutdown()
    }

    @Test fun buildsKnownServers() {
        assertEquals(SearchEndpoint("https://api.tavily.com/search", "X-Tavily-Access-Mode: keyless"), SearchChoice(SearchKind.TAVILY).endpoint)
        assertEquals("tvly-1", SearchChoice(SearchKind.TAVILY, key = "tvly-1").endpoint.key)
        assertEquals("http://192.168.0.2:8000/search/text?query={query}&region=kr-kr", SearchChoice(SearchKind.DDGS, "http://192.168.0.2:8000/").endpoint.url)
        assertFalse(SearchChoice(SearchKind.SEARXNG).ready)
        for (kind in SearchKind.entries) if (!kind.needsAddress) assertTrue(kind.name, SearchEndpoint.isValidUrl(SearchChoice(kind).endpoint.url))
    }

    @Test fun readsDuckDuckGo() {
        fun result(kind: String, target: String) = """<div class="result results_links $kind"><h2><a rel="nofollow" class="result__a" href="$target">제<b>목</b></a></h2>
            <span>&nbsp; 2026-10-18T00:00:00.0000000</span><a class="result__snippet" href="$target">본문 &amp; <b>글</b></a></div>"""
        val page = "<!DOCTYPE html PUBLIC>\n<html>" + result("result--ad", "//duckduckgo.com/y.js?ad=1") +
            result("web-result", "//duckduckgo.com/l/?uddg=https%3A%2F%2Fnamu.wiki%2Fw%2FLinux&amp;rut=1") +
            result("web-result", "//duckduckgo.com/l/?uddg=https%3A%2F%2Fa.kr%2F1%3Fx%3D%25EC&amp;rut=1") + "</html>"
        assertEquals(listOf("제목", "https://a.kr/1?x=%EC", "2026-10-18 | 본문 & 글"), one(page))
        assertThrows(IOException::class.java) { SearchParser.parse("<!DOCTYPE html><html><div class=\"anomaly-modal\"></div></html>") }
        assertEquals(0, SearchParser.parse("<!DOCTYPE html><html>없음</html>").size)
    }

    @Test fun searchesSeveralAtOnce() {
        fun item(n: Int) = """{"title":"글$n","url":"https://a.kr/$n","body":"내용"}"""
        fun server(vararg responses: MockResponse) = MockWebServer().apply { responses.forEach(::enqueue); start() }
        val ok = { body: String -> MockResponse().setBody(body) }
        val a = server(ok("[${item(1)},${item(2)}]"), ok("[${item(4)}]"), MockResponse().setResponseCode(500))
        val b = server(ok("[${item(1)},${item(3)}]"), MockResponse().setResponseCode(429), MockResponse().setResponseCode(429))
        val tool = SearchTool(listOf("가" to SearchEndpoint(a.url("/").toString()), "나" to SearchEndpoint(b.url("/").toString())))
        tool.run("q")
        assertEquals(listOf("글1", "글2", "글3"), tool.sources.map { it.title })
        assertEquals(null, tool.error)
        assertTrue(tool.run("q").startsWith("[4] 글4"))
        assertEquals("나 HTTP 429", tool.error)
        assertTrue(tool.run("q").startsWith("검색하지 못했습니다"))
        assertEquals("가 HTTP 500, 나 HTTP 429", tool.error)
        a.shutdown(); b.shutdown()
    }

    @Test fun readsPageText() {
        assertThrows(IOException::class.java) { WebPage.read("https://n.news.naver.com/1") }
        val long = "본문 문장입니다. ".repeat(50).trim()
        assertEquals(long, WebPage.text("<html><head><title>x</title></head><body><nav>메뉴</nav><article><h1>제목</h1><p>$long</p><script>a<b</script></article><footer>꼬리</footer></body></html>"))
        assertEquals("글", WebPage.text("<body><ins\ndata-ad-slot=\"1\"\n</ins><p>글</p></body>").lines().last())
        assertFalse(WebPage.text("<body><p>글</p>\ndata-ad-slot=\"1\"</body>").contains("data-ad"))
        assertEquals("가 & 나\n다", WebPage.text("<body><!-- <p>숨김</p> --><p>가 &amp; <b>나</b></p><div>다</div></body>"))
        assertEquals("<meta charset=\"euc-kr\">한글", WebPage.decode("<meta charset=\"euc-kr\">한글".toByteArray(charset("EUC-KR")), "text/html"))
        for (url in listOf("http://a.kr/", "https://192.168.0.1/", "https://localhost/")) assertThrows(IOException::class.java) { WebPage.read(url) }
    }

    @Test fun removesMarksAndCollectsSources() {
        val sources = List(3) { WebSource("글$it", "https://a.kr/$it") }
        val marks = Citations(sources)
        assertEquals("가 나 다", marks.apply("가 [3] 나 [1, 3] 다 [7]"))
        assertEquals(" [1991]", marks.apply("[2][3] [1991]"))
        assertEquals(listOf(sources[2], sources[0], sources[1]), marks.used)
    }

    @Test fun choosesPagesToRead() {
        val sources = listOf("https://a.kr/1", "https://news.google.com/x", "https://a.kr/2", "https://a.kr/3", "https://b.kr/1", "https://n.news.naver.com/1", "http://c.kr/")
            .mapIndexed { i, url -> WebSource("$i", url) }
        assertEquals(listOf(1, 5, 3), SearchTool.choose(listOf(listOf(1, 2, 3), listOf(5, 1, 4), listOf(6, 7)), sources, 8))
        assertEquals(listOf(1), SearchTool.choose(listOf(listOf(1, 3)), sources, 1))
    }
}
