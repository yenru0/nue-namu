package yenru0.yrkaier.nue.namu.wiki

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageArchiveTest {
    private fun mhtml(vararg parts: String) = Mhtml(
        ("From: <Saved by Blink>\r\nContent-Type: multipart/related;\r\n\ttype=\"text/html\";\r\n\tboundary=\"--B--\"\r\n\r\n\r\n" +
            parts.joinToString("") { "----B--\r\n$it\r\n" } + "----B----\r\n").toByteArray(Charsets.ISO_8859_1),
    )

    private fun image(url: String, base64: String) =
        "Content-Type: image/png\r\nContent-Transfer-Encoding: base64\r\nContent-Location: $url\r\n\r\n$base64"

    @Test fun decodesParts() {
        val m = mhtml(
            image("https://i/a.png", "AAEC\r\n/w=="),
            "Content-Type: image/svg+xml\r\nContent-Transfer-Encoding: quoted-printable\r\nContent-Location: https://i/b.svg\r\n\r\n<svg a=3D\"1\">=EA=B0=\r\n=80</svg>",
        )
        assertEquals(listOf("https://i/a.png", "https://i/b.svg"), m.parts.map { it.url })
        assertArrayEquals(byteArrayOf(0, 1, 2, -1), m.parts[0].decode())
        assertEquals("<svg a=\"1\">가</svg>", m.parts[1].decode().decodeToString())
    }

    @Test fun packsOnlyReferencedImagesAndSharesNames() {
        val m = mhtml(image("https://i/a.png", "AAEC"), image("https://i/a.png?x=1&y=2", "AAED"), image("https://ad/z.png", "AAEE"))
        val page = CapturedPage(
            "2026-12-25 18:46:30", "r7", "t",
            "<div><nue-header></nue-header><img src=\"https://i/a.png\"><img src=\"https://i/a.png?x=1&amp;y=2\"></div>",
            "a{background:url(https://i/a.png)}",
        )
        val packed = PageArchive.pack("A&B \$1", "https://namu.wiki/w/x", page, m)
        assertEquals(3, packed.resources.size)
        assertFalse(packed.html.contains("https://i/"))
        assertTrue(packed.html.contains("A&amp;B \$1</h1>"))
        assertTrue(packed.html.contains("r7 · 2026-12-25 18:46:30 수정"))
        val css = packed.resources.last()
        assertEquals("a{background:url(${packed.resources.first { it.bytes[2].toInt() == 2 }.name})}", css.bytes.decodeToString())
        assertEquals(
            packed.resources.map { it.name },
            PageArchive.pack("A", "u", page.copy(modified = "x"), m).resources.map { it.name },
        )
    }

    @Test fun offlineUrls() {
        assertEquals("12.html", NamuUrl.offlineName(NamuUrl.offline("12.html") + "#s-1"))
        assertEquals(null, NamuUrl.offlineName("https://namu.wiki/rev/12.html"))
    }
}
