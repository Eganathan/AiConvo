package dev.eknath.aiconvo.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Gemini Nano running on the phone itself through Android AICore (ML Kit GenAI Prompt API).
 * No API key and no network; it only works on phones whose system provides AICore.
 */
object OnDeviceAi {

    enum class Availability(val message: String) {
        READY("Ready. Answers are made on this phone, even offline."),
        NEEDS_DOWNLOAD("This phone supports Gemini Nano. Android fetches the model once (use Wi-Fi); after that it runs offline."),
        DOWNLOADING("The model is downloading in the background."),
        UNSUPPORTED("This phone cannot run Gemini Nano. Pick another provider."),
    }

    private val model: GenerativeModel by lazy { Generation.getClient() }

    suspend fun availability(): Availability = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> Availability.READY
            FeatureStatus.DOWNLOADABLE -> Availability.NEEDS_DOWNLOAD
            FeatureStatus.DOWNLOADING -> Availability.DOWNLOADING
            else -> Availability.UNSUPPORTED
        }
    } catch (e: Exception) {
        Availability.UNSUPPORTED // no AICore, old Android, or a blocked bootloader all land here
    }

    fun download(): Flow<DownloadStatus> = model.download()

    /** The Prompt API has no separate system role in every version, so the instruction leads the prompt. */
    suspend fun generate(prompt: String, systemPrompt: String = ""): String? {
        val full = if (systemPrompt.isBlank()) prompt else "$systemPrompt\n\n$prompt"
        return model.generateContent(full).candidates.firstOrNull()?.text
    }

    /** Streams the answer as it is written. Each emission is the text so far, not a fragment. */
    fun stream(prompt: String): Flow<String> {
        var sofar = ""
        return model.generateContentStream(prompt).map { r ->
            sofar += r.candidates.firstOrNull()?.text.orEmpty()
            sofar
        }
    }
}
