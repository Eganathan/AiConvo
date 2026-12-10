package dev.eknath.aiconvo.ai

import ai.koog.prompt.executor.clients.anthropic.AnthropicModels
import ai.koog.prompt.executor.clients.google.GoogleModels
import ai.koog.prompt.executor.clients.openai.OpenAIModels
import ai.koog.prompt.executor.clients.openrouter.OpenRouterModels
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel

/** Where the answers come from. Online providers need an API key; local ones need an address. */
enum class AiProvider(
    val label: String,
    val chip: String,
    val kind: Kind,
    val keyUrl: String? = null,
) {
    GEMINI("Google Gemini", "Gemini", Kind.ONLINE, "https://aistudio.google.com/app/apikey"),
    OPENAI("OpenAI", "OpenAI", Kind.ONLINE, "https://platform.openai.com/api-keys"),
    ANTHROPIC("Anthropic Claude", "Claude", Kind.ONLINE, "https://console.anthropic.com/settings/keys"),
    OPENROUTER("OpenRouter (many models)", "OpenRouter", Kind.ONLINE, "https://openrouter.ai/keys"),
    OLLAMA("Ollama (your own computer)", "Ollama", Kind.LOCAL_SERVER),
    GEMINI_NANO("This phone (Gemini Nano)", "On-device", Kind.ON_DEVICE);

    enum class Kind { ONLINE, LOCAL_SERVER, ON_DEVICE }

    val needsKey get() = kind == Kind.ONLINE

    /** Curated picks. Ollama is free text because its models are whatever the user has pulled. */
    val models: List<LLModel>
        get() = when (this) {
            GEMINI -> listOf(GoogleModels.Gemini2_5Flash, GoogleModels.Gemini2_5Pro, GoogleModels.Gemini3_5Flash)
            OPENAI -> listOf(OpenAIModels.Chat.GPT5Mini, OpenAIModels.Chat.GPT4_1Mini, OpenAIModels.Chat.GPT5)
            ANTHROPIC -> listOf(AnthropicModels.Haiku_4_5, AnthropicModels.Sonnet_5, AnthropicModels.Opus_5)
            OPENROUTER -> listOf(
                OpenRouterModels.GPT5Mini,
                OpenRouterModels.Claude5Sonnet,
                OpenRouterModels.Gemini2_5Flash,
                OpenRouterModels.DeepSeekV30324,
            )
            OLLAMA, GEMINI_NANO -> emptyList()
        }

    val defaultModelId: String
        get() = when (this) {
            OLLAMA -> "llama3.2"
            GEMINI_NANO -> "gemini-nano" // chosen by the system, shown for display only
            else -> models.first().id
        }

    fun modelFor(id: String): LLModel =
        models.firstOrNull { it.id == id }
            ?: LLModel(LLMProvider.Ollama, id, listOf(LLMCapability.Completion))

    companion object {
        const val DEFAULT_OLLAMA_URL = "http://10.0.2.2:11434" // the host computer, seen from the emulator
    }
}
