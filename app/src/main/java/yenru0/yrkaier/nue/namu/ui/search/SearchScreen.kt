package yenru0.yrkaier.nue.namu.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Visit
import yenru0.yrkaier.nue.namu.ui.SectionTitle

@Composable
fun SearchPill(onClick: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Surface(onClick, modifier.fillMaxWidth().height(56.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Row(Modifier.padding(start = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_search), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Strings.searchWiki, Modifier.weight(1f).padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
            )
            trailing()
        }
    }
}

@Composable
fun SearchScreen(
    atBottom: Boolean, trending: List<String>, recent: List<Visit>,
    suggest: suspend (String) -> List<String>?, local: suspend (String) -> List<String>,
    onWhy: (String) -> Unit, onGo: (String) -> Unit, onSearch: (String) -> Unit, onVisit: (Visit) -> Unit, onRandom: () -> Unit, onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var query by remember { mutableStateOf("") }
    var names by remember { mutableStateOf<List<String>>(emptyList()) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query) {
        if (query.isBlank()) { names = emptyList(); return@LaunchedEffect }
        delay(150)
        val mine = local(query)
        names = mine
        suggest(query)?.let { names = (mine.take(2) + it).distinct() }
    }

    val field = @Composable {
        TextField(
            query, { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).focusRequester(focus),
            placeholder = { Text(Strings.searchHint) },
            singleLine = true, shape = CircleShape,
            leadingIcon = { IconButton(onClose) { Icon(painterResource(R.drawable.ic_arrow_back), Strings.closeSearch) } },
            trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(painterResource(R.drawable.ic_close), Strings.clear) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onGo(query) }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.safeDrawingPadding()) {
            if (!atBottom) field()
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
                if (query.isBlank()) {
                    item {
                        SuggestionChip(
                            onRandom, { Text(Strings.randomArticle) }, Modifier.padding(horizontal = 16.dp),
                            icon = { Icon(painterResource(R.drawable.ic_shuffle), null, Modifier.size(18.dp)) },
                        )
                    }
                    if (trending.isNotEmpty()) {
                        item { SectionTitle(Strings.trending, R.drawable.ic_trending_up) }
                        val rows = (trending.size + 1) / 2
                        item {
                            Card(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Row(Modifier.padding(vertical = 8.dp)) {
                                    listOf(trending.take(rows) to 0, trending.drop(rows) to rows).forEach { (part, offset) ->
                                        Column(Modifier.weight(1f)) {
                                            part.forEachIndexed { i, name -> TrendingRow(offset + i + 1, name, { keyboard?.hide(); onWhy(name) }) { onGo(name) } }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (recent.isNotEmpty()) {
                        item { SectionTitle(Strings.recentArticles, R.drawable.ic_history) }
                        items(recent.take(15), key = { it.title }) { ResultRow(R.drawable.ic_history, it.title) { onVisit(it) } }
                    }
                } else {
                    item { ResultRow(R.drawable.ic_article, query.trim(), Strings.goToArticle) { onGo(query) } }
                    item { ResultRow(R.drawable.ic_travel_explore, query.trim(), Strings.searchEverything) { onSearch(query) } }
                    if (names.isNotEmpty()) item { HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
                    itemsIndexed(names, key = { _, it -> it }) { _, name -> ResultRow(R.drawable.ic_search, name) { onGo(name) } }
                }
            }
            if (atBottom) field()
        }
    }
}

@Composable
private fun TrendingRow(rank: Int, name: String, onWhy: () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$rank", Modifier.width(26.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium,
            color = if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        IconButton(onWhy, Modifier.size(44.dp)) {
            Icon(painterResource(R.drawable.ic_help), Strings.reasonOf(name), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResultRow(icon: Int, title: String, note: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = note?.let { { Text(it) } },
        leadingContent = { Icon(painterResource(icon), null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
