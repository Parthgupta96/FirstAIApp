package com.parth.firstaiapp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RoastUiState(
    val style: Style = Style.EXAMPLES,
    /** The code that was sent, shown at the top of the card. */
    val code: String = "",
    val reply: String = "",
    val isBusy: Boolean = false,
    /** The Error(message) state: when set, the screen shows it in a card with Retry. */
    val error: String? = null
) {
    // Only parsed once the stream ends: a half-written reply would just fail to parse.
    val roast: Roast? = if (isBusy) null else parseRoast(reply)
}

/** An AndroidViewModel gets the Application, which it needs to check the network and read strings. */
class RoastViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(RoastUiState())
    val uiState: StateFlow<RoastUiState> = _uiState.asStateFlow()

    // One model per style, built once and reused for every roast. A model's system instruction is
    // fixed when it is built, which is why each style needs its own.
    private val models = Style.entries.associateWith(::modelFor)

    fun selectStyle(style: Style) = _uiState.update { it.copy(style = style) }

    fun roast(code: String) {
        val state = _uiState.value
        if (code.isBlank() || state.isBusy) return

        // Offline: show the message at once, without calling the model.
        if (!getApplication<Application>().isOnline()) {
            _uiState.value = state.copy(code = code, reply = "", error = offlineMessage)
            return
        }

        _uiState.value = state.copy(code = code, reply = "", isBusy = true, error = null)
        viewModelScope.launch {
            try {
                // The same code goes to every style, so only the system instruction differs.
                // Retried only until the first text arrives; see collectWithRetry.
                collectWithRetry({ models.getValue(state.style).generateContentStream(code) }) { text ->
                    _uiState.update { it.copy(reply = it.reply + text) }
                }
                val empty = getApplication<Application>().getString(R.string.empty_response)
                _uiState.update { it.copy(isBusy = false, error = if (it.reply.isBlank()) empty else null) }
            } catch (e: Exception) {
                ensureActive() // If the screen's scope was cancelled, leave without touching state.
                e.printStackTrace()
                // Keeps any text that arrived before the failure.
                _uiState.update { it.copy(isBusy = false, error = e.toAiError().message) }
            }
        }
    }

    /** Roasts the same code again, in the style that is selected now. */
    fun retry() {
        val state = _uiState.value
        if (state.error != null) roast(state.code)
    }
}
