package dev.eknath.aiconvo.ai

/** One turn of a conversation, independent of which provider answers. */
data class ChatTurn(val fromUser: Boolean, val text: String)

/** A failure the person can act on: [message] is written for them, not for a log. */
class AiException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Turns a provider exception into a sentence about what to do. */
fun Throwable.toFriendlyMessage(provider: AiProvider): String {
    val raw = (message ?: "").lowercase()
    return when {
        this is kotlinx.coroutines.TimeoutCancellationException ->
            "${provider.label} took too long to answer. Check the connection and try again."
        "401" in raw || "403" in raw || "api key" in raw || "unauthor" in raw || "permission" in raw ->
            "${provider.label} did not accept the API key. Check it in Settings."
        "429" in raw || "quota" in raw || "rate" in raw ->
            "${provider.label} says you are out of quota or sending too fast. Wait a moment or change the model."
        "404" in raw || "not found" in raw ->
            "${provider.label} does not know this model. Pick another one in Settings."
        this is java.net.UnknownHostException || "unable to resolve" in raw ->
            if (provider.kind == AiProvider.Kind.LOCAL_SERVER) "Cannot find the Ollama address. Check it in Settings."
            else "No internet connection."
        this is java.net.ConnectException || "failed to connect" in raw || "connection refused" in raw ->
            if (provider.kind == AiProvider.Kind.LOCAL_SERVER) "Cannot reach Ollama. Is it running and on the same network?"
            else "Could not connect to ${provider.label}."
        this is java.io.IOException -> "Network problem talking to ${provider.label}. Try again."
        else -> "${provider.label} could not answer: ${message ?: "unknown error"}"
    }
}

/** Keeps the newest turns that fit; small on-device models cannot take a long transcript. */
fun List<ChatTurn>.trimmed(maxChars: Int): List<ChatTurn> {
    var used = 0
    val kept = ArrayDeque<ChatTurn>()
    for (turn in asReversed()) {
        if (kept.isNotEmpty() && used + turn.text.length > maxChars) break
        kept.addFirst(turn)
        used += turn.text.length
    }
    return kept.toList()
}
