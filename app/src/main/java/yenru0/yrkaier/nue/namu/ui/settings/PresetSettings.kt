package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.AiConfig
import yenru0.yrkaier.nue.namu.ai.Preset
import yenru0.yrkaier.nue.namu.ai.listModels
import yenru0.yrkaier.nue.namu.ui.plainItem

@Composable
fun PresetList(ai: AiConfig, onSelect: (Preset) -> Unit, onChange: (AiConfig) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    ai.presets.forEach { preset ->
        val selected = preset == ai.current
        ListItem(
            headlineContent = { Text(preset.label) },
            supportingContent = if (ai.provider(preset.provider)?.needsKey != false) ({ Text(Strings.presetNeedsKey) }) else null,
            leadingContent = { RadioButton(selected, null) },
            trailingContent = { IconButton({ onChange(ai.withoutPreset(preset)) }) { Icon(painterResource(R.drawable.ic_close), Strings.deletePreset) } },
            colors = plainItem,
            modifier = Modifier.selectable(selected, role = Role.RadioButton) { onSelect(preset) },
        )
    }
    AddRow(Strings.addPreset) { adding = true }
    if (adding) PresetDialog(ai, { onChange(ai.withPreset(it)); adding = false }) { adding = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetDialog(ai: AiConfig, onSave: (Preset) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var provider by remember { mutableStateOf(ai.current?.provider?.let(ai::provider) ?: ai.providers.firstOrNull()) }
    var model by remember { mutableStateOf("") }
    var models by remember(provider) { mutableStateOf<List<String>>(emptyList()) }
    var status by remember(provider) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(Strings.addPreset) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ai.providers.isEmpty()) Text(Strings.addEndpointFirst)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ai.providers.forEach { FilterChip(it == provider, { provider = it }, { Text(it.name) }) }
                }
                OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text(Strings.modelId) }, singleLine = true)
                provider?.let { p ->
                    TextButton({
                        status = Strings.loading
                        scope.launch {
                            status = try {
                                val list = listModels(p)
                                if (p == provider) models = list
                                if (list.isEmpty()) Strings.noModels else null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Strings.modelsFailed(e.message)
                            }
                        }
                    }, enabled = !p.needsKey) { Text(Strings.loadModels) }
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                LazyColumn(Modifier.heightIn(max = 220.dp)) {
                    items(models.filter { it.contains(model.trim(), ignoreCase = true) }) {
                        Text(it, Modifier.fillMaxWidth().clickable { model = it }.padding(vertical = 10.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton({ onSave(Preset(provider!!.name, model.trim())) }, enabled = provider != null && model.isNotBlank()) { Text(Strings.add) } },
        dismissButton = { TextButton(onClose) { Text(Strings.cancel) } },
    )
}
