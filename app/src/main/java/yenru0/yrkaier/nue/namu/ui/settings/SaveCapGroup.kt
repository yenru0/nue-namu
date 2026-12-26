package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Library
import yenru0.yrkaier.nue.namu.ui.Group

private val saveCaps = listOf(200 to "200MB", 500 to "500MB", 1024 to "1GB", 2048 to "2GB", 5120 to "5GB", 10240 to "10GB", 0 to Strings.unlimited)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SaveCapGroup(cap: Int, library: Library) = Group {
    var lowering by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val used = library.autoBytes / 1048576f
    Label(Strings.capTitle)
    if (cap > 0) LinearProgressIndicator(
        { (used / cap).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
    )
    Text(
        Strings.capUsage(used, saveCaps.firstOrNull { it.first == cap && it.first > 0 }?.second),
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall,
    )
    FlowRow(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
        saveCaps.forEach { (size, label) ->
            FilterChip(cap == size, { if (size in 1..<used.toInt() + 1) lowering = size to label else library.changeCap(size) }, { Text(label) })
        }
    }
    lowering?.let { (size, label) ->
        AlertDialog(
            onDismissRequest = { lowering = null },
            icon = { Icon(painterResource(R.drawable.ic_delete), null) },
            title = { Text(Strings.lowerCapTitle(label)) },
            text = { Text(Strings.lowerCapNote) },
            confirmButton = { TextButton({ library.changeCap(size); lowering = null }) { Text(Strings.lower) } },
            dismissButton = { TextButton({ lowering = null }) { Text(Strings.cancel) } },
        )
    }
}
