package yenru0.yrkaier.nue.namu.wiki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NamuUrlTest {
    @Test fun articleTitle() {
        assertEquals("나무위키:대문", NamuUrl.articleTitle(NamuUrl.HOME))
        assertEquals("C++", NamuUrl.articleTitle("https://namu.wiki/w/C++?from=x#s-1"))
        assertEquals("AC/DC", NamuUrl.articleTitle("https://namu.wiki/w/AC/DC"))
        assertNull(NamuUrl.articleTitle("https://namu.wiki/Search?q=a"))
        assertNull(NamuUrl.articleTitle("https://example.com/w/a"))
    }

    @Test fun isNamu() {
        assertTrue(NamuUrl.isNamu("https://namu.wiki/random"))
        assertFalse(NamuUrl.isNamu("https://evilnamu.wiki/w/a"))
        assertFalse(NamuUrl.isNamu("http://namu.wiki/w/a"))
    }

    @Test fun goEncodesQuery() {
        assertEquals("https://namu.wiki/Go?q=C%2B%2B%20%26", NamuUrl.go(" C++ & "))
    }

    @Test fun rawKeepsRevision() {
        assertEquals("https://namu.wiki/raw/C%2B%2B", NamuUrl.raw("https://namu.wiki/w/C++?from=x#s-1"))
        assertEquals("https://namu.wiki/raw/a?uuid=1-2", NamuUrl.raw("https://namu.wiki/w/a?uuid=1-2"))
        assertEquals("C++", NamuUrl.rawTitle(NamuUrl.raw("https://namu.wiki/w/C++")))
        assertNull(NamuUrl.rawTitle("https://namu.wiki/w/a"))
    }

    @Test fun goQuery() {
        assertEquals("C++ &", NamuUrl.goQuery(NamuUrl.go("C++ &")))
        assertNull(NamuUrl.goQuery("https://namu.wiki/w/a?q=b"))
    }

    @Test fun adHosts() {
        for (h in listOf("securepubads.g.doubleclick.net", "hb.vntsm.com", "criteo.com")) assertTrue(h, AdBlock.blocks(h))
        for (h in listOf("namu.wiki", "i.namu.wiki", "www.youtube.com", "www.google.com", "js.hcaptcha.com", "mycriteo.com", null)) assertFalse("$h", AdBlock.blocks(h))
    }
}
