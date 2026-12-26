package yenru0.yrkaier.nue.namu.ui.library

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Source
import yenru0.yrkaier.nue.namu.data.describe
import yenru0.yrkaier.nue.namu.ui.FullScreen

@Composable
fun SourceScreen(source: Source, load: suspend (Source) -> String, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val text by produceState<String?>(null, source) { value = runCatching { load(source) }.getOrElse { Strings.cannotReadSource(it.message) } }
    val lines = remember(text) { text?.lines().orEmpty() }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val body = text
        if (uri != null && body != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(body.toByteArray()) } }.isSuccess
            }
            Toast.makeText(context, if (ok) Strings.exported else Strings.exportFailed, Toast.LENGTH_SHORT).show()
        }
    }
    val fileName = source.title.replace(Regex("[\\\\/:*?\"<>|]"), "_") + (if (source.label.isEmpty()) "" else "_${source.label}") + ".txt"
    FullScreen(source.title, onClose, actions = { TextButton({ export.launch(fileName) }, enabled = text != null) { Text(Strings.export) } }) { padding ->
        SelectionContainer(Modifier.padding(padding)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                item {
                    DisableSelectionText(Strings.sourceOf(describe(source)))
                }
                items(lines) { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun DisableSelectionText(text: String) = androidx.compose.foundation.text.selection.DisableSelection {
    Text(text, Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
}
