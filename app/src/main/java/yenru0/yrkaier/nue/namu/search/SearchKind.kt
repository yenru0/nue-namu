package yenru0.yrkaier.nue.namu.search

import yenru0.yrkaier.nue.namu.Strings

enum class SearchKind(val label: String, private val url: String) {
    DUCKDUCKGO("DuckDuckGo", "https://html.duckduckgo.com/html/?q={query}&kl=kr-kr"),
    NEWS(Strings.searchNews, "https://news.google.com/rss/search?q={query}&hl=ko&gl=KR&ceid=KR:ko"),
    WIKIPEDIA(
        Strings.searchWikipedia,
        "https://ko.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrsearch={query}&gsrlimit=6" +
            "&prop=info%7Cextracts&inprop=url&exintro=1&explaintext=1&exlimit=max",
    ),
    TAVILY("Tavily", "https://api.tavily.com/search"),
    SEARXNG("SearXNG", "{address}/search?q={query}&format=json&language=ko"),
    DDGS("ddgs", "{address}/search/text?query={query}&region=kr-kr"),
    CUSTOM(Strings.searchCustom, "{address}");

    val needsAddress get() = ADDRESS in url
    val takesKey get() = needsAddress || this == TAVILY

    fun endpoint(address: String, key: String): SearchEndpoint = SearchEndpoint(
        url.replace(ADDRESS, address.trim().trimEnd('/')),
        // Tavily는 이 헤더를 보내면 키 없이도 받아 주지만, IP마다 한도가 작아 자주 막힌다: https://docs.tavily.com/documentation/keyless
        if (this == TAVILY && key.isEmpty()) "X-Tavily-Access-Mode: keyless" else key,
    )

    private companion object {
        const val ADDRESS = "{address}"
    }
}

data class SearchChoice(val kind: SearchKind, val address: String = "", val key: String = "") {
    val endpoint get() = kind.endpoint(address, key)
    val ready get() = !kind.needsAddress || SearchEndpoint.isValidUrl(address)
}
