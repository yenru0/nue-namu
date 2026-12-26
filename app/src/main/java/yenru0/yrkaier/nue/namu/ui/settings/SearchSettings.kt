package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.search.SearchChoice
import yenru0.yrkaier.nue.namu.search.SearchKind

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchChooser(current: List<SearchChoice>, stored: (SearchKind) -> SearchChoice, onChange: (List<SearchChoice>) -> Unit) {
    var editing by remember { mutableStateOf<SearchChoice?>(null) }
    FlowRow(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
        FilterChip(current.isEmpty(), { onChange(emptyList()) }, { Text(Strings.off) })
        for (kind in SearchKind.entries) {
            val on = current.any { it.kind == kind }
            FilterChip(on, {
                if (on) onChange(current.filter { it.kind != kind })
                else if (kind.takesKey) editing = stored(kind)
                else onChange(current + stored(kind))
            }, { Text(kind.label) })
        }
    }
    editing?.let { old -> SearchDialog(old, { onChange(current + it); editing = null }) { editing = null } }
}

@Composable
private fun SearchDialog(old: SearchChoice, onSave: (SearchChoice) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(old.address) }
    var key by remember { mutableStateOf(old.key) }
    var status by remember { mutableStateOf<String?>(null) }
    val choice = SearchChoice(old.kind, address.trim(), key.trim())
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(old.kind.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                val wrong = address.isNotEmpty() && !choice.ready
                if (old.kind.needsAddress) OutlinedTextField(
                    address, { address = it; status = null }, isError = wrong,
                    label = { Text(if (old.kind == SearchKind.CUSTOM) Strings.webSearchAddress else Strings.searchServer) },
                    placeholder = { Text("http://192.168.0.2:8000") },
                    supportingText = if (wrong) ({ Text(Strings.webSearchInvalid) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    key, { key = it; status = null }, label = { Text(Strings.webSearchKey) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton({
                        status = Strings.loading
                        scope.launch {
                            status = try {
                                Strings.searchFound(withContext(Dispatchers.IO) { choice.endpoint.search("나무위키") }.size)
                            } catch (e: IOException) {
                                Strings.searchFailed(e.message)
                            }
                        }
                    }, enabled = choice.ready) { Text(Strings.webSearchTest) }
                    status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = { TextButton({ onSave(choice) }, enabled = choice.ready) { Text(Strings.save) } },
        dismissButton = { TextButton(onClose) { Text(Strings.cancel) } },
    )
}
