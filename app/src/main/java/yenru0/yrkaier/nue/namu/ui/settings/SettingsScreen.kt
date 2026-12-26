package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import yenru0.yrkaier.nue.namu.BuildConfig
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.AutoSave
import yenru0.yrkaier.nue.namu.data.Library
import yenru0.yrkaier.nue.namu.data.NightMode
import yenru0.yrkaier.nue.namu.data.Settings
import yenru0.yrkaier.nue.namu.ui.FullScreen
import yenru0.yrkaier.nue.namu.ui.Group
import yenru0.yrkaier.nue.namu.ui.SectionTitle
import yenru0.yrkaier.nue.namu.ui.plainItem

@Composable
fun SettingsScreen(settings: Settings, library: Library, onClose: () -> Unit) {
    var about by rememberSaveable { mutableStateOf(false) }
    SettingsList(settings, library, { about = true }, onClose)
    if (about) AboutScreen { about = false }
}

@Composable
private fun SettingsList(settings: Settings, library: Library, onAbout: () -> Unit, onClose: () -> Unit) = FullScreen(Strings.settings, onClose) { padding ->
    Column(Modifier.verticalScroll(rememberScrollState()).padding(padding).imePadding().padding(bottom = 24.dp)) {
        SectionTitle(Strings.display)
        Group {
            Label(Strings.searchPosition)
            Choice(listOf(false to Strings.top, true to Strings.bottom), settings.searchAtBottom, { settings.searchAtBottom = it })
        }
        Group {
            Label(Strings.nightMode)
            Choice(NightMode.entries.map { it to it.label }, settings.nightMode, { settings.nightMode = it })
        }
        Group {
            Label(Strings.textSize(settings.textZoom))
            Slider(
                settings.textZoom.toFloat(), { settings.textZoom = it.roundToInt() }, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                valueRange = 70f..170f, steps = 9,
            )
        }
        Group {
            SwitchRow(Strings.adBlock, settings.adBlock, { settings.adBlock = it })
            SwitchRow(Strings.siteHeader, settings.siteHeader, { settings.siteHeader = it })
        }
        SectionTitle(Strings.save)
        Group {
            Label(Strings.autoSaveTitle)
            Choice(AutoSave.entries.map { it to it.label }, settings.autoSave, { settings.autoSave = it })
        }
        SaveCapGroup(settings.saveCap, library)
        SectionTitle(Strings.aiSummary)
        Group {
            Label(Strings.endpoints)
            ProviderList(settings.ai, { settings.ai = it })
        }
        Group {
            Label(Strings.webSearch)
            SearchChooser(settings.searches, settings::searchChoice, { settings.searches = it })
        }
        Group {
            Label(Strings.summaryStyle)
            Choice(listOf(true to Strings.styleCards, false to Strings.styleText), settings.summaryCards, { settings.summaryCards = it })
        }
        Group {
            Label(Strings.presets)
            PresetList(settings.ai, { settings.ai = settings.ai.copy(selected = it.label) }, { settings.ai = it })
        }
        Spacer(Modifier.height(16.dp))
        Group {
            ListItem({ Text(Strings.about) }, Modifier.clickable(onClick = onAbout), supportingContent = { Text(Strings.version(BuildConfig.VERSION_NAME)) }, colors = plainItem)
        }
    }
}
