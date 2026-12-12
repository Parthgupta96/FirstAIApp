package com.parth.firstaiapp

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

sealed interface AiError {
    val message: String
    val retry: Boolean
}
data class Temporary(override val message: String) : AiError { override val retry = true }
data class Permanent(override val message: String) : AiError { override val retry = false }

fun Throwable.toAiError(): AiError = when {
    this is java.io.IOException || cause is java.io.IOException ->
        Temporary("No internet. Connect and tap Retry.")
    this is QuotaExceededException -> Temporary("Too many people are using this right now. Trying again…")
    this is ServerException -> Temporary("The AI is busy. Trying again…")
    this is RequestTimeoutException -> Temporary("This is taking too long. Check your internet.")
    this is PromptBlockedException -> Permanent("That request was blocked. Try different words.")
    this is ResponseStoppedException -> Permanent("The AI stopped before finishing. Try again.")
    this is InvalidAPIKeyException || this is ServiceDisabledException ->
        Permanent("The app isn't set up correctly. Please update it.")
    else -> Permanent("Something went wrong. Tap Retry.")
}

suspend fun <T> withRetry(times: Int = 3, block: suspend () -> T): T {
    var wait = 1_000L
    repeat(times - 1) {
        try {
            return block()
        } catch (e: Throwable) {
            if (e is CancellationException || !e.toAiError().retry) throw e
            delay(wait + Random.nextLong(250))
            wait *= 2
        }
    }
    return block()
}

/**
 * Every model in the app is built here, so all of them share the same model name, backend and
 * 30-second timeout. [systemInstruction] and [generationConfig] are what differ between screens.
 */
fun safeModel(
    systemInstruction: String? = null,
    generationConfig: GenerationConfig? = null,
): GenerativeModel = Firebase.ai(backend = GenerativeBackend.googleAI())
    .generativeModel(
        modelName = "gemini-3.5-flash-lite",
        generationConfig = generationConfig,
        systemInstruction = systemInstruction?.let { content { text(it) } },
        requestOptions = RequestOptions(timeoutInMillis = 30_000),
    )

//fun send(prompt: String) = viewModelScope.launch {
//    _state.value = UiState.Loading
//    _state.value = try {
//        UiState.Reply(withRetry { safeModel.generateContent(prompt).text.orEmpty() })
//    } catch (e: CancellationException) {
//        throw e
//    } catch (e: Throwable) {
//        UiState.Error(e.toAiError().message)
//    }
//}