package yenru0.yrkaier.nue.namu.summary

import yenru0.yrkaier.nue.namu.ai.A2ui
import yenru0.yrkaier.nue.namu.ai.SummaryCard
import yenru0.yrkaier.nue.namu.ai.started
import yenru0.yrkaier.nue.namu.search.Citations

data class SummaryState(
    val title: String,
    val text: String = "",
    val cards: List<SummaryCard> = emptyList(),
    val running: Boolean = false,
    val progress: String? = null,
    val info: String? = null,
    val error: String? = null,
) {
    val started get() = text.isNotEmpty() || cards.isNotEmpty()
}

internal fun finishedSummary(title: String, text: String, links: List<String>, info: String): SummaryState {
    val cards = summaryCards(text, links)
    if (cards.isNotEmpty()) return SummaryState(title, cards = cards, info = info)
    val marks = Citations(A2ui.sourcesOf(text))
    val plain = if (A2ui.sourcesOf(text).isEmpty()) A2ui.textOf(text) else marks.apply(A2ui.textOf(text))
    return SummaryState(title, plain, if (marks.used.isEmpty()) emptyList() else listOf(SummaryCard.Sources(marks.used)), info = info)
}

internal fun summaryCards(text: String, links: List<String>): List<SummaryCard> = A2ui.cite(
    A2ui.parse(text).mapNotNull { card ->
        if (card !is SummaryCard.Related) card
        else card.titles.filter { it in links }.distinct().ifEmpty { null }?.let(SummaryCard::Related)
    },
    A2ui.sourcesOf(text),
)
