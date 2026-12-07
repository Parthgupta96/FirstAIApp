package com.parth.firstaiapp

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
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
    val error: String? = null,
    /** Shown when [error] is null, e.g. when the model sent nothing back. */
    @param:StringRes val errorRes: Int? = null
) {
    // Only parsed once the stream ends: a half-written reply would just fail to parse.
    val roast: Roast? = if (isBusy) null else parseRoast(reply)
    val failed: Boolean get() = error != null || errorRes != null
}

class RoastViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(RoastUiState())
    val uiState: StateFlow<RoastUiState> = _uiState.asStateFlow()

    // One model per style, built once and reused for every roast. A model's system instruction is
    // fixed when it is built, which is why each style needs its own.
    private val models = Style.entries.associateWith(::modelFor)

    fun selectStyle(style: Style) = _uiState.update { it.copy(style = style) }

    fun roast(code: String) {
        val state = _uiState.value
        if (code.isBlank() || state.isBusy) return

        _uiState.value = state.copy(code = code, reply = "", isBusy = true, error = null, errorRes = null)
        viewModelScope.launch {
            try {
                // The same code goes to every style, so only the system instruction differs.
                models.getValue(state.style).generateContentStream(code).collect { chunk ->
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) _uiState.update { it.copy(reply = it.reply + text) }
                }
                _uiState.update {
                    it.copy(isBusy = false, errorRes = if (it.reply.isBlank()) R.string.empty_response else null)
                }
            } catch (e: Exception) {
                ensureActive() // If the screen's scope was cancelled, leave without touching state.
                e.printStackTrace()
                // Keeps any text that arrived before the failure.
                _uiState.update {
                    it.copy(isBusy = false, error = e.localizedMessage, errorRes = R.string.unknown_error)
                }
            }
        }
    }
}
