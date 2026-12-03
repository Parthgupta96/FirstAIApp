package com.parth.firstaiapp

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

sealed class ChatUiState {
    object Initial : ChatUiState()

    /** Each state after Initial carries the prompt so the screen can keep showing it. */
    sealed class Exchange : ChatUiState() {
        abstract val prompt: String
        abstract val tokenCount: Int? // Null until countTokens() answers.
    }

    /** Waiting for the first piece of text. */
    data class Loading(
        override val prompt: String,
        override val tokenCount: Int? = null
    ) : Exchange()

    /** Text has started arriving. [total] stays null until the stream ends or is stopped. */
    data class Reply(
        override val prompt: String,
        override val tokenCount: Int?,
        val response: String,
        val ttft: Duration,
        val total: Duration? = null,
        val stopped: Boolean = false
    ) : Exchange()

    /** Stopped by the user before any text arrived. */
    data class Cancelled(
        override val prompt: String,
        override val tokenCount: Int?
    ) : Exchange()

    /** [partialResponse] keeps any text that arrived before the failure. */
    data class Error(
        override val prompt: String,
        override val tokenCount: Int? = null,
        val partialResponse: String = "",
        val message: String? = null,
        @param:StringRes val messageResId: Int? = null
    ) : Exchange()

    val isBusy: Boolean
        get() = this is Loading || (this is Reply && total == null)
}

class ChatViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<ChatUiState>(ChatUiState.Initial)
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    // Initialize the Gemini model using Firebase AI
    // We explicitly use GenerativeBackend.googleAI() as requested.
    private val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = "gemini-3.5-flash-lite"
    )

    private var replyJob: Job? = null
    private var startedAt: TimeMark? = null

    fun sendMessage(prompt: String) {
        if (prompt.isBlank() || _uiState.value.isBusy) return

        _uiState.value = ChatUiState.Loading(prompt)
        // A monotonic clock only moves forward, so changing the phone's clock can't skew timings.
        val start = TimeSource.Monotonic.markNow()
        startedAt = start

        replyJob = viewModelScope.launch {
            try {
                // Counts tokens alongside the stream. coroutineScope waits for both, and rethrows a
                // failure from either here so the catch below can show it.
                coroutineScope {
                    launch { showTokenCount(model.countTokens(prompt).totalTokens) }

                    // The stream is a cold Flow: the request starts at collect(), which then runs
                    // this block once per chunk. A chunk can hold several tokens, or no text.
                    model.generateContentStream(prompt).collect { chunk ->
                        val text = chunk.text
                        if (!text.isNullOrEmpty()) appendChunk(text, start.elapsedNow())
                    }
                    finishReply(start.elapsedNow())
                }
            } catch (e: Exception) {
                // After stop(), leave quietly instead of showing the cancellation as an error.
                ensureActive()
                e.printStackTrace()
                showError(e.localizedMessage)
            }
        }
    }

    fun stop() {
        if (!_uiState.value.isBusy) return
        // Cancelling the coroutine also cancels collect(), which closes the network request.
        replyJob?.cancel()
        _uiState.update { state ->
            when (state) {
                is ChatUiState.Loading -> ChatUiState.Cancelled(state.prompt, state.tokenCount)
                is ChatUiState.Reply -> state.copy(total = startedAt?.elapsedNow(), stopped = true)
                else -> state
            }
        }
    }

    private fun showTokenCount(count: Int) = _uiState.update { state ->
        when (state) {
            is ChatUiState.Loading -> state.copy(tokenCount = count)
            is ChatUiState.Reply -> state.copy(tokenCount = count)
            is ChatUiState.Error -> state.copy(tokenCount = count)
            else -> state
        }
    }

    private fun appendChunk(text: String, elapsed: Duration) = _uiState.update { state ->
        when (state) {
            // First text: this moment is the time to first token.
            is ChatUiState.Loading ->
                ChatUiState.Reply(state.prompt, state.tokenCount, response = text, ttft = elapsed)
            is ChatUiState.Reply -> state.copy(response = state.response + text)
            else -> state
        }
    }

    private fun finishReply(elapsed: Duration) = _uiState.update { state ->
        when (state) {
            is ChatUiState.Reply -> state.copy(total = elapsed)
            // The stream ended without any text.
            is ChatUiState.Loading -> ChatUiState.Error(
                state.prompt, state.tokenCount, messageResId = R.string.empty_response
            )
            else -> state
        }
    }

    private fun showError(message: String?) = _uiState.update { state ->
        when (state) {
            // The reply itself finished; only the token count failed. Keep the reply.
            is ChatUiState.Reply if state.total != null -> state
            is ChatUiState.Exchange -> ChatUiState.Error(
                prompt = state.prompt,
                tokenCount = state.tokenCount,
                partialResponse = (state as? ChatUiState.Reply)?.response.orEmpty(),
                message = message,
                messageResId = R.string.unknown_error
            )
            else -> state
        }
    }
}
