package yenru0.yrkaier.nue.namu.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Library
import yenru0.yrkaier.nue.namu.data.Revision
import yenru0.yrkaier.nue.namu.data.SavedDocument
import yenru0.yrkaier.nue.namu.data.Source
import yenru0.yrkaier.nue.namu.data.Stored
import yenru0.yrkaier.nue.namu.data.describe
import yenru0.yrkaier.nue.namu.data.formatDate
import yenru0.yrkaier.nue.namu.ui.EmptyState
import yenru0.yrkaier.nue.namu.ui.FullScreen
import yenru0.yrkaier.nue.namu.ui.Group
import yenru0.yrkaier.nue.namu.ui.plainItem

private class Deletion(val title: String, val text: String, val run: () -> Unit)

@Composable
fun LibraryScreen(
    library: Library, visits: Map<String, Int>, onOpen: (Revision) -> Unit, onOpenSource: (Source) -> Unit,
    onGraph: () -> Unit, onDeleteStored: (Set<Stored>) -> Unit, onClose: () -> Unit,
) = FullScreen(Strings.library, onClose, actions = {
    ExportButton(library.documents.isNotEmpty(), library.exporting, library::export)
    ClearButton(!library.exporting, library::counts, onDeleteStored)
    IconButton(onGraph) { Icon(painterResource(R.drawable.ic_hub), Strings.graph) }
}) { padding ->
    val documents = library.documents
    var deleting by remember { mutableStateOf<Deletion?>(null) }
    var auto by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val shown = remember(documents, auto) {
        if (auto == null) documents else documents.mapNotNull { d ->
            val kept = SavedDocument(d.title, d.revisions.filter { it.auto == auto }, if (auto == true) emptyList() else d.sources)
            kept.takeIf { it.revisions.isNotEmpty() || it.sources.isNotEmpty() }
        }
    }
    if (documents.isEmpty()) {
        EmptyState(R.drawable.ic_bookmarks, Strings.libraryEmpty, Modifier.padding(padding))
    } else LazyColumn(contentPadding = padding) {
        item {
            Text(
                Strings.libraryTotal(documents.size, documents.sumOf { it.revisions.size }, library.storageBytes / 1048576.0),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                listOf(null to Strings.all, false to Strings.manualSave, true to Strings.autoSave).forEach { (value, label) ->
                    FilterChip(auto == value, { auto = value }, { Text(label) })
                }
                Spacer(Modifier.weight(1f))
                if (auto == true && shown.isNotEmpty()) TextButton({
                    deleting = Deletion(Strings.deleteAutoTitle, "", library::deleteAutoSaved)
                }) { Text(Strings.clearAll) }
            }
        }
        if (shown.isEmpty()) item { Text(Strings.noMatch, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(shown, key = { it.title }) { document ->
            Group {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(document.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    visits[document.title]?.let {
                        Text(Strings.visits(it), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                document.revisions.forEach { r ->
                    SavedRow(R.drawable.ic_article, describe(r), Strings.savedAt(formatDate(r.savedAt), r.auto), { onOpen(r) }) {
                        deleting = Deletion(Strings.deleteRevisionTitle, "${r.title}\n${describe(r)}") { library.delete(r) }
                    }
                }
                document.sources.forEach { s ->
                    SavedRow(R.drawable.ic_code, Strings.source, describe(s), { onOpenSource(s) }) {
                        deleting = Deletion(Strings.deleteSourceTitle, "${s.title}\n${Strings.sourceOf(describe(s))}") { library.delete(s) }
                    }
                }
            }
        }
    }
    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            icon = { Icon(painterResource(R.drawable.ic_delete), null) },
            title = { Text(d.title) },
            text = if (d.text.isEmpty()) null else ({ Text(d.text) }),
            confirmButton = { TextButton({ d.run(); deleting = null }) { Text(Strings.delete) } },
            dismissButton = { TextButton({ deleting = null }) { Text(Strings.cancel) } },
        )
    }
}

@Composable
private fun SavedRow(icon: Int, title: String, note: String, onOpen: () -> Unit, onDelete: () -> Unit) = ListItem(
    headlineContent = { Text(title, style = MaterialTheme.typography.bodyMedium) },
    supportingContent = { Text(note, style = MaterialTheme.typography.bodySmall) },
    leadingContent = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) },
    trailingContent = { IconButton(onDelete) { Icon(painterResource(R.drawable.ic_delete), Strings.delete) } },
    colors = plainItem, modifier = Modifier.clickable(onClick = onOpen),
)
