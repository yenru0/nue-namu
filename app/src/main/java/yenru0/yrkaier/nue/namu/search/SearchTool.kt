package yenru0.yrkaier.nue.namu.search

import java.net.URI
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class SearchTool(
    private val engines: List<Pair<String, SearchEndpoint>>, val searches: Int = MAX, val pages: Int = 0,
    private val maxCalls: Int = searches + pages, private val read: (String) -> String = WebPage::read,
) {
    val sources = ArrayList<WebSource>()
    private val excerpts = ArrayList<String>()
    private val refused = HashMap<String, String>()
    private val texts = HashMap<Int, String>()
    var count = 0
        private set
    var pageCount = 0
        private set
    private var opened = 0
    var error: String? = null
        private set
    private var calls = 0

    val exhausted get() = count >= searches && opened >= pages || calls >= maxCalls

    var unsupported = false

    fun pageTitle(name: String, number: Int): String? = if (name == READ) sources.getOrNull(number - 1)?.title.orEmpty() else null

    fun call(name: String, query: String, number: Int): String {
        calls++
        return if (name == READ) open(number) else run(query)
    }

    private fun open(number: Int): String {
        val source = sources.getOrNull(number - 1) ?: return "없는 번호입니다."
        if (number in texts) return "이미 읽은 결과입니다."
        if (opened >= pages) return "읽기 한도를 넘었습니다. 지금까지 찾은 내용으로 답하세요."
        val text = load(listOf(number)).getValue(number)
        return if (text.isEmpty()) "이 페이지는 읽지 못했습니다. 다른 결과를 쓰세요." else "[$number] ${source.title}\n$text"
    }

    fun load(numbers: List<Int>): Map<Int, String> {
        val chosen = numbers.filter { it !in texts }.take(pages - opened)
        opened += chosen.size
        val found = parallel(chosen) { number -> runCatching { read(sources[number - 1].url) }.getOrDefault("").takeIf { it.length >= 200 }.orEmpty() }
        texts += chosen.zip(found)
        pageCount += found.count { it.isNotEmpty() }
        return numbers.associateWith { texts[it].orEmpty() }
    }

    fun run(query: String): String {
        if (query.isBlank()) return "검색어가 비어 있습니다."
        if (count >= searches) return "검색 한도를 넘었습니다. 지금까지 찾은 내용으로 답하세요."
        val before = sources.size
        val numbers = find(query) ?: return "검색하지 못했습니다. 검색 없이 답하세요."
        if (numbers.isEmpty()) return "결과가 없습니다."
        val fresh = numbers.filter { it > before }
        if (fresh.isEmpty()) return "모두 앞에서 본 결과입니다(${numbers.joinToString("") { "[$it]" }}). 전혀 다른 검색어를 쓰세요."
        return fresh.joinToString("\n\n", transform = ::describe)
    }

    fun find(query: String): List<Int>? {
        count++
        val asked = engines.filter { it.first !in refused }
        if (asked.isEmpty()) return null
        val found = parallel(asked) { (_, endpoint) -> runCatching { endpoint.search(query.trim().take(200)) } }
        val failed = HashMap<String, String>()
        found.forEachIndexed { i, result -> result.exceptionOrNull()?.let { failed[asked[i].first] = it.message ?: it.javaClass.simpleName } }
        refused += failed.filterValues(REFUSED::containsMatchIn)
        val all = refused + failed
        if (all.isNotEmpty()) error = engines.mapNotNull { (name) -> all[name]?.let { "$name $it" } }.joinToString(", ")
        if (failed.size == asked.size) return null
        return merge(found.map { it.getOrDefault(emptyList()) }).map { result ->
            val known = sources.indexOfFirst { it.url == result.url || it.title == result.title }
            if (known >= 0) known + 1 else {
                sources += WebSource(result.title, result.url)
                excerpts += result.text
                sources.size
            }
        }
    }

    private fun describe(number: Int) = sources[number - 1].let { "[$number] ${it.title}\n${it.url}\n${excerpts[number - 1]}" }

    fun evidence(): String {
        val (read, rest) = sources.indices.map { it + 1 }.partition { !texts[it].isNullOrEmpty() }
        return "본문을 읽은 자료:\n\n" + read.joinToString("\n\n") { "[$it] ${sources[it - 1].title}\n${sources[it - 1].url}\n${texts[it]}" } +
            "\n\n발췌만 있는 자료:\n\n" + rest.joinToString("\n\n", transform = ::describe)
    }

    private fun <T, R> parallel(items: List<T>, work: (T) -> R): List<R> {
        if (items.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(minOf(items.size, 5))
        try {
            return items.map { pool.submit(Callable { work(it) }) }.map { it.get() }
        } finally {
            pool.shutdownNow()
        }
    }

    companion object {
        private val REFUSED = Regex("HTTP (202|403|429)\\b")
        private const val LIMIT = 10

        internal fun merge(lists: List<List<SearchResult>>): List<SearchResult> =
            (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
                .distinctBy { it.url }.distinctBy { it.title }.take(LIMIT)

        internal fun choose(results: List<List<Int>>, sources: List<WebSource>, limit: Int): List<Int> {
            val hosts = HashMap<String, Int>()
            return (0 until (results.maxOfOrNull { it.size } ?: 0)).flatMap { i -> results.mapNotNull { it.getOrNull(i) } }.distinct()
                .filter { WebPage.isReadable(sources[it - 1].url) }
                .filter { hosts.merge(URI(sources[it - 1].url).host, 1, Int::plus)!! <= 2 }.take(limit)
        }

        const val NAME = "web_search"
        const val DESCRIPTION = "웹을 검색해 번호가 붙은 결과(제목, 주소, 발췌)를 돌려준다."
        const val QUERY = "짧은 검색어"
        const val MAX = 3
        const val READ = "read_result"
        const val READ_DESCRIPTION = "검색 결과의 번호를 받아 그 페이지의 본문을 돌려준다."
        const val NUMBER = "검색 결과 번호"
    }
}
