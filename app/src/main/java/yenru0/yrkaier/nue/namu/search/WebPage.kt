package yenru0.yrkaier.nue.namu.search

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.charset.Charset

object WebPage {
    private const val MAX_BYTES = 1_500_000
    private const val MAX_TEXT = 6_000

    fun read(address: String): String {
        val url = URL(address)
        if (url.protocol != "https" || SearchEndpoint.isPrivate(url.host)) throw IOException("https가 아닌 주소")
        // 네이버는 robots.txt에서 자동 수집과 AI용 수집을 금지한다.
        if (isNaver(url.host)) throw IOException("자동 수집을 금지한 곳")
        return download(url)
    }

    fun isReadable(address: String): Boolean {
        val uri = runCatching { URI(address) }.getOrNull() ?: return false
        val host = uri.host ?: return false
        return uri.scheme == "https" && !isNaver(host) && !SearchEndpoint.isPrivate(host) && NO_TEXT.none { host == it || host.endsWith(".$it") } &&
            !uri.path.orEmpty().endsWith(".pdf")
    }

    private val NO_TEXT = listOf("news.google.com", "youtube.com", "youtu.be", "instagram.com", "facebook.com", "x.com", "twitter.com", "tiktok.com", "threads.net")

    private fun isNaver(host: String) = host == "naver.com" || host.endsWith(".naver.com")

    internal fun download(url: URL): String {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android)")
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            if (isNaver(connection.url.host)) throw IOException("자동 수집을 금지한 곳")
            val type = connection.contentType.orEmpty()
            if (!type.startsWith("text/")) throw IOException("글이 아님")
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16_384)
            connection.inputStream.use { input ->
                while (out.size() < MAX_BYTES) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                }
            }
            return text(decode(out.toByteArray(), type))
        } finally {
            connection.disconnect()
        }
    }

    internal fun decode(bytes: ByteArray, type: String): String {
        val name = Regex("charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE)
            .let { it.find(type) ?: it.find(String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1)) }?.groupValues?.get(1)
        return String(bytes, name?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8)
    }

    internal fun text(html: String): String {
        var body = html.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        for (tag in listOf("script", "style", "noscript", "head", "nav", "header", "footer", "aside", "form", "svg", "button")) {
            body = body.replace(Regex("<$tag\\b[^>]*>.*?</$tag>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), " ")
        }
        val article = Regex("<(article|main)\\b[^>]*>(.*?)</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(body).map { it.groupValues[2] }.maxByOrNull { it.length }?.let(::lines).orEmpty()
        return (if (article.length >= 400) article else lines(body)).take(MAX_TEXT)
    }

    private val ATTRIBUTE = Regex("^[a-z][a-z-]*=\"")

    private fun lines(html: String) = html.replace(Regex("</?(p|div|br|li|h[1-6]|tr|section|table)\\b[^>]*>", RegexOption.IGNORE_CASE), "\n")
        .lines().map(SearchParser::plain).filter { it.isNotEmpty() && !ATTRIBUTE.containsMatchIn(it) }.let { all ->
            val long = all.filter { it.length >= 25 }
            if (long.sumOf { it.length } >= 400) long else all
        }.distinct().joinToString("\n")
}
