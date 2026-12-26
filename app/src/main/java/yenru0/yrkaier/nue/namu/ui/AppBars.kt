package yenru0.yrkaier.nue.namu.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.Strings

@Composable
internal fun TopBar(status: String?, progress: Int, search: (@Composable () -> Unit)?) = Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        search?.invoke()
        if (status != null) Text(
            status, Modifier.padding(horizontal = 24.dp).padding(top = 4.dp, bottom = 10.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        )
        if (progress in 1..99) LinearProgressIndicator({ progress / 100f }, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun BottomBar(search: (@Composable () -> Unit)?, actions: @Composable RowScope.() -> Unit) = Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
    Column(Modifier.navigationBarsPadding()) {
        search?.invoke()
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), content = actions)
    }
}

@Composable
internal fun RowScope.BarAction(
    label: String, icon: Int, enabled: Boolean = true, busy: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface.copy(alpha = .38f)
    Column(
        Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
            .combinedClickable(enabled, role = Role.Button, onLongClickLabel = onLongClick?.let { Strings.pickPreset }, onLongClick = onLongClick, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
        else Icon(painterResource(icon), null, tint = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
