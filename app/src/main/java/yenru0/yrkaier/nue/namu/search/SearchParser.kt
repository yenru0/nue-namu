package yenru0.yrkaier.nue.namu.search

import java.io.IOException
import java.net.URLDecoder
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.wiki.NamuUrl

class SearchResult(val title: String, val url: String, val text: String)

internal object SearchParser {
    private const val LIMIT = 6
    private val TITLE = listOf("title", "name")
    private val LINK = listOf("url", "link", "href", "fullurl")
    private val TEXT = listOf("content", "snippet", "body", "description", "text", "excerpt", "extract")
    private val DATE = listOf("publishedDate", "published_date", "pubDate", "date", "age")

    fun parse(body: String): List<SearchResult> {
        val text = body.trim().removePrefix("\uFEFF")
        val found = ArrayList<SearchResult>()
        if (text.startsWith("<") && "<html" in text.take(500)) {
            if ("anomaly" in text && "result__a" !in text) throw IOException(Strings.searchBlocked)
            duckDuckGo(text, found)
        } else if (text.startsWith("<")) {
            for (item in Regex("<item\\b.*?</item>", RegexOption.DOT_MATCHES_ALL).findAll(text)) {
                fun tag(name: String) = Regex("<$name\\b[^>]*>(.*?)</$name>", RegexOption.DOT_MATCHES_ALL).find(item.value)
                    ?.groupValues?.get(1).orEmpty().trim().removePrefix("<![CDATA[").removeSuffix("]]>")
                add(found, plain(tag("title")), plain(tag("link")), plain(plain(tag("description"))), tag("pubDate"))
            }
        } else try {
            walk(if (text.startsWith("[")) JSONArray(text) else JSONObject(text), found)
        } catch (e: JSONException) {
            throw IOException(Strings.searchUnknown, e)
        }
        return found.filterNot { NamuUrl.isNamu(it.url) }.distinctBy { it.url }.take(LIMIT)
    }

    private fun duckDuckGo(html: String, found: MutableList<SearchResult>) {
        for (block in html.split("<div class=\"result ").drop(1)) {
            if ("result--ad" in block.substringBefore('>')) continue
            val link = Regex("class=\"result__a\" href=\"([^\"]*)\">(.*?)</a>", RegexOption.DOT_MATCHES_ALL).find(block) ?: continue
            val href = link.groupValues[1].replace("&amp;", "&")
            val url = Regex("[?&]uddg=([^&]+)").find(href)?.let { URLDecoder.decode(it.groupValues[1], "UTF-8") } ?: href
            val snippet = Regex("class=\"result__snippet\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1).orEmpty()
            val date = Regex("(\\d{4}-\\d{2}-\\d{2})T\\d{2}:").find(block)?.groupValues?.get(1).orEmpty()
            add(found, plain(link.groupValues[2]), url, plain(snippet), date)
        }
    }

    private fun walk(value: Any?, found: MutableList<SearchResult>) {
        when (value) {
            is JSONArray -> for (i in 0 until value.length()) walk(value.opt(i), found)
            is JSONObject -> {
                fun pick(names: List<String>) = names.firstNotNullOfOrNull { name -> (value.opt(name) as? String)?.takeIf { it.isNotEmpty() } }.orEmpty()
                val before = found.size
                add(found, plain(pick(TITLE)), pick(LINK), plain(pick(TEXT)), pick(DATE))
                if (found.size == before) for (name in value.keys()) walk(value.opt(name), found)
            }
        }
    }

    private fun add(found: MutableList<SearchResult>, title: String, url: String, text: String, date: String) {
        if (title.isEmpty() || !url.startsWith("https://") && !url.startsWith("http://")) return
        val body = if (text.startsWith(title)) text.removePrefix(title).trim() else text
        found += SearchResult(title.take(200), url, listOf(date.take(40), body.take(1000)).filter { it.isNotEmpty() }.joinToString(" | "))
    }

    internal fun plain(html: String) = html
        .replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'").replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()
}
