package yenru0.yrkaier.nue.namu.wiki

import java.security.MessageDigest
import java.util.Base64

data class CapturedPage(
    val modified: String,
    val revision: String,
    val text: String,
    val html: String = "",
    val css: String = "",
    val links: List<String> = emptyList(),
)

class Resource(val name: String, val bytes: ByteArray)

class PackagedPage(val html: String, val resources: List<Resource>)

class Mhtml(bytes: ByteArray) {
    class Part(val url: String, val type: String, private val encoding: String, private val raw: String) {
        fun decode(): ByteArray = when (encoding) {
            "base64" -> Base64.getMimeDecoder().decode(raw)
            "quoted-printable" -> quotedPrintable(raw)
            else -> raw.toByteArray(Charsets.ISO_8859_1)
        }
    }

    val parts: List<Part>

    init {
        val all = String(bytes, Charsets.ISO_8859_1)
        val boundary = Regex("boundary=\"([^\"]+)\"").find(all)?.groupValues?.get(1)
        parts = if (boundary == null) emptyList() else all.split("--$boundary").drop(1).mapNotNull(::parse)
    }

    private fun parse(section: String): Part? {
        val split = section.indexOf("\r\n\r\n")
        if (split < 0) return null
        val headers = section.substring(0, split).replace(Regex("\r\n[ \t]+"), " ").lines().associate {
            it.substringBefore(':').trim().lowercase() to it.substringAfter(':', "").trim()
        }
        val url = headers["content-location"] ?: return null
        return Part(
            url, headers["content-type"].orEmpty().substringBefore(';'),
            headers["content-transfer-encoding"].orEmpty().lowercase(),
            section.substring(split + 4).removeSuffix("\r\n"),
        )
    }

    private companion object {
        fun quotedPrintable(s: String): ByteArray {
            val out = java.io.ByteArrayOutputStream(s.length)
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c != '=') {
                    out.write(c.code)
                    i++
                } else if (s.startsWith("\r\n", i + 1)) {
                    i += 3
                } else {
                    val code = if (i + 3 <= s.length) s.substring(i + 1, i + 3).toIntOrNull(16) else null
                    out.write(code ?: c.code)
                    i += if (code == null) 1 else 3
                }
            }
            return out.toByteArray()
        }
    }
}

object PageArchive {
    private val extensions = mapOf(
        "image/svg+xml" to "svg", "image/png" to "png", "image/jpeg" to "jpg", "image/gif" to "gif",
        "image/webp" to "webp", "image/avif" to "avif", "text/css" to "css",
    )

    fun mimeType(name: String): String =
        extensions.entries.firstOrNull { it.value == name.substringAfterLast('.') }?.key ?: "application/octet-stream"

    fun pack(title: String, url: String, page: CapturedPage, mhtml: Mhtml): PackagedPage {
        val resources = LinkedHashMap<String, Resource>()
        var html = page.html
        var css = page.css
        // 어떤 주소가 다른 주소의 앞부분일 수 있으므로 긴 것부터 바꾼다.
        val images = mhtml.parts.filter { it.type.startsWith("image/") && it.type in extensions }
            .distinctBy { it.url }.sortedByDescending { it.url.length }
        for (image in images) {
            val escaped = escape(image.url)
            val inHtml = html.contains(escaped)
            val inCss = css.contains(image.url)
            if (!inHtml && !inCss) continue
            val res = resource(image.decode(), extensions.getValue(image.type))
            resources[res.name] = res
            if (inHtml) html = html.replace(escaped, "../res/${res.name}")
            if (inCss) css = css.replace(image.url, res.name)
        }
        val style = resource(css.toByteArray(), "css")
        resources[style.name] = style

        val info = listOf(page.revision, page.modified.let { if (it.isEmpty()) "" else "$it 수정" }).filter { it.isNotEmpty() }
        val header = "<h1 style=\"margin:16px 0 4px\">${escape(title)}</h1><p style=\"margin:0 0 16px;font-size:13px;opacity:.7\">" +
            "${escape(info.joinToString(" · "))}<br>출처: <a href=\"${escape(url)}\">나무위키</a> (CC BY-NC-SA 2.0 KR)</p>"
        html = html.replaceFirst("<nue-header></nue-header>", header)

        val document = "<!DOCTYPE html>\n<html lang=\"ko\"><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>${escape(title)}</title>" +
            "<link rel=\"stylesheet\" href=\"../res/${style.name}\"></head><body class=\"theseed-light-mode\">$html</body></html>"
        return PackagedPage(document, resources.values.toList())
    }

    private fun resource(bytes: ByteArray, extension: String): Resource {
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).take(16).joinToString("") { "%02x".format(it) }
        return Resource("$hash.$extension", bytes)
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
}
