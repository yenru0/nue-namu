package yenru0.yrkaier.nue.namu.ai

import java.net.URI
import yenru0.yrkaier.nue.namu.Strings

enum class ApiKind(val label: String) { ANTHROPIC("Claude"), OPENAI(Strings.openAiCompatible) }

data class Provider(val name: String, val kind: ApiKind, val baseUrl: String, val key: String = "") {
    val needsKey get() = kind == ApiKind.ANTHROPIC && key.isEmpty()
    val address get() = if (kind == ApiKind.OPENAI && GEMINI in baseUrl) "https://$GEMINI/v1beta/openai" else baseUrl

    private companion object {
        const val GEMINI = "generativelanguage.googleapis.com"
    }
}

data class Preset(val provider: String, val model: String) {
    val label get() = "$provider/$model"
}

data class AiConfig(val providers: List<Provider>, val presets: List<Preset>, val selected: String) {
    val current: Preset? get() = presets.firstOrNull { it.label == selected } ?: presets.firstOrNull()
    fun provider(name: String) = providers.firstOrNull { it.name == name }

    fun withProvider(oldName: String?, provider: Provider): AiConfig {
        if (oldName == null) return copy(providers = providers.filter { it.name != provider.name } + provider)
        val renamed = current?.let { if (it.provider == oldName) it.copy(provider = provider.name) else it }
        return AiConfig(
            providers.map { if (it.name == oldName) provider else it },
            presets.map { if (it.provider == oldName) it.copy(provider = provider.name) else it },
            renamed?.label.orEmpty(),
        )
    }

    fun withoutProvider(name: String) = copy(providers = providers.filter { it.name != name }, presets = presets.filter { it.provider != name })
    fun withPreset(preset: Preset) = copy(presets = (presets + preset).distinct(), selected = preset.label)
    fun withoutPreset(preset: Preset) = copy(presets = presets - preset)

    companion object {
        val DEFAULT = AiConfig(
            listOf(Provider("anthropic", ApiKind.ANTHROPIC, ""), Provider("openai", ApiKind.OPENAI, "https://api.openai.com/v1")),
            listOf("claude-opus-5-6", "claude-sonnet-5-6", "claude-haiku-5-5").map { Preset("anthropic", it) },
            "anthropic/claude-opus-5-6",
        )

        fun isValidUrl(url: String) = runCatching { URI(url.trim()).run { scheme == "https" && !host.isNullOrEmpty() } }.getOrDefault(false)
    }
}
