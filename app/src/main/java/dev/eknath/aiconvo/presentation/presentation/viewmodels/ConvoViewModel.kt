package dev.eknath.aiconvo.presentation.presentation.viewmodels

import android.util.Log
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dev.eknath.aiconvo.ai.AiException
import dev.eknath.aiconvo.ai.ChatTurn
import dev.eknath.aiconvo.presentation.data.models.MathChallenge
import dev.eknath.aiconvo.presentation.data.models.QuoteData
import dev.eknath.aiconvo.presentation.data.models.RiddleData
import dev.eknath.aiconvo.presentation.enums.PROMPT_ACTIVITY
import dev.eknath.aiconvo.presentation.presentation.KoogHelper
import dev.eknath.aiconvo.presentation.presentation.states.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class ConvoViewModel(
    private val koogHelper: KoogHelper
) : ViewModel() {

    //conversations
    private val _covUiData: MutableStateFlow<List<Conv>> = MutableStateFlow(emptyList())
    val covUiData: StateFlow<List<Conv>> = _covUiData.asStateFlow()

    //currentQuote
    private val _quote: MutableState<QuoteData?> = mutableStateOf(null)
    val techQuote = _quote

    //currentQuote
    private val _mathChallenge: MutableStateFlow<Content<MathChallenge?>> =
        MutableStateFlow(Content(data = null))
    val mathChallenge = _mathChallenge.asStateFlow()

    //currentRiddle
    private val _riddle: MutableStateFlow<Content<RiddleData?>> =
        MutableStateFlow(Content(data = null))
    val riddle = _riddle

    //summary
    private val _summary: MutableStateFlow<ContentState<String?>> =
        MutableStateFlow(ContentState(null, state = UiState.Success))
    val summary = _summary

    //news
    private val _news: MutableStateFlow<ContentState<News?>> =
        MutableStateFlow(ContentState(null, state = UiState.Initial))
    val news: StateFlow<ContentState<News?>> = _news.asStateFlow()

    init {
        fetchATechQuote()
    }

    private var chatJob: Job? = null
    private val _busy = MutableStateFlow(false)

    /** True while a reply is on its way or being written; the input stays disabled meanwhile. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun generateContent(inputText: String) {
        if (_busy.value || inputText.isBlank()) return
        _covUiData.update { it + Conv(owner = Owner.USER, value = inputText.trim(), state = UiState.Success) }
        answer()
    }

    /** Asks again after a failure, reusing the same question. */
    fun retry() {
        if (_busy.value) return
        if (_covUiData.value.lastOrNull()?.state != UiState.Error) return
        _covUiData.update { it.dropLast(1) }
        answer()
    }

    fun stopAnswering() {
        chatJob?.cancel()
    }

    private fun answer() {
        val history = _covUiData.value
            .filter { it.state == UiState.Success && it.value.isNotBlank() }
            .map { ChatTurn(fromUser = it.owner == Owner.USER, text = it.value) }
        val reply = Conv(owner = Owner.AI, value = "", state = UiState.Loading)
        _covUiData.update { it + reply }
        _busy.value = true

        chatJob = viewModelScope.launch {
            fun show(text: String, state: UiState) = _covUiData.update { list ->
                list.map { if (it.id == reply.id) Conv(reply.id, Owner.AI, text, state) else it }
            }
            try {
                var latest = ""
                withTimeout(CHAT_TIMEOUT_MS) {
                    koogHelper.chat(history).collect { partial ->
                        latest = partial
                        show(partial, UiState.Success)
                    }
                }
                if (latest.isBlank()) show("The model sent back an empty answer. Try again.", UiState.Error)
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    show("The reply took too long. Try again.", UiState.Error)
                } else {
                    // Stop pressed (or the screen went away): keep what was written, drop an empty bubble.
                    _covUiData.update { list -> list.filterNot { it.id == reply.id && it.value.isBlank() } }
                    throw e
                }
            } catch (e: AiException) {
                show(e.message ?: "Something went wrong.", UiState.Error)
            } catch (e: Exception) {
                Log.e("ConvoViewModel", "chat failed", e)
                show(e.localizedMessage ?: "Something went wrong.", UiState.Error)
            } finally {
                _busy.value = false
            }
        }
    }

    fun fetchATechQuote() {
        viewModelScope.launch {
            val techQuote = prompt(PROMPT_ACTIVITY.TECH_QUOTE.prompt)
            _quote.value = techQuote(techQuote?.cleanJson().orEmpty())
        }
    }

    fun fetchARiddle() {
        viewModelScope.launch {
            _riddle.update { it.copy(state = UiState.Loading) }

            val riddleResponse = prompt(PROMPT_ACTIVITY.RIDDLE.prompt)
            val response = riddleData(riddleResponse?.cleanJson().orEmpty())
            _riddle.update {
                it.copy(
                    data = response,
                    state = if (response == null) UiState.Error else UiState.Success
                )
            }
            Log.e(
                "Test",
                "Question: ${riddle.value.data?.question} Answer: ${riddle.value?.data?.answer}"
            )
        }
    }

    fun fetchMathChallenge() {
        viewModelScope.launch {
            _mathChallenge.update { it.copy(state = UiState.Loading) }
            val promptResponse = prompt(PROMPT_ACTIVITY.MATH_CHALLENGE.prompt)
            val data = mathChallengeData(promptResponse?.cleanJson().orEmpty())

            _mathChallenge.update {
                it.copy(
                    data = data,
                    state = if (data != null) UiState.Success else UiState.Error
                )
            }
            Log.e(
                "Test",
                "MATH:  Question: ${mathChallenge.value?.data?.question} Answer: ${mathChallenge.value?.data?.answer} EXP: ${mathChallenge.value?.data?.explanation}"
            )
        }
    }

    fun fetchNews() {
        /*viewModelScope.launch {
            Log.e("Test", "Loading")
            _news.update { it.copy(state = UiState.Loading) }
            val promptResponse = prompt(PROMPT_ACTIVITY.TECH_AND_SCIENCE_NEWS.prompt)
            val response = newsData(promptResponse?.cleanJson().orEmpty())

            if (response != null) {
                _news.update { it.copy(value = response, state = UiState.Success) }
                Log.e("Test", "Res: ${news.value.value?.news?.map { it.headline }}")
            } else {
                _news.update { it.copy(value = null, state = UiState.Error) }
                Log.e("Test", "Failed")
            }
        }*/
    }

    fun summarizeArticle(url: String) {
        viewModelScope.launch {
            _summary.update { it.copy(state = UiState.Loading, value = null) }
            val promptResponse = prompt(PROMPT_ACTIVITY.SUMMARIZE_ARTICLE.prompt.plus(url))
            _summary.update {
                it.copy(
                    value = promptResponse,
                    state = if (promptResponse?.isNotBlank() == true) UiState.Success else UiState.Error
                )

            }

        }
    }

    private suspend fun prompt(input: String): String? {
        return try {
            koogHelper.generate(input)
        } catch (e: Exception) {
            Log.e("Error", e.localizedMessage.orEmpty())
            null
        }
    }

}

