package yenru0.yrkaier.nue.namu.ui.summary

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.SummaryCard
import yenru0.yrkaier.nue.namu.search.WebSource

@Composable
fun SummaryCards(cards: List<SummaryCard>, onLink: (String) -> Unit, onOpen: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    for (card in cards) when (card) {
        is SummaryCard.Overview -> Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(card.text, Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.bodyLarge)
        }
        is SummaryCard.KeyPoints -> Section(card.title) {
            for (item in card.items) Bullet(line = false) { Text(item, style = MaterialTheme.typography.bodyMedium) }
        }
        is SummaryCard.Timeline -> Section(Strings.timeline) {
            card.items.forEachIndexed { i, (time, text) ->
                Bullet(line = i < card.items.lastIndex) {
                    if (time.isNotEmpty()) Text(time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is SummaryCard.Table -> Section(card.title) {
            TableRow(card.columns, header = true)
            for (row in card.rows) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TableRow(row, header = false)
            }
        }
        is SummaryCard.Spoiler -> {
            var shown by remember(card) { mutableStateOf(false) }
            if (shown) Section(Strings.spoiler) { Text(card.text, style = MaterialTheme.typography.bodyMedium) }
            else OutlinedButton({ shown = true }, Modifier.fillMaxWidth()) { Text(Strings.showSpoiler) }
        }
        is SummaryCard.Web -> Section(Strings.webFindings) {
            for ((text, source) in card.items) Bullet(line = false) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                source?.let { SourceLink(it, onLink) }
            }
        }
        is SummaryCard.Sources -> Section(Strings.sources) {
            for (source in card.items) SourceLink(source, onLink)
        }
        is SummaryCard.Related -> Section(Strings.relatedArticles) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (title in card.titles) SuggestionChip({ onOpen(title) }, { Text(title) }, icon = {
                    Icon(painterResource(R.drawable.ic_article), null, Modifier.size(SuggestionChipDefaults.IconSize))
                })
            }
        }
    }
}

@Composable
private fun SourceLink(source: WebSource, onLink: (String) -> Unit) = Text(
    source.title, Modifier.clickable { onLink(source.url) }.padding(vertical = 6.dp),
    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
)

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) =
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            if (title.isNotEmpty()) Text(title, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
            content()
        }
    }

@Composable
private fun Bullet(line: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant
    Column(
        Modifier.fillMaxWidth().drawBehind {
            val center = Offset(4.dp.toPx(), 10.dp.toPx())
            if (line) drawLine(track, center, center.copy(y = size.height + center.y), 2.dp.toPx())
            drawCircle(color, 3.dp.toPx(), center)
        }.padding(start = 18.dp, bottom = 10.dp),
        content = content,
    )
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean) = Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(12.dp)) {
    for (cell in cells) Text(
        cell, Modifier.weight(1f),
        style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
        color = if (header) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
}
