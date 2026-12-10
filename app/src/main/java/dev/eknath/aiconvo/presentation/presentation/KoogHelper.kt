package dev.eknath.aiconvo.presentation.presentation

import ai.koog.agents.core.agent.AIAgent
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.llms.all.simpleAnthropicExecutor
import ai.koog.prompt.executor.llms.all.simpleGoogleAIExecutor
import ai.koog.prompt.executor.llms.all.simpleOllamaAIExecutor
import ai.koog.prompt.executor.llms.all.simpleOpenAIExecutor
import ai.koog.prompt.executor.llms.all.simpleOpenRouterExecutor
import ai.koog.prompt.executor.model.ResolvedModel
import ai.koog.prompt.streaming.StreamFrame
import android.util.Log
import dev.eknath.aiconvo.ai.AiException
import dev.eknath.aiconvo.ai.AiProvider
import dev.eknath.aiconvo.ai.AiSettings
import dev.eknath.aiconvo.ai.ChatTurn
import dev.eknath.aiconvo.ai.OnDeviceAi
import dev.eknath.aiconvo.ai.toFriendlyMessage
import dev.eknath.aiconvo.ai.trimmed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.withTimeout

/** One place that talks to a model. Screens call [generate] or [chat]; which model answers is a setting. */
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

    private val model get() = settings.provider.modelFor(settings.modelId)

    /** One-shot call used by the activities (riddles, maths, summaries). Returns null on any failure. */
    suspend fun generate(prompt: String, systemPrompt: String = ""): String? {
        return try {
            if (settings.provider == AiProvider.GEMINI_NANO) return OnDeviceAi.generate(prompt, systemPrompt)
            val agent = AIAgent(
                promptExecutor = executor,
                llmModel = model,
                systemPrompt = systemPrompt
            )
            withTimeout(TIMEOUT_MS) { agent.run(prompt) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("KoogHelper", "${settings.provider} / ${settings.modelId}: ${e.message}", e)
            null
        }
    }

    /**
     * A conversation turn with the earlier turns as context. Emits the whole reply so far each time,
     * so the screen can simply show the latest value. Failures arrive as [AiException] with a readable message.
     */
    fun chat(history: List<ChatTurn>, systemPrompt: String = CHAT_SYSTEM): Flow<String> {
        val provider = settings.provider
        val turns = history.trimmed(if (provider == AiProvider.GEMINI_NANO) 3_000 else 60_000)
        val source: Flow<String> = if (provider == AiProvider.GEMINI_NANO) {
            OnDeviceAi.stream(buildTranscript(turns, systemPrompt))
        } else {
            val p = prompt("chat") {
                system(systemPrompt)
                turns.forEach { if (it.fromUser) user(it.text) else assistant(it.text) }
            }
            flow {
                emitAll(
                    executor.executeStreaming(p, ResolvedModel(model), emptyList())
                        .filterIsInstance<StreamFrame.TextDelta>()
                        .map { it.text }
                        .runningFold("") { acc, piece -> acc + piece }
                        .drop(1)
                )
            }
        }
        return source.catch { e ->
            if (e is CancellationException) throw e
            Log.e("KoogHelper", "${provider} / ${settings.modelId}: ${e.message}", e)
            throw AiException(e.toFriendlyMessage(provider), e)
        }
    }

    private fun buildTranscript(turns: List<ChatTurn>, system: String): String = buildString {
        appendLine(system)
        appendLine()
        turns.forEach { appendLine(if (it.fromUser) "User: ${it.text}" else "Assistant: ${it.text}") }
        append("Assistant:")
    }

    companion object {
        private const val TIMEOUT_MS = 60_000L
        const val CHAT_SYSTEM =
            "You are a friendly, concise assistant in a mobile chat app. Answer in Markdown when it helps " +
                "(short lists, **bold**, code in fenced blocks), and keep replies short enough to read on a phone."
    }
}
