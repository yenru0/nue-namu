package yenru0.yrkaier.nue.namu.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.wiki.TocItem

@Composable
fun TocSheet(items: List<TocItem>, onOpen: (TocItem) -> Unit) {
    SheetTitle(R.drawable.ic_toc, Strings.toc)
    if (items.isEmpty()) Text(Strings.noToc, Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp))
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        items(items) { item ->
            val top = item.level <= 1
            Text(
                item.text,
                Modifier.fillMaxWidth().clickable { onOpen(item) }
                    .padding(start = (24 + 18 * (item.level - 1).coerceAtLeast(0)).dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
                style = if (top) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                color = if (top) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
