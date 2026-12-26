package yenru0.yrkaier.nue.namu.ui.summary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.AiConfig
import yenru0.yrkaier.nue.namu.ai.Preset
import yenru0.yrkaier.nue.namu.ui.SheetTitle
import yenru0.yrkaier.nue.namu.ui.settings.PresetList

@Composable
fun PresetSheet(ai: AiConfig, onChange: (AiConfig) -> Unit, onSettings: () -> Unit, onSelect: (Preset) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        SheetTitle(R.drawable.ic_auto_awesome, Strings.presets)
        PresetList(ai, onSelect, onChange)
        TextButton(onSettings, Modifier.padding(horizontal = 16.dp)) { Text(Strings.endpointSettings) }
    }
}
