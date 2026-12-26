package yenru0.yrkaier.nue.namu.search

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject
import yenru0.yrkaier.nue.namu.ai.errorDetail

data class SearchEndpoint(val url: String, val key: String = "") {
    fun search(query: String): List<SearchResult> {
        val get = QUERY in url
        val target = URL(if (get) url.replace(QUERY, URLEncoder.encode(query, "UTF-8")) else url)
        val connection = target.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android)")
            connection.instanceFollowRedirects = key.isEmpty() // 키를 다른 서버로 보내지 않는다
            if (key.isNotEmpty()) {
                val header = Regex("([A-Za-z0-9-]+):\\s*(.+)").matchEntire(key)
                if (header != null) connection.setRequestProperty(header.groupValues[1], header.groupValues[2])
                else connection.setRequestProperty("Authorization", "Bearer $key")
            }
            if (!get) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(JSONObject().put("query", query).toString().toByteArray()) }
            }
            val code = connection.responseCode
            if (code != 200) {
                val detail = errorDetail(connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty())
                throw IOException("HTTP $code ${if (detail.startsWith("<")) "" else detail}".trim())
            }
            // DuckDuckGo는 요청이 잦으면 사람인지 묻는다. 우회하지 않고 검색하지 못한 것으로 친다.
            return SearchParser.parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val QUERY = "{query}"

        fun isValidUrl(url: String): Boolean {
            val uri = runCatching { URI(url.trim().replace(QUERY, "q")) }.getOrNull() ?: return false
            val host = uri.host ?: return false
            return uri.scheme == "https" || uri.scheme == "http" && isPrivate(host)
        }

        internal fun isPrivate(host: String): Boolean {
            if (host == "localhost" || host.endsWith(".local")) return true
            val ip = Regex("(\\d{1,3})\\.(\\d{1,3})\\.\\d{1,3}\\.\\d{1,3}").matchEntire(host) ?: return false
            val (a, b) = ip.destructured.toList().map { it.toInt() }
            return a == 10 || a == 127 || a == 192 && b == 168 || a == 172 && b in 16..31 || a == 100 && b in 64..127
        }
    }
}
