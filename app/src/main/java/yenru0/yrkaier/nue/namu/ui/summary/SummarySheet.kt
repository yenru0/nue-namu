package yenru0.yrkaier.nue.namu.ui.summary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.started
import yenru0.yrkaier.nue.namu.summary.SummaryRunner
import yenru0.yrkaier.nue.namu.summary.SummaryState
import yenru0.yrkaier.nue.namu.ui.SheetTitle

@Composable
fun SummarySheet(
    run: SummaryRunner, state: SummaryState, onRetry: () -> Unit, onResearch: (() -> Unit)?,
    onLink: (String) -> Unit, onOpen: (String) -> Unit, onSettings: () -> Unit,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.running) { if (state.running) scroll.animateScrollTo(0) }
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(bottom = 24.dp)) {
        SheetTitle(R.drawable.ic_auto_awesome, state.title, Strings.aiSummary)
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (state.running) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                LiveUsage(run)
            }
            if (state.running && (state.progress != null || !state.started)) Text(state.progress ?: Strings.readingArticle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.text.isNotEmpty()) SelectionContainer { Text(state.text, style = MaterialTheme.typography.bodyLarge) }
            if (state.cards.isNotEmpty()) SelectionContainer { SummaryCards(state.cards, onLink, onOpen) }
            state.error?.let {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer) {
                    Text(it, Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            if (!state.running) {
                Column {
                    state.info?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (state.started) {
                        Text(Strings.summaryWarning, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onRetry) { Text(Strings.summarizeAgain) }
                    if (onResearch != null && state.started) FilledTonalButton(onResearch) { Text(Strings.moreInfo) }
                    if (state.error != null) OutlinedButton(onSettings) { Text(Strings.openSettings) }
                }
            }
        }
    }
}
