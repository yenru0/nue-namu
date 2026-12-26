package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.ui.plainItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> Choice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) =
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        options.forEachIndexed { i, (value, label) ->
            SegmentedButton(value == selected, { onSelect(value) }, SegmentedButtonDefaults.itemShape(i, options.size)) { Text(label) }
        }
    }

@Composable
internal fun Label(text: String) = Text(text, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)

@Composable
internal fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) = ListItem(
    headlineContent = { Text(title) },
    trailingContent = { Switch(checked, null) },
    colors = plainItem, modifier = Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
)

@Composable
internal fun AddRow(text: String, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(text, color = MaterialTheme.colorScheme.primary) },
    leadingContent = { Icon(painterResource(R.drawable.ic_add), null, tint = MaterialTheme.colorScheme.primary) },
    colors = plainItem, modifier = Modifier.clickable(onClick = onClick),
)
