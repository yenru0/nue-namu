package yenru0.yrkaier.nue.namu.ai

import org.junit.Assert.assertEquals
import org.junit.Test
import yenru0.yrkaier.nue.namu.search.WebSource

class A2uiTest {
    private fun update(component: String) = """{"version":"v0.9.1","updateComponents":{"surfaceId":"s","components":[$component]}}"""
    private val create = """{"version":"v0.9.1","createSurface":{"surfaceId":"s","catalogId":"nue-namu/summary/v1"}}"""
    private val root = update("""{"id":"root","component":"Column","children":["a","b","c"]}""")
    private val a = update("""{"id":"a","component":"Overview","text":"괄호 } 와 \"따옴표\"가 있는 글"}""")
    private val b = update("""{"id":"b","component":"Timeline","items":[{"time":"1991년","text":"첫 공개"},{"text":"시각 없음"}]}""")
    private val c = update("""{"id":"c","component":"Table","title":"비교","columns":["이름","값"],"rows":[["가",1],["나"]]}""")
    private val overview = SummaryCard.Overview("괄호 } 와 \"따옴표\"가 있는 글")
    private val timeline = SummaryCard.Timeline(listOf("1991년" to "첫 공개", "" to "시각 없음"))
    private val table = SummaryCard.Table("비교", listOf("이름", "값"), listOf(listOf("가", "1"), listOf("나", "")))

    @Test fun followsRootOrder() = assertEquals(listOf(overview, timeline, table), A2ui.parse(listOf(create, root, c, b, a).joinToString("\n")))

    @Test fun showsFinishedCardsWhileStreaming() {
        val text = listOf(create, root, a, b).joinToString("\n")
        assertEquals(listOf(overview), A2ui.parse(text.dropLast(5)))
        assertEquals(emptyList<SummaryCard>(), A2ui.parse(text.take(create.length + 20)))
    }

    @Test fun toleratesLooseOutput() {
        val bare = """{"id":"a","component":"Overview","text":"가"}"""
        val points = """{"id":"p","component":"KeyPoints","items":["나","다"]}"""
        val expected = listOf(SummaryCard.Overview("가"), SummaryCard.KeyPoints("", listOf("나", "다")))
        assertEquals(expected, A2ui.parse("요약입니다.\n```json\n[$bare,\n $points]\n```"))
        assertEquals(expected, A2ui.parse("$bare\n{\"id\":\"x\",\"component\":\"Spoiler\",\"text\":\"닫지 않음\n$points"))
        assertEquals(expected, A2ui.parse("$bare\n{\"id\":\"x\",\"component\":\"Unknown\"}\n$points"))
    }

    @Test fun plainTextHasNoCards() = assertEquals(emptyList<SummaryCard>(), A2ui.parse("리눅스는 커널이다.\n• {중괄호}가 있는 글"))

    @Test fun webFindingsPointToRealSources() {
        val source = WebSource("뉴스 \"가\"", "https://n.kr/1")
        val web = update("""{"id":"w","component":"WebFindings","items":[{"text":"가","source":1},{"text":"나","source":9},{"text":"다"}]}""")
        assertEquals(listOf(SummaryCard.Web(listOf("가" to source, "나" to null, "다" to null))), A2ui.parse(web + A2ui.sourcesLine(listOf(source))))
        val text = "글 요약 [1]" + A2ui.sourcesLine(listOf(source))
        assertEquals(emptyList<SummaryCard>(), A2ui.parse(text))
        assertEquals("글 요약 [1]", A2ui.textOf(text))
        assertEquals(listOf(source), A2ui.sourcesOf(text))
    }

    @Test fun collectsCitedSources() {
        val sources = List(3) { WebSource("글$it", "https://a.kr/$it") }
        val related = SummaryCard.Related(listOf("커널"))
        val cards = listOf(SummaryCard.Overview("가 [3]"), related, SummaryCard.Timeline(listOf("1991년" to "나 [1]")))
        assertEquals(
            listOf(SummaryCard.Overview("가"), SummaryCard.Timeline(listOf("1991년" to "나")), SummaryCard.Sources(listOf(sources[2], sources[0])), related),
            A2ui.cite(cards, sources),
        )
        assertEquals(cards, A2ui.cite(cards, emptyList()))
    }

    @Test fun turnsCardsIntoText() {
        val source = WebSource("뉴스", "https://n.kr/1")
        val points = update("""{"id":"p","component":"KeyPoints","title":"핵심","items":["가 [1]","나"]}""")
        assertEquals("핵심\n• 가\n• 나\n\n출처\n• 뉴스 https://n.kr/1\n", A2ui.plain(points + A2ui.sourcesLine(listOf(source))))
        assertEquals("글 요약\n\n출처\n• 뉴스 https://n.kr/1\n", A2ui.plain("글 요약 [1]" + A2ui.sourcesLine(listOf(source))))
        assertEquals("글 요약 [1]\n", A2ui.plain("글 요약 [1]"))
    }
}
