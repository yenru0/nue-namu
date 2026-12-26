package yenru0.yrkaier.nue.namu.ui.library

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Stored
import yenru0.yrkaier.nue.namu.data.formatDate

@Composable
internal fun ClearButton(enabled: Boolean, counts: suspend () -> Map<Stored, Int>, onDelete: (Set<Stored>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }, enabled = enabled) { Icon(painterResource(R.drawable.ic_delete), Strings.clearStored) }
    if (!open) return
    val stored by produceState(emptyMap<Stored, Int>()) { value = counts() }
    var chosen by remember { mutableStateOf(emptySet<Stored>()) }
    AlertDialog(
        onDismissRequest = { open = false },
        icon = { Icon(painterResource(R.drawable.ic_delete), null) },
        title = { Text(Strings.clearStored) },
        text = {
            Column {
                for (kind in Stored.entries) {
                    val count = stored[kind] ?: 0
                    val checked = kind in chosen
                    Row(
                        Modifier.fillMaxWidth().toggleable(checked, count > 0, Role.Checkbox) { chosen = if (it) chosen + kind else chosen - kind }
                            .padding(vertical = 12.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Checkbox(checked, null, enabled = count > 0)
                        Text(kind.label, Modifier.weight(1f))
                        Text(Strings.items(count))
                    }
                }
            }
        },
        confirmButton = { TextButton({ onDelete(chosen); open = false }, enabled = chosen.isNotEmpty()) { Text(Strings.delete) } },
        dismissButton = { TextButton({ open = false }) { Text(Strings.cancel) } },
    )
}

@Composable
internal fun ExportButton(enabled: Boolean, busy: Boolean, onExport: (Uri, (Boolean) -> Unit) -> Unit) {
    val context = LocalContext.current.applicationContext
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) onExport(uri) { ok -> Toast.makeText(context, if (ok) Strings.exported else Strings.exportFailed, Toast.LENGTH_SHORT).show() }
    }
    TextButton({ picker.launch(Strings.exportFile(formatDate(System.currentTimeMillis()).take(10))) }, enabled = enabled && !busy) {
        Text(if (busy) Strings.exporting else Strings.export)
    }
}
