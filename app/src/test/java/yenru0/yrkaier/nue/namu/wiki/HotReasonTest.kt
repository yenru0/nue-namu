package yenru0.yrkaier.nue.namu.wiki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotReasonTest {
    @Test fun matchesTitles() {
        val title = "커뮤) 미미미누, 은방울(인플루언서), 은방울"
        for (t in listOf("미미미누", "은방울", "은방울(인플루언서)")) assertTrue(t, HotReason.matches(title, t))
        assertFalse(HotReason.matches(title, "미누"))
        assertTrue(HotReason.matches("천천히강렬하게", "천천히 강렬하게"))
        assertTrue(HotReason.matches("은방울(인플루언서)", "은방울(인플루언서)"))
        assertFalse(HotReason.matches("조수미, 박소영", ""))
    }

    @Test fun parsesListAndPost() {
        val row = """<a class="vrow column%s" href="/b/namuhotnow/%s?p=1" ><span class="badge text-bg-success">📺TV</span>
            <span class="title"><span class="media-icon"></span> 조수미, 박소영 </span><span class="info">[2]</span></a>"""
        val post = HotReason.parseList(row.format(" notice notice-board", "1") + row.format("", "22")).single()
        assertEquals(listOf("조수미, 박소영", "📺TV", "https://arca.live/b/namuhotnow/22"), listOf(post.title, post.category, post.url))
        val detail = HotReason.parsePost(
            post,
            """<div class="fr-view article-content"><p>조수미는 &quot;성악가&quot;.</p><p><img src="//ac.arca.live/a.png?x=1&amp;y=2" width="5"/></p><p>화제</p></div>
            <div class="ad"></div><img src="//ad/b.png"><div class="article-comment"><div class="message"><div class="text"><pre>멋지다<br>진짜</pre></div>
            <div class="btn">펼쳐보기▼</div></div></div>""",
        )
        assertEquals("조수미는 \"성악가\".\n화제", detail.text)
        assertEquals(listOf("https://ac.arca.live/a.png?x=1&y=2"), detail.images)
        assertEquals(listOf("멋지다\n진짜"), detail.comments)
    }
}
