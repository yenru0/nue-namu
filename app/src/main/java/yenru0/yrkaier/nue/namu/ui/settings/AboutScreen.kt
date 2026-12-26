package yenru0.yrkaier.nue.namu.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import yenru0.yrkaier.nue.namu.BuildConfig
import yenru0.yrkaier.nue.namu.R
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ui.FullScreen
import yenru0.yrkaier.nue.namu.ui.Group
import yenru0.yrkaier.nue.namu.ui.SectionTitle
import yenru0.yrkaier.nue.namu.ui.plainItem

private val LIBRARIES = listOf(
    Triple("AndroidX · Jetpack Compose", "Apache License 2.0", "https://github.com/androidx/androidx"),
    Triple("Kotlin", "Apache License 2.0", "https://github.com/JetBrains/kotlin"),
    Triple("kotlinx.coroutines", "Apache License 2.0", "https://github.com/Kotlin/kotlinx.coroutines"),
    Triple("Anthropic Java SDK", "Apache License 2.0", "https://github.com/anthropics/anthropic-sdk-java"),
    Triple("OkHttp", "Apache License 2.0", "https://github.com/square/okhttp"),
    Triple("Jackson", "Apache License 2.0", "https://github.com/FasterXML/jackson"),
    Triple("OpenTelemetry Java", "Apache License 2.0", "https://github.com/open-telemetry/opentelemetry-java"),
    Triple("jsonschema-generator", "Apache License 2.0", "https://github.com/victools/jsonschema-generator"),
    Triple("Swagger Annotations", "Apache License 2.0", "https://github.com/swagger-api/swagger-core"),
    Triple("SLF4J", "MIT License", "https://github.com/qos-ch/slf4j"),
    Triple("Standard Webhooks", "MIT License", "https://github.com/standard-webhooks/standard-webhooks"),
)

@Composable
fun AboutScreen(onClose: () -> Unit) = FullScreen(Strings.about, onClose) { padding ->
    val links = LocalUriHandler.current
    @Composable
    fun row(title: String, note: String, url: String) = ListItem(
        { Text(title) }, Modifier.clickable { runCatching { links.openUri(url) } }, supportingContent = { Text(note) }, colors = plainItem,
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(bottom = 24.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            Box(Modifier.padding(bottom = 12.dp).size(96.dp).clip(CircleShape), Alignment.Center) {
                for (layer in listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
                    Image(painterResource(layer), null, Modifier.requiredSize(144.dp))
                }
            }
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(Strings.version(BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Group { row(Strings.articleLicense, "CC BY-NC-SA 2.0 KR", "https://creativecommons.org/licenses/by-nc-sa/2.0/kr/") }
        SectionTitle(Strings.openSource)
        Group { for ((name, license, url) in LIBRARIES) row(name, license, url) }
        Text(
            Strings.disclaimer, Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
