package yenru0.yrkaier.nue.namu.data

import java.io.File
import java.io.OutputStream
import java.net.URLEncoder
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import yenru0.yrkaier.nue.namu.Strings

object LibraryExport {
    class Summary(val title: String, val modified: String, val text: String)

    fun write(
        out: OutputStream, documents: List<SavedDocument>, summaries: List<Summary>, resources: List<File>,
        revisionFile: (Revision) -> File, sourceFile: (Source) -> File,
    ) = ZipOutputStream(out).use { zip ->
        zip.setLevel(Deflater.BEST_SPEED)
        val rows = StringBuilder()
        fun add(name: String, file: File): Boolean {
            val input = runCatching { file.inputStream() }.getOrNull() ?: return false
            input.use {
                zip.putNextEntry(ZipEntry(name))
                it.copyTo(zip)
                zip.closeEntry()
            }
            return true
        }
        fun text(name: String, text: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray())
            zip.closeEntry()
        }
        fun link(name: String, label: String) = rows.append("<li><a href=\"${name.split('/').joinToString("/") { encode(it) }}\">${escape(label)}</a></li>")

        val left = summaries.groupBy { it.title }
        var number = 0
        for (title in (documents.map { it.title } + left.keys).distinct()) {
            val document = documents.firstOrNull { it.title == title }
            rows.append("<h2>${escape(title)}</h2><ul>")
            for (r in document?.revisions.orEmpty()) {
                val name = "rev/${safe(title)}_${r.file}"
                if (add(name, revisionFile(r))) link(name, describe(r))
            }
            for (s in document?.sources.orEmpty()) {
                val name = "src/${safe(title)}_${s.file}"
                if (add(name, sourceFile(s))) link(name, Strings.sourceOf(describe(s)))
            }
            for (s in left[title].orEmpty()) {
                val name = "sum/${safe(title)}_${++number}.txt"
                text(name, s.text)
                link(name, Strings.aiSummary + if (s.modified.isEmpty()) "" else " · " + Strings.modifiedAt(s.modified.take(16)))
            }
            rows.append("</ul>")
        }
        for (file in resources) add("res/${file.name}", file)
        text(
            "index.html",
            "<!DOCTYPE html>\n<html lang=\"ko\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" +
                "<title>NUE나무위키 ${Strings.library}</title></head><body><h1>NUE나무위키 ${Strings.library}</h1>$rows<p>${escape(Strings.disclaimer)}</p></body></html>",
        )
    }

    internal fun safe(title: String) = title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(60).trimEnd('.', ' ')

    private fun encode(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
