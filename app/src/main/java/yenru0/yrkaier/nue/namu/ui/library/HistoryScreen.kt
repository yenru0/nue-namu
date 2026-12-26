package yenru0.yrkaier.nue.namu.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Visit
import yenru0.yrkaier.nue.namu.data.formatDate
import yenru0.yrkaier.nue.namu.ui.EmptyState
import yenru0.yrkaier.nue.namu.ui.FullScreen

@Composable
fun HistoryScreen(visits: List<Visit>, onSort: (Boolean) -> Unit, onClear: () -> Unit, onOpen: (Visit) -> Unit, onClose: () -> Unit) = FullScreen(
    Strings.history, onClose,
    actions = { if (visits.isNotEmpty()) TextButton(onClear) { Text(Strings.clearAll) } },
) { padding ->
    if (visits.isEmpty()) {
        EmptyState(R.drawable.ic_history, Strings.historyEmpty, Modifier.padding(padding))
    } else LazyColumn(contentPadding = padding) {
        item {
            var frequent by rememberSaveable { mutableStateOf(false) }
            Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
                FilterChip(!frequent, { frequent = false; onSort(false) }, { Text(Strings.sortRecent) })
                FilterChip(frequent, { frequent = true; onSort(true) }, { Text(Strings.sortFrequent) })
            }
        }
        items(visits, key = { it.title }) { v ->
            ListItem(
                headlineContent = { Text(v.title) },
                supportingContent = { Text("${formatDate(v.visitedAt)} · ${Strings.visits(v.count)}") },
                leadingContent = { Icon(painterResource(R.drawable.ic_article), null) },
                modifier = Modifier.clickable { onOpen(v) },
            )
        }
    }
}
