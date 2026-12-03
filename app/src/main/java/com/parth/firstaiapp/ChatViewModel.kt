package com.parth.firstaiapp

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ChatUiState {
    object Initial : ChatUiState()
    // Each state after Initial carries the prompt so the screen can keep showing it.
    data class Loading(val prompt: String) : ChatUiState()
    data class Success(val prompt: String, val response: String, val tokenCount: Int) : ChatUiState()
    data class Error(
        val prompt: String,
        val message: String? = null,
        @param:StringRes val messageResId: Int? = null
    ) : ChatUiState()
}

class ChatViewModel : ViewModel() {
    private val _uiState = MutableStateFlow<ChatUiState>(ChatUiState.Initial)
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    // Initialize the Gemini model using Firebase AI
    // We explicitly use GenerativeBackend.googleAI() as requested.
    private val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = "gemini-3.5-flash-lite"
    )

    fun sendMessage(prompt: String) {
        if (prompt.isBlank()) return

        _uiState.value = ChatUiState.Loading(prompt)

        viewModelScope.launch {
            try {
                // Launch token counting and content generation concurrently
                // This prevents waiting for countTokens to finish before starting generation
                // coroutineScope rethrows a failure from either call here, so the catch below
                // can show it. Without it, the failure cancels launch itself and crashes the app.
                val (tokens, response) = coroutineScope {
                    val countDeferred = async { model.countTokens(prompt) }
                    val responseDeferred = async { model.generateContent(prompt) }
                    countDeferred.await().totalTokens to responseDeferred.await()
                }

                val responseText = response.text
                if (responseText != null) {
                    _uiState.value = ChatUiState.Success(
                        prompt = prompt,
                        response = responseText,
                        tokenCount = tokens
                    )
                } else {
                    _uiState.value = ChatUiState.Error(prompt, messageResId = R.string.empty_response)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                if (e.localizedMessage != null) {
                    _uiState.value = ChatUiState.Error(prompt, message = e.localizedMessage)
                } else {
                    _uiState.value = ChatUiState.Error(prompt, messageResId = R.string.unknown_error)
                }
            }
        }
    }
}
