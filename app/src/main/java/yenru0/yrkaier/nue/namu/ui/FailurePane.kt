package yenru0.yrkaier.nue.namu.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.data.Revision
import yenru0.yrkaier.nue.namu.data.describe
import yenru0.yrkaier.nue.namu.wiki.NamuUrl

@Composable
fun FailurePane(failure: Failure, saved: Revision?, onRetry: () -> Unit, onOpen: (Revision) -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val message = when {
                failure.crashed -> Strings.pageCrashed
                NamuUrl.isNamu(failure.url) -> Strings.cannotConnect
                else -> Strings.cannotReadSaved
            }
            Icon(
                painterResource(if (failure.crashed) R.drawable.ic_refresh else R.drawable.ic_cloud_off), null,
                Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline,
            )
            Text(message, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
            Button(onRetry) { Text(Strings.retry) }
            if (saved != null) FilledTonalButton({ onOpen(saved) }) { Text(Strings.openSavedCopy(describe(saved))) }
        }
    }
}
