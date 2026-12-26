package yenru0.yrkaier.nue.namu.ui.summary

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.SummaryCard
import yenru0.yrkaier.nue.namu.summary.ReasonRunner
import yenru0.yrkaier.nue.namu.summary.ReasonState
import yenru0.yrkaier.nue.namu.ui.SheetTitle
import yenru0.yrkaier.nue.namu.wiki.HotReason

@Composable
fun ReasonSheet(run: ReasonRunner, state: ReasonState, onArticle: () -> Unit, onPost: (String) -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SheetTitle(R.drawable.ic_trending_up, state.term, Strings.reasonTitle)
        Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(16.dp)) {
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            val detail = state.detail
            if (!state.loading && detail == null && state.error == null && !state.summarizing && state.summary.isEmpty()) Text(Strings.reasonNotFound)
            if (state.summary.isNotEmpty() || state.summarizing || state.note != null) Surface(
                Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    Text(Strings.aiSummary, style = MaterialTheme.typography.labelLarge)
                    if (state.summary.isNotEmpty()) SelectionContainer { Text(state.summary) }
                    if (state.summarizing) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        LiveUsage(run)
                    }
                    state.searching?.let { Text(Strings.searchingFor(it), style = MaterialTheme.typography.bodySmall) }
                    state.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    if (state.summary.isNotEmpty() && !state.summarizing) Text(Strings.summaryWarning, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (state.sources.isNotEmpty()) SummaryCards(listOf(SummaryCard.Sources(state.sources)), onPost) {}
            if (detail != null) {
                Text("${detail.post.category} ${detail.post.title}".trim(), style = MaterialTheme.typography.titleMedium)
                if (detail.text.isNotEmpty()) SelectionContainer { Text(detail.text) }
                detail.images.forEach { url ->
                    val image by produceState<ImageBitmap?>(null, url) { value = HotReason.image(url)?.asImageBitmap() }
                    image?.let { Image(it, null, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium), contentScale = ContentScale.FillWidth) }
                }
                if (detail.comments.isNotEmpty()) {
                    Text(Strings.comments, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    detail.comments.take(8).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = muted) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onArticle) { Text(Strings.viewArticle) }
                OutlinedButton({ onPost(detail?.post?.url ?: HotReason.CHANNEL) }) { Text(if (detail != null) Strings.openPost else Strings.openChannel) }
            }
            Text(Strings.reasonCredit, style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}
