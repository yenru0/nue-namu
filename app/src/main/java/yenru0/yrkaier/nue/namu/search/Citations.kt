package yenru0.yrkaier.nue.namu.search

data class WebSource(val title: String, val url: String)

class Citations(private val sources: List<WebSource>) {
    val used = ArrayList<WebSource>()

    fun apply(text: String): String {
        for (match in MARK.findAll(text)) for (number in match.groupValues[1].split(',')) {
            sources.getOrNull(number.trim().toInt() - 1)?.let { if (it !in used) used += it }
        }
        return strip(text)
    }

    companion object {
        private val MARK = Regex("[ \\t]*\\[(\\d{1,3}(?:\\s*,\\s*\\d{1,3})*)]")

        fun strip(text: String) = MARK.replace(text, "")
    }
}
