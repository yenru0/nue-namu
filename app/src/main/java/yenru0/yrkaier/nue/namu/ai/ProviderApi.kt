package yenru0.yrkaier.nue.namu.ai

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import yenru0.yrkaier.nue.namu.Strings

fun openConnection(provider: Provider, path: String): HttpURLConnection =
    (URL(provider.address.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
        connectTimeout = 20_000
        readTimeout = 180_000
        instanceFollowRedirects = false // 키를 다른 서버로 보내지 않는다
        if (provider.key.isNotEmpty()) setRequestProperty("Authorization", "Bearer ${provider.key}")
    }

fun errorDetail(body: String): String = runCatching {
    val json = JSONObject(body.trim().removePrefix("[").removeSuffix("]"))
    json.optJSONObject("error")?.optString("message") ?: json.optString("message")
}.getOrNull().orEmpty().ifEmpty { body }.trim().take(300)

fun httpError(code: Int, body: String, model: String?): String = when (code) {
    401 -> Strings.badKey
    429 -> Strings.quotaExceeded(errorDetail(body))
    404 -> Strings.modelNotFound(model, errorDetail(body))
    else -> Strings.apiError(code, errorDetail(body))
}

suspend fun listModels(provider: Provider): List<String> = withContext(Dispatchers.IO) {
    if (provider.kind == ApiKind.ANTHROPIC) {
        val client = AnthropicOkHttpClient.builder().apiKey(provider.key)
            .apply { if (provider.baseUrl.isNotEmpty()) baseUrl(provider.baseUrl) }.build()
        try {
            client.models().list().autoPager().map { it.id() }
        } finally {
            client.close()
        }
    } else {
        val connection = openConnection(provider, "/models")
        try {
            val code = connection.responseCode
            if (code != 200) throw IOException(httpError(code, connection.errorStream?.bufferedReader()?.readText().orEmpty(), null))
            val data = JSONObject(connection.inputStream.bufferedReader().readText()).getJSONArray("data")
            List(data.length()) { data.getJSONObject(it).getString("id").removePrefix("models/") }.sorted()
        } finally {
            connection.disconnect()
        }
    }
}
