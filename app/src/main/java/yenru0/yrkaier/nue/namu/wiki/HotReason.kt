package yenru0.yrkaier.nue.namu.wiki

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HotPost(val title: String, val category: String, val url: String)

class HotDetail(val post: HotPost, val text: String, val images: List<String>, val comments: List<String>)

object HotReason {
    const val CHANNEL = "https://arca.live/b/namuhotnow"
    private const val PAGES = 3
    private const val FRESH = 3 * 60_000L
    private val pages = HashMap<Int, Pair<Long, List<HotPost>>>()

    suspend fun find(term: String): HotDetail? = withContext(Dispatchers.IO) {
        for (page in 1..PAGES) {
            val post = page(page).firstOrNull { matches(it.title, term) } ?: continue
            return@withContext parsePost(post, get(post.url))
        }
        null
    }

    private fun page(number: Int): List<HotPost> {
        val now = System.currentTimeMillis()
        synchronized(pages) { pages[number]?.takeIf { now - it.first < FRESH }?.let { return it.second } }
        return parseList(get("$CHANNEL?p=$number")).also { synchronized(pages) { pages[number] = now to it } }
    }

    suspend fun image(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = open(url).inputStream.use { it.readBytes() }
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
            var sample = 1
            while (size.outWidth / sample > 1600 || size.outHeight / sample > 4000) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 15_000 }

    private fun get(url: String): String {
        val connection = open(url)
        try {
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun parseList(html: String): List<HotPost> = html.split("<a class=\"vrow column").drop(1).mapNotNull { row ->
        if (row.substringBefore('>').contains("notice")) return@mapNotNull null
        val path = Regex("href=\"(/b/namuhotnow/\\d+)").find(row)?.groupValues?.get(1) ?: return@mapNotNull null
        val title = Regex("<span class=\"title\">(.*?)<span class=\"info\">", RegexOption.DOT_MATCHES_ALL).find(row)?.groupValues?.get(1) ?: return@mapNotNull null
        val badge = Regex("<span class=\"badge[^>]*>(.*?)</span>", RegexOption.DOT_MATCHES_ALL).find(row)?.groupValues?.get(1).orEmpty()
        HotPost(plain(title), plain(badge), "https://arca.live$path")
    }

    fun matches(title: String, term: String): Boolean {
        val wanted = key(term)
        return title.replace(Regex("^[^,()]{1,6}\\)\\s*"), "").split(',', '/', '·').any { part ->
            key(part) == wanted || key(part.replace(Regex("\\(.*?\\)"), "")) == key(term.replace(Regex("\\(.*?\\)"), "")) && wanted.isNotEmpty()
        }
    }

    private fun key(s: String) = s.filter { !it.isWhitespace() }.lowercase()

    fun parsePost(post: HotPost, html: String): HotDetail {
        val body = html.substringAfter("article-content\"", "").substringAfter('>').substringBefore("<div class=\"ad\"").substringBefore("<div class=\"article-comment")
        val images = Regex("<img[^>]*?\\ssrc=\"([^\"]+)\"").findAll(body).map { it.groupValues[1].replace("&amp;", "&") }
            .map { if (it.startsWith("//")) "https:$it" else it }.filter { it.startsWith("https://") }.take(6).toList()
        val comments = Regex("<div class=\"text\">(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
            .findAll(html.substringAfter("article-comment", "")).map { plain(it.groupValues[1].substringBefore("<button")) }
            .filter { it.isNotEmpty() }.take(40).toList()
        return HotDetail(post, plain(body), images, comments)
    }

    private fun plain(html: String): String = html
        .replace(Regex("<(script|style)\\b.*?</\\1>", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("\\s+"), " ").replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>"), "\n").replace(Regex("<[^>]*>"), "")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toInt().let { if (it in 1..0xFFFF) it.toChar().toString() else "" } }
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&")
        .replace("펼쳐보기▼", "").lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
}
