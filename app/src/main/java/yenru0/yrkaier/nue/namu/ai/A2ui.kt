package yenru0.yrkaier.nue.namu.ai

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.search.Citations
import yenru0.yrkaier.nue.namu.search.WebSource

sealed interface SummaryCard {
    data class Overview(val text: String) : SummaryCard
    data class KeyPoints(val title: String, val items: List<String>) : SummaryCard
    data class Timeline(val items: List<Pair<String, String>>) : SummaryCard
    data class Table(val title: String, val columns: List<String>, val rows: List<List<String>>) : SummaryCard
    data class Spoiler(val text: String) : SummaryCard
    data class Web(val items: List<Pair<String, WebSource?>>) : SummaryCard
    data class Sources(val items: List<WebSource>) : SummaryCard
    data class Related(val titles: List<String>) : SummaryCard
}

object A2ui {
    const val PROMPT = """형식:
화면을 A2UI v0.9.1 메시지로 출력합니다. 한 줄에 완결된 JSON 객체 하나씩(JSONL) 쓰고, JSON 밖의 글이나 코드 블록 표시(```)는 쓰지 않습니다.
첫 줄에서 화면을 만들고, 둘째 줄에서 root를 보내고, 그다음부터 카드를 한 줄에 하나씩 보냅니다.
{"version":"v0.9.1","createSurface":{"surfaceId":"s","catalogId":"nue-namu/summary/v1"}}
{"version":"v0.9.1","updateComponents":{"surfaceId":"s","components":[{"id":"root","component":"Column","children":["a","b"]}]}}
{"version":"v0.9.1","updateComponents":{"surfaceId":"s","components":[{"id":"a","component":"Overview","text":"…"}]}}

카드로 쓸 수 있는 component:
- Overview: {"text":"대상이 무엇인지 두 문장 이내"}. 반드시 맨 앞에 하나만 씁니다.
- KeyPoints: {"title":"짧은 제목","items":["한두 문장", …]}. 핵심 내용입니다. 반드시 넣고, 주제가 나뉘면 둘까지 씁니다. 항목은 모두 합쳐 4~8개입니다.
- Timeline: {"items":[{"time":"1991년","text":"한 문장"}, …]}. 시간 순서가 중요한 문서에만 3~8개를 씁니다.
- Table: {"title":"짧은 제목","columns":["…"],"rows":[["…"], …]}. 여러 대상을 같은 기준으로 비교할 때만 쓰고, 열은 4개, 행은 8개를 넘기지 않습니다.
- Spoiler: {"text":"…"}. 작품의 결말 같은 핵심 스포일러는 여기에만 씁니다. 다른 카드에는 쓰지 마세요.
- RelatedArticles: {"titles":["…"]}. 이어서 읽을 만한 문서를 <links>에 있는 제목 그대로 3~6개 고릅니다.
문서에 어울리는 카드만 고르고, 문자열은 마크다운 기호 없는 한국어 일반 텍스트로 씁니다."""

    const val SEARCH_PROMPT = """- 검색으로 안 내용은 다른 카드에 섞지 말고 WebFindings 카드에만 씁니다. root의 children에도 넣으세요. 검색하지 않았으면 이 카드를 쓰지 않습니다.
- WebFindings: {"items":[{"text":"한두 문장","source":1}, …]}. source는 근거가 된 검색 결과의 번호입니다.
- 검색은 첫 줄을 출력하기 전에 끝내세요."""

    const val RESEARCH_PROMPT = """- 웹에서 확인한 내용이 들어간 문자열은 문장 끝에 근거가 된 결과의 번호를 [1]처럼 붙입니다. 표의 칸과 Timeline의 text도 같습니다.
- KeyPoints는 주제별로 나누어 다섯까지, 항목은 모두 합쳐 10~18개까지 써도 됩니다. title은 "개요"나 "최근 상황" 대신 내용을 알 수 있게 씁니다.
- Overview에는 새로 확인한 것 가운데 가장 중요한 점을 넣습니다. 세 문장까지 써도 됩니다."""

    fun sourcesLine(sources: List<WebSource>) = "\n" + SOURCES +
        JSONArray(sources.map { JSONObject().put("title", it.title).put("url", it.url) }) + "}"

    fun textOf(text: String) = text.substringBefore("\n" + SOURCES)

    fun sourcesOf(text: String): List<WebSource> =
        if (SOURCES !in text) emptyList() else sources(JSONObject(text.substring(text.lastIndexOf(SOURCES))))

    private const val SOURCES = """{"id":"web-sources","component":"WebSources","items":"""

    private fun sources(json: JSONObject) = json.optJSONArray("items")?.objects().orEmpty().map { WebSource(it.optString("title"), it.optString("url")) }

