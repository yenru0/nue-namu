package yenru0.yrkaier.nue.namu.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.painterResource
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.NightMode
import yenru0.yrkaier.nue.namu.wiki.NamuUrl

@Composable
internal fun AppMenu(page: Page, night: Boolean, onOpen: (String) -> Unit, onRefresh: () -> Unit, onNight: (NightMode) -> Unit, onShow: (Overlay) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_more_vert), Strings.more) }
    DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.medium) {
        @Composable
        fun item(label: String, icon: Int, enabled: Boolean = true, action: () -> Unit) = DropdownMenuItem(
            { Text(label) }, { open = false; action() },
            leadingIcon = { Icon(painterResource(icon), null) }, enabled = enabled,
        )
        item(Strings.randomArticle, R.drawable.ic_shuffle) { onOpen(NamuUrl.RANDOM) }
        item(Strings.history, R.drawable.ic_history) { onShow(Overlay.HISTORY) }
        item(Strings.graph, R.drawable.ic_hub) { onShow(Overlay.GRAPH) }
        item(Strings.refresh, R.drawable.ic_refresh, page.offline == null, onRefresh)
        HorizontalDivider()
        item(Strings.pastRevisions, R.drawable.ic_article, page.title != null) { onOpen(NamuUrl.history(page.title!!)) }
        item(Strings.viewSource, R.drawable.ic_code, page.title != null) { onOpen(NamuUrl.raw(page.originalUrl)) }
        HorizontalDivider()
        item(if (night) Strings.nightOff else Strings.nightOn, R.drawable.ic_dark_mode) { onNight(if (night) NightMode.OFF else NightMode.ON) }
        item(Strings.settings, R.drawable.ic_settings) { onShow(Overlay.SETTINGS) }
    }
}