data class Content<T>(
    val data: T,
    val state: UiState = UiState.Initial
)

//datas
class Conv(
    val id: Long = nextConvId(),
    val owner: Owner,
    val value: String,
    val state: UiState
)

enum class Owner { AI, USER }

private val convIds = java.util.concurrent.atomic.AtomicLong(0)
private fun nextConvId(): Long = convIds.incrementAndGet()

private const val CHAT_TIMEOUT_MS = 120_000L


/** Pulls the JSON object out of a model reply, ignoring code fences and chatter around it. */
fun String.cleanJson(): String {
    val start = indexOf('{')
    val end = lastIndexOf('}')
    return if (start in 0 until end) substring(start, end + 1) else trim()
}




@JsonClass(generateAdapter = true)
data class NewsItem(
    val type: String,
    val headline: String,
    val summary: String,
    val link: String,
    val imageLink: String? = null
)

@JsonClass(generateAdapter = true)
data class News(val news: List<NewsItem>)


fun techQuote(input: String): QuoteData? {
    val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    val adapter = moshi.adapter(QuoteData::class.java)
    return try {
        adapter.fromJson(input)
    } catch (e: Exception) {
        null
    }
}


fun mathChallengeData(input: String): MathChallenge? {
    val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    val adapter = moshi.adapter(MathChallenge::class.java)
    return try {
        adapter.fromJson(input)
    } catch (e: Exception) {
        null
    }
}

data class ContentState<T>(
    val value: T,
    val state: UiState = UiState.Loading,
)
