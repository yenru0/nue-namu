package yenru0.yrkaier.nue.namu.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlin.reflect.KProperty
import org.json.JSONArray
import org.json.JSONObject
import yenru0.yrkaier.nue.namu.Strings
import yenru0.yrkaier.nue.namu.ai.AiConfig
import yenru0.yrkaier.nue.namu.ai.ApiKind
import yenru0.yrkaier.nue.namu.ai.Preset
import yenru0.yrkaier.nue.namu.ai.Provider
import yenru0.yrkaier.nue.namu.search.SearchChoice
import yenru0.yrkaier.nue.namu.search.SearchKind

enum class AutoSave(val label: String) { ALWAYS(Strings.always), WIFI(Strings.wifiOnly), OFF(Strings.off) }

enum class NightMode(val label: String) { SYSTEM(Strings.followSystem), OFF(Strings.off), ON(Strings.on) }

private class Setting<T>(private val prefs: SharedPreferences, initial: T, private val write: SharedPreferences.Editor.(T) -> Unit) {
    private var current by mutableStateOf(initial)

    operator fun getValue(owner: Any?, property: KProperty<*>) = current

    operator fun setValue(owner: Any?, property: KProperty<*>, value: T) {
        prefs.edit { write(value) }
        current = value
    }
}

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val vault = KeyVault()

    init {
        migrateSearch()
    }

    var nightMode by choice("night", NightMode.entries, NightMode.SYSTEM)
    var textZoom by number("text_zoom", 100)
    var searchAtBottom by flag("search_bottom", false)
    var adBlock by flag("ad_block", true)
    var siteHeader by flag("site_header", false)
    var autoSave by choice("auto_save", AutoSave.entries, AutoSave.ALWAYS)
    var saveCap by number("save_cap", 200)
    var summaryCards by flag("summary_cards", true)
    var searches by Setting(prefs, readSearches()) { writeSearches(it) }
    var ai by Setting(prefs, readAi()) { writeAi(it) }

    private fun flag(key: String, default: Boolean) = Setting(prefs, prefs.getBoolean(key, default)) { putBoolean(key, it) }

    private fun number(key: String, default: Int) = Setting(prefs, prefs.getInt(key, default)) { putInt(key, it) }

    private fun <T : Enum<T>> choice(key: String, options: List<T>, default: T) =
        Setting(prefs, options.firstOrNull { it.name == prefs.getString(key, null) } ?: default) { putString(key, it.name) }

    fun searchChoice(kind: SearchKind) = SearchChoice(
        kind, prefs.getString("search_address_$kind", null).orEmpty(),
        prefs.getString("search_key_$kind", null)?.let { runCatching { vault.decrypt(it) }.getOrNull() }.orEmpty(),
    )

    private fun readSearches(): List<SearchChoice> {
        val names = prefs.getString("search_kind", null).orEmpty().split(',')
        return SearchKind.entries.filter { it.name in names }.map(::searchChoice)
    }

    private fun SharedPreferences.Editor.writeSearches(value: List<SearchChoice>) {
        putString("search_kind", value.joinToString(",") { it.kind.name })
        for (choice in value) {
            putString("search_address_${choice.kind}", choice.address)
            putString("search_key_${choice.kind}", if (choice.key.isEmpty()) null else vault.encrypt(choice.key))
        }
    }

    private fun migrateSearch() {
        val url = prefs.getString("search_url", null) ?: return
        prefs.edit {
            putString("search_kind", SearchKind.CUSTOM.name)
            putString("search_address_${SearchKind.CUSTOM}", url)
            putString("search_key_${SearchKind.CUSTOM}", prefs.getString("search_key", null))
            remove("search_url")
            remove("search_key")
        }
    }

    private fun readAi(): AiConfig {
        val json = prefs.getString("ai", null)?.let(::JSONObject) ?: return legacyAi()
        return AiConfig(
            json.getJSONArray("providers").objects().map {
                val key = it.getString("key")
                Provider(
                    it.getString("name"), ApiKind.valueOf(it.getString("kind")), it.getString("url"),
                    if (key.isEmpty()) "" else runCatching { vault.decrypt(key) }.getOrDefault(""),
                )
            },
            json.getJSONArray("presets").objects().map { Preset(it.getString("provider"), it.getString("model")) },
            json.getString("selected"),
        )
    }

    private fun SharedPreferences.Editor.writeAi(value: AiConfig) {
        val json = JSONObject()
            .put("providers", JSONArray(value.providers.map {
                JSONObject().put("name", it.name).put("kind", it.kind.name).put("url", it.baseUrl)
                    .put("key", if (it.key.isEmpty()) "" else vault.encrypt(it.key))
            }))
            .put("presets", JSONArray(value.presets.map { JSONObject().put("provider", it.provider).put("model", it.model) }))
            .put("selected", value.selected)
        putString("ai", json.toString()).remove("api_key").remove("model")
    }

    private fun legacyAi(): AiConfig {
        val key = prefs.getString("api_key", null)?.let { runCatching { vault.decrypt(it) }.getOrNull() }.orEmpty()
        val model = prefs.getString("model", null)
        val base = AiConfig.DEFAULT
        return base.copy(
            providers = base.providers.map { if (it.kind == ApiKind.ANTHROPIC) it.copy(key = key) else it },
            selected = base.presets.firstOrNull { it.model == model }?.label ?: base.selected,
        )
    }

    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
}
