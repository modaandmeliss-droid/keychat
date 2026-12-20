package dev.keychat.data

import android.content.Context

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val secrets = SecretStore(context)

    var activeType: ProviderType
        get() = ProviderType.entries.firstOrNull { it.name == prefs.getString("active", null) } ?: ProviderType.GEMINI
        set(value) = prefs.edit().putString("active", value.name).apply()

    var systemPrompt: String
        get() = prefs.getString("system", "").orEmpty()
        set(value) = prefs.edit().putString("system", value).apply()

    fun config(type: ProviderType) = ProviderConfig(
        type = type,
        baseUrl = prefs.getString("${type.name}.url", null) ?: type.defaultBaseUrl,
        model = prefs.getString("${type.name}.model", null) ?: type.defaultModel,
        apiKey = secrets.get("${type.name}.key").orEmpty(),
    )

    fun save(config: ProviderConfig) {
        val name = config.type.name
        prefs.edit()
            .putString("$name.url", config.baseUrl)
            .putString("$name.model", config.model)
            .apply()
        secrets.put("$name.key", config.apiKey)
    }
}
