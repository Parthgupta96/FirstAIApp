package com.parth.firstaiapp

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ChatUiState {
    object Initial : ChatUiState()
    object Loading : ChatUiState()
    data class Success(val response: String, val tokenCount: Int) : ChatUiState()
    data class Error(val message: String? = null, @param:StringRes val messageResId: Int? = null) : ChatUiState()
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

        _uiState.value = ChatUiState.Loading

        viewModelScope.launch {
            try {
                // Launch token counting and content generation concurrently
                // This prevents waiting for countTokens to finish before starting generation
                val countDeferred = async { model.countTokens(prompt) }
                val responseDeferred = async { model.generateContent(prompt) }

                val tokens = countDeferred.await().totalTokens
                val response = responseDeferred.await()

                val responseText = response.text
                if (responseText != null) {
                    _uiState.value = ChatUiState.Success(
                        response = responseText,
                        tokenCount = tokens
                    )
                } else {
                    _uiState.value = ChatUiState.Error(messageResId = R.string.empty_response)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                if (e.localizedMessage != null) {
                    _uiState.value = ChatUiState.Error(message = e.localizedMessage)
                } else {
                    _uiState.value = ChatUiState.Error(messageResId = R.string.unknown_error)
                }
            }
        }
    }
}
