package yenru0.yrkaier.nue.namu.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryExportTest {
    @Test fun packsEverything() {
        val dir = File.createTempFile("nue", "").apply { delete(); mkdirs() }
        fun file(name: String, text: String) = File(dir, name).apply { writeText(text) }
        file("1.html", "<img src=\"../res/a.png\">"); file("3.txt", "[[원문]]")
        val revision = Revision(1, "A/B: 가?", "u", "1.html", "2026-12-26 00:00:01", "", 0, true)
        val documents = listOf(SavedDocument("A/B: 가?", listOf(revision, revision.copy(file = "2.html")), listOf(Source(1, "A/B: 가?", "3.txt", "", 0))))
        val summaries = listOf(LibraryExport.Summary("A/B: 가?", "", "요약"), LibraryExport.Summary("저장 안 한 문서", "", "요약2"))
        val out = ByteArrayOutputStream()
        LibraryExport.write(out, documents, summaries, listOf(file("a.png", "그림")), { File(dir, it.file) }, { File(dir, it.file) })
        val files = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.forEach { files[it.name] = String(zip.readBytes()) }
        }
        dir.deleteRecursively()
        assertEquals(
            setOf("rev/A_B_ 가__1.html", "src/A_B_ 가__3.txt", "sum/A_B_ 가__1.txt", "sum/저장 안 한 문서_2.txt", "res/a.png", "index.html"), files.keys,
        )
        assertEquals("[[원문]]", files["src/A_B_ 가__3.txt"])
        val index = files.getValue("index.html")
        assertTrue(index, "href=\"rev/A_B_%20%EA%B0%80__1.html\"" in index && "2.html" !in index && "<h2>A/B: 가?</h2>" in index)
    }
}
