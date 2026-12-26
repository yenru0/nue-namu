package yenru0.yrkaier.nue.namu.wiki

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

object NamuUrl {
    const val HOME = "https://namu.wiki/w/%EB%82%98%EB%AC%B4%EC%9C%84%ED%82%A4:%EB%8C%80%EB%AC%B8"
    const val RANDOM = "https://namu.wiki/random"

    const val OFFLINE_HOST = "offline.nue.invalid"

    fun offline(file: String) = "https://$OFFLINE_HOST/rev/$file"

    fun offlineName(url: String): String? =
        url.substringBefore('#').takeIf { it.startsWith("https://$OFFLINE_HOST/rev/") }?.substringAfterLast('/')

    fun history(title: String): String = "https://namu.wiki/history/" + encode(title)

    fun go(query: String): String = "https://namu.wiki/Go?q=" + encode(query.trim())

    fun redirectedFrom(url: String): String? =
        parse(url)?.rawQuery?.split('&')?.firstOrNull { it.startsWith("from=") }?.let { decode(it.drop(5)) }

    fun isMeta(title: String) = Regex("(분류|파일|틀|템플릿|사용자|나무위키|휴지통|투표):.*").matches(title)

    fun isHome(url: String): Boolean = articleTitle(url) == articleTitle(HOME)

    fun search(query: String): String = "https://namu.wiki/Search?q=" + encode(query.trim())

    fun raw(articleUrl: String): String {
        val uuid = parse(articleUrl)?.rawQuery?.split('&')?.firstOrNull { it.startsWith("uuid=") }
        return "https://namu.wiki/raw/" + encode(articleTitle(articleUrl).orEmpty()) + (uuid?.let { "?$it" } ?: "")
    }

    fun goQuery(url: String): String? {
        if (!isNamu(url)) return null
        val uri = parse(url) ?: return null
        val q = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("q=") }?.substring(2)
        return if (uri.path == "/Go" && q != null) decode(q) else null
    }

    fun isNamu(url: String): Boolean {
        val uri = parse(url) ?: return false
        return uri.scheme == "https" && (uri.host == "namu.wiki" || uri.host?.endsWith(".namu.wiki") == true)
    }

    fun articleTitle(url: String): String? = titleAfter("/w/", url)

    fun rawTitle(url: String): String? = titleAfter("/raw/", url)

    private fun titleAfter(prefix: String, url: String): String? {
        if (!isNamu(url)) return null
        val path = parse(url)?.rawPath ?: return null
        if (!path.startsWith(prefix) || path.length == prefix.length) return null
        // URLDecoder는 '+'를 공백으로 바꾸므로 경로의 '+'(예: C++)를 보호한다.
        return decode(path.substring(prefix.length).replace("+", "%2B"))
    }

    private fun decode(s: String) = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrNull()
    private fun parse(url: String) = runCatching { URI(url) }.getOrNull()
    private fun encode(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
