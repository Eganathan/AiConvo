package dev.eknath.aiconvo.presentation.presentation

import ai.koog.agents.core.agent.AIAgent
import ai.koog.prompt.executor.llms.all.simpleAnthropicExecutor
import ai.koog.prompt.executor.llms.all.simpleGoogleAIExecutor
import ai.koog.prompt.executor.llms.all.simpleOllamaAIExecutor
import ai.koog.prompt.executor.llms.all.simpleOpenAIExecutor
import ai.koog.prompt.executor.llms.all.simpleOpenRouterExecutor
import android.util.Log
import dev.eknath.aiconvo.ai.AiProvider
import dev.eknath.aiconvo.ai.AiSettings
import dev.eknath.aiconvo.ai.OnDeviceAi

/** One place that talks to a model. Screens call [generate]; which model answers is a setting. */
class KoogHelper(private val settings: AiSettings) {

    private val executor by lazy {
        when (settings.provider) {
            AiProvider.GEMINI -> simpleGoogleAIExecutor(settings.apiKey)
            AiProvider.OPENAI -> simpleOpenAIExecutor(settings.apiKey)
            AiProvider.ANTHROPIC -> simpleAnthropicExecutor(settings.apiKey)
            AiProvider.OPENROUTER -> simpleOpenRouterExecutor(settings.apiKey)
            AiProvider.OLLAMA -> simpleOllamaAIExecutor(settings.ollamaUrl.trim())
            AiProvider.GEMINI_NANO -> error("Gemini Nano does not use a Koog executor")
        }
    }

    suspend fun generate(prompt: String, systemPrompt: String = ""): String? {
        return try {
            if (settings.provider == AiProvider.GEMINI_NANO) return OnDeviceAi.generate(prompt, systemPrompt)
            val agent = AIAgent(
                promptExecutor = executor,
                llmModel = settings.provider.modelFor(settings.modelId),
                systemPrompt = systemPrompt
            )
            agent.run(prompt)
        } catch (e: Exception) {
            Log.e("KoogHelper", "${settings.provider} / ${settings.modelId}: ${e.message}", e)
            null
        }
    }
}
