package yenru0.yrkaier.nue.namu.ui.summary

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.summary.AiRun

@Composable
fun LiveUsage(run: AiRun) {
    fun elapsed() = ((SystemClock.elapsedRealtime() - run.since) / 1000).toInt()
    var seconds by remember(run.since) { mutableIntStateOf(elapsed()) }
    LaunchedEffect(run.since) {
        while (true) {
            seconds = elapsed()
            delay(250)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            Strings.liveUsage(seconds, run.tokens?.input, run.tokens?.output), Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(run::stop) { Text(Strings.stop) }
    }
}
