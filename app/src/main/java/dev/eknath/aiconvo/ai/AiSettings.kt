package dev.eknath.aiconvo.ai

import android.content.Context

/** Everything the user chose in the settings dialog. Keys are kept per provider so switching never loses one. */
data class AiSettings(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKeys: Map<AiProvider, String> = emptyMap(),
    val modelIds: Map<AiProvider, String> = emptyMap(),
    val ollamaUrl: String = AiProvider.DEFAULT_OLLAMA_URL,
) {
    val apiKey get() = apiKeys[provider].orEmpty()
    val modelId get() = modelIds[provider]?.takeIf { it.isNotBlank() } ?: provider.defaultModelId

    val isConfigured: Boolean
        get() = when (provider.kind) {
            AiProvider.Kind.ONLINE -> apiKey.isNotBlank()
            AiProvider.Kind.LOCAL_SERVER -> ollamaUrl.isNotBlank() && modelId.isNotBlank()
            AiProvider.Kind.ON_DEVICE -> true // whether the phone supports it is checked live, see OnDeviceAi
        }

    /** Only online providers need the internet; a computer on the same network does not. */
    val needsInternet get() = provider.kind == AiProvider.Kind.ONLINE
}

private const val PREF_NAME = "aiConvoPref"
private const val LEGACY_GEMINI_KEY = "_userApiKey" // what versions before 2.0 stored
private const val LEGACY_EMPTY = "default_value"

fun Context.loadAiSettings(): AiSettings {
    val p = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    val keys = AiProvider.entries.associateWith { p.getString("key_${it.name}", "").orEmpty() }.toMutableMap()
    if (keys[AiProvider.GEMINI].isNullOrBlank()) {
        p.getString(LEGACY_GEMINI_KEY, null)?.takeIf { it != LEGACY_EMPTY }?.let { keys[AiProvider.GEMINI] = it }
    }
    val provider = p.getString("provider", null)
        ?.let { name -> AiProvider.entries.firstOrNull { it.name == name } }
        ?: AiProvider.GEMINI
    return AiSettings(
        provider = provider,
        apiKeys = keys,
        modelIds = AiProvider.entries.associateWith { p.getString("model_${it.name}", "").orEmpty() },
        ollamaUrl = p.getString("ollama_url", AiProvider.DEFAULT_OLLAMA_URL).orEmpty(),
    )
}

fun Context.saveAiSettings(s: AiSettings) {
    getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().apply {
        putString("provider", s.provider.name)
        putString("ollama_url", s.ollamaUrl)
        AiProvider.entries.forEach {
            putString("key_${it.name}", s.apiKeys[it].orEmpty())
            putString("model_${it.name}", s.modelIds[it].orEmpty())
        }
        remove(LEGACY_GEMINI_KEY)
    }.apply()
}