    fun plain(text: String): String {
        val sources = sourcesOf(text)
        val marks = Citations(sources)
        val cards = cite(parse(text), sources).ifEmpty {
            val body = if (sources.isEmpty()) textOf(text) else marks.apply(textOf(text))
            listOfNotNull(SummaryCard.Overview(body), SummaryCard.Sources(marks.used).takeIf { it.items.isNotEmpty() })
        }
        fun section(title: String, lines: List<String>) = (listOf(title).filter { it.isNotEmpty() } + lines).joinToString("\n")
        return cards.joinToString("\n\n") { card ->
            when (card) {
                is SummaryCard.Overview -> card.text
                is SummaryCard.KeyPoints -> section(card.title, card.items.map { "• $it" })
                is SummaryCard.Timeline -> section(Strings.timeline, card.items.map { (time, line) -> "• $time $line".replace("  ", " ") })
                is SummaryCard.Table -> section(card.title, (listOf(card.columns) + card.rows).map { it.joinToString(" | ") })
                is SummaryCard.Spoiler -> section(Strings.spoiler, listOf(card.text))
                is SummaryCard.Web -> section(Strings.webFindings, card.items.map { (line, source) -> "• $line" + source?.let { " (${it.title} ${it.url})" }.orEmpty() })
                is SummaryCard.Sources -> section(Strings.sources, card.items.map { "• ${it.title} ${it.url}" })
                is SummaryCard.Related -> section(Strings.relatedArticles, card.titles.map { "• $it" })
            }
        } + "\n"
    }

    fun cite(cards: List<SummaryCard>, sources: List<WebSource>): List<SummaryCard> {
        if (sources.isEmpty()) return cards
        val marks = Citations(sources)
        val cited = cards.map { card ->
            when (card) {
                is SummaryCard.Overview -> SummaryCard.Overview(marks.apply(card.text))
                is SummaryCard.KeyPoints -> card.copy(items = card.items.map(marks::apply))
                is SummaryCard.Timeline -> SummaryCard.Timeline(card.items.map { (time, text) -> time to marks.apply(text) })
                is SummaryCard.Table -> card.copy(rows = card.rows.map { it.map(marks::apply) })
                is SummaryCard.Spoiler -> SummaryCard.Spoiler(marks.apply(card.text))
                is SummaryCard.Web, is SummaryCard.Sources, is SummaryCard.Related -> card
            }
        }
        if (marks.used.isEmpty()) return cited
        val (last, rest) = cited.partition { it is SummaryCard.Related }
        return rest + SummaryCard.Sources(marks.used) + last
    }

    fun parse(text: String): List<SummaryCard> {
        val components = LinkedHashMap<String, JSONObject>()
        for (json in objects(text)) components[json.optString("id").ifEmpty { "#${components.size}" }] = json
        val sources = components.remove("web-sources")?.let(::sources).orEmpty()
        val order = components["root"]?.optJSONArray("children")?.strings().orEmpty()
        return (order.distinct().mapNotNull { components[it] } + components.filterKeys { it !in order }.values).mapNotNull { card(it, sources) }
    }

    private fun objects(text: String): List<JSONObject> {
        val found = ArrayList<JSONObject>()
        val starts = ArrayDeque<Int>()
        var quoted = false
        var i = 0
        while (i < text.length) {
            when (text[i]) {
                '\\' -> if (quoted) i++
                '"' -> if (starts.isNotEmpty()) quoted = !quoted
                '\n' -> if (quoted) { quoted = false; starts.clear() }
                '{' -> if (!quoted) starts.addLast(i)
                '}' -> if (!quoted) starts.removeLastOrNull()?.let { start ->
                    val part = text.substring(start, i + 1)
                    if ("\"component\"" in part) try {
                        JSONObject(part).takeIf { it.has("component") }?.let(found::add)
                    } catch (_: JSONException) {
                    }
                }
            }
            i++
        }
        return found
    }

    private fun card(json: JSONObject, sources: List<WebSource>): SummaryCard? = when (json.optString("component")) {
        "Overview" -> json.text("text")?.let(SummaryCard::Overview)
        "KeyPoints" -> json.list("items").ifEmpty { null }?.let { SummaryCard.KeyPoints(json.text("title").orEmpty(), it) }
        "Timeline" -> json.optJSONArray("items")?.objects().orEmpty()
            .mapNotNull { item -> item.text("text")?.let { item.text("time").orEmpty() to it } }
            .ifEmpty { null }?.let(SummaryCard::Timeline)
        "Table" -> {
            val columns = json.list("columns")
            val rows = json.optJSONArray("rows")?.let { a -> List(a.length()) { a.optJSONArray(it)?.strings().orEmpty() } }.orEmpty()
                .filter { it.isNotEmpty() }
            if (columns.isEmpty() || rows.isEmpty()) null
            else SummaryCard.Table(json.text("title").orEmpty(), columns, rows.map { r -> List(columns.size) { r.getOrElse(it) { "" } } })
        }
        "Spoiler" -> json.text("text")?.let(SummaryCard::Spoiler)
        "WebFindings" -> json.optJSONArray("items")?.objects().orEmpty()
            .mapNotNull { item -> item.text("text")?.let { it to sources.getOrNull(item.optInt("source") - 1) } }
            .ifEmpty { null }?.let(SummaryCard::Web)
        "RelatedArticles" -> json.list("titles").ifEmpty { null }?.let(SummaryCard::Related)
        else -> null
    }

    private fun JSONObject.text(name: String) = (opt(name) as? String)?.trim()?.ifEmpty { null }
    private fun JSONObject.list(name: String) = optJSONArray(name)?.strings().orEmpty().filter { it.isNotEmpty() }
    private fun JSONArray.strings() = List(length()) { if (isNull(it)) "" else opt(it).toString().trim() }
    private fun JSONArray.objects() = List(length()) { optJSONObject(it) }.filterNotNull()
}
