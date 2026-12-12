package com.parth.firstaiapp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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

    /** [message] is shown in a card with Retry. [partialResponse] keeps any text that arrived first. */
    data class Error(
        override val prompt: String,
        val message: String,
        override val tokenCount: Int? = null,
        val partialResponse: String = ""
    ) : Exchange()

    val isBusy: Boolean
        get() = this is Loading || (this is Reply && total == null)
}

/** An AndroidViewModel gets the Application, which it needs to check the network and read strings. */
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow<ChatUiState>(ChatUiState.Initial)
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    // The plain chat needs no system instruction or config.
    private val model = safeModel()

    private var replyJob: Job? = null
    private var startedAt: TimeMark? = null

    fun sendMessage(prompt: String) {
        if (prompt.isBlank() || _uiState.value.isBusy) return

        // Offline: show the message at once, without calling the model.
        if (!getApplication<Application>().isOnline()) {
            _uiState.value = ChatUiState.Error(prompt, offlineMessage)
            return
        }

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
                    // Retried only until the first text arrives; see collectWithRetry.
                    collectWithRetry({ model.generateContentStream(prompt) }) { text ->
                        appendChunk(text, start.elapsedNow())
                    }
                    finishReply(start.elapsedNow())
                }
            } catch (e: Exception) {
                // After stop(), leave quietly instead of showing the cancellation as an error.
                ensureActive()
                e.printStackTrace()
                showError(e.toAiError().message)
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
                state.prompt, getApplication<Application>().getString(R.string.empty_response), state.tokenCount
            )
            else -> state
        }
    }

    /** Sends the prompt of the failed request again. */
    fun retry() {
        val state = _uiState.value as? ChatUiState.Error ?: return
        sendMessage(state.prompt)
    }

    private fun showError(message: String) = _uiState.update { state ->
        when (state) {
            // The reply itself finished; only the token count failed. Keep the reply.
            is ChatUiState.Reply if state.total != null -> state
            is ChatUiState.Exchange -> ChatUiState.Error(
                prompt = state.prompt,
                message = message,
                tokenCount = state.tokenCount,
                partialResponse = (state as? ChatUiState.Reply)?.response.orEmpty()
            )
            else -> state
        }
    }
}
