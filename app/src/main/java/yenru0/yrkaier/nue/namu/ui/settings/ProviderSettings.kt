package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.AiConfig
import yenru0.yrkaier.nue.namu.ai.ApiKind
import yenru0.yrkaier.nue.namu.ai.Provider
import yenru0.yrkaier.nue.namu.ui.plainItem

@Composable
fun ProviderList(ai: AiConfig, onChange: (AiConfig) -> Unit) {
    var editing by remember { mutableStateOf<Provider?>(null) }
    var adding by remember { mutableStateOf(false) }
    ai.providers.forEach { p ->
        ListItem(
            headlineContent = { Text(p.name) },
            supportingContent = { Text(listOf(p.baseUrl.ifEmpty { Strings.claudeDefaultAddress }, if (p.key.isEmpty()) Strings.noKey else Strings.keySaved).joinToString(" · ")) },
            leadingContent = { Icon(painterResource(R.drawable.ic_key), null) },
            colors = plainItem, modifier = Modifier.clickable { editing = p },
        )
    }
    AddRow(Strings.addEndpoint) { adding = true }
    if (adding || editing != null) {
        val close = { adding = false; editing = null }
        ProviderDialog(
            editing, ai.providers.map { it.name },
            onSave = { onChange(ai.withProvider(editing?.name, it)); close() },
            onDelete = { onChange(ai.withoutProvider(it.name)); close() }, onClose = close,
        )
    }
}

@Composable
private fun ProviderDialog(old: Provider?, names: List<String>, onSave: (Provider) -> Unit, onDelete: (Provider) -> Unit, onClose: () -> Unit) {
    var kind by remember { mutableStateOf(old?.kind ?: ApiKind.OPENAI) }
    var name by remember { mutableStateOf(old?.name.orEmpty()) }
    var url by remember { mutableStateOf(old?.baseUrl.orEmpty()) }
    var key by remember { mutableStateOf("") }
    val urlOk = AiConfig.isValidUrl(url) || kind == ApiKind.ANTHROPIC && url.isBlank()
    val nameOk = name.isNotBlank() && '/' !in name && (name.trim() == old?.name || name.trim() !in names)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (old == null) Strings.addEndpoint else old.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                if (old == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApiKind.entries.forEach { FilterChip(it == kind, { kind = it }, { Text(it.label) }) }
                }
                OutlinedTextField(name, { name = it }, label = { Text(Strings.endpointName) }, singleLine = true, isError = name.isNotEmpty() && !nameOk)
                OutlinedTextField(
                    url, { url = it }, label = { Text(if (kind == ApiKind.ANTHROPIC) Strings.addressOptional else Strings.address) },
                    singleLine = true, isError = url.isNotEmpty() && !urlOk,
                    supportingText = { if (url.isNotEmpty() && !urlOk) Text(Strings.httpsOnly) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    key, { key = it }, label = { Text(if (old?.key.isNullOrEmpty()) Strings.apiKey else Strings.newApiKey) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (old != null) TextButton({ onDelete(old) }) { Text(Strings.deleteEndpoint, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton({ onSave(Provider(name.trim(), kind, url.trim(), key.trim().ifEmpty { old?.key.orEmpty() })) }, enabled = nameOk && urlOk) { Text(Strings.save) }
        },
        dismissButton = { TextButton(onClose) { Text(Strings.cancel) } },
    )
}
