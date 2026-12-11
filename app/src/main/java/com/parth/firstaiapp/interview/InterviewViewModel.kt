package com.parth.firstaiapp.interview

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.type.GenerateContentResponse
import com.parth.firstaiapp.R
import com.parth.firstaiapp.isOnline
import com.parth.firstaiapp.offlineMessage
import com.parth.firstaiapp.toAiError
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val TOTAL_QUESTIONS = 5

/** The hidden first message that asks the interviewer to begin. */
private const val READY = "I'm ready. Ask question 1."

/** [promptName] goes to the model; [labelRes] is what the chip shows. */
enum class Topic(@param:StringRes val labelRes: Int, val promptName: String) {
    COMPOSE(R.string.topic_compose, "Jetpack Compose"),
    COROUTINES(R.string.topic_coroutines, "Kotlin coroutines"),
    ARCHITECTURE(R.string.topic_architecture, "Android app architecture"),
    PERFORMANCE(R.string.topic_performance, "Android performance"),
    TESTING(R.string.topic_testing, "Android testing")
}

enum class Level(@param:StringRes val labelRes: Int, val promptName: String) {
    JUNIOR(R.string.level_junior, "Junior"),
    MID(R.string.level_mid, "Mid-level"),
    SENIOR(R.string.level_senior, "Senior")
}

/**
 * Which of the three screens is showing. A sealed interface lists every possible value, so a
 * `when` over it must handle all three.
 */
sealed interface InterviewStep {
    data object Setup : InterviewStep
    data object Interview : InterviewStep
    data object Scorecard : InterviewStep
}

data class ChatMessage(val fromInterviewer: Boolean, val text: String)

/** One of the two final replies. [scorecard] is null when the reply doesn't have all four lines. */
data class FinalResult(val reply: String, val inputTokens: Int) {
    val scorecard: InterviewScorecard? = parseScorecard(reply)
}

/** Everything the three screens draw, in one place. */
data class InterviewUiState(
    val step: InterviewStep = InterviewStep.Setup,
    val topic: Topic = Topic.COMPOSE,
    val level: Level = Level.MID,
    /** How many answers the interviewer has accepted. Counted by the app, never by the model. */
    val answered: Int = 0,
    val messages: List<ChatMessage> = emptyList(),
    /** Input tokens of each request, oldest first. One bar each in the meter. */
    val requestTokens: List<Int> = emptyList(),
    /** All requests added together. */
    val usage: Usage = Usage(input = 0, output = 0),
    /** True while a request is running: shows the dots and disables Send. */
    val waiting: Boolean = false,
    /** The Error(message) state: when set, the screen shows it in a card with Retry. */
    val error: String? = null,
    val fullMemory: FinalResult? = null,
    val lastThreeTurns: FinalResult? = null
) {
    /** 1-based question being answered now. */
    val question: Int get() = (answered + 1).coerceAtMost(TOTAL_QUESTIONS)
    val totalTokens: Int get() = usage.input + usage.output
    val failed: Boolean get() = error != null
}

/** Thrown when a reply comes back with no text, so it is handled like any other failure. */
private class EmptyReplyException : Exception()

/**
 * Runs one interview. A ViewModel survives screen rotation, so the conversation (and the
 * [Interview] holding its history) is kept when the phone turns.
 */
/** An AndroidViewModel gets the Application, which it needs to check the network and read strings. */
class InterviewViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(InterviewUiState())
    val uiState: StateFlow<InterviewUiState> = _uiState.asStateFlow()

    /** One per interview: holds the model and the history. Null on the setup screen. */
    private var interview: Interview? = null

    /** Repeats the request that last failed. Null when nothing has failed. */
    private var retryLast: (() -> Unit)? = null

    fun selectTopic(topic: Topic) = _uiState.update { it.copy(topic = topic) }

    fun selectLevel(level: Level) = _uiState.update { it.copy(level = level) }

    fun start(topic: Topic, level: Level) {
        // The system instruction depends on the topic and level, so each interview gets its own model.
        interview = Interview(modelFor(topic.promptName, level.promptName))
        _uiState.value = InterviewUiState(step = InterviewStep.Interview, topic = topic, level = level)
        askFirstQuestion()
    }

    private fun askFirstQuestion() = request(retry = ::askFirstQuestion) { interview ->
        val reply = interview.ask(READY, Memory.FULL)
        val question = reply.countUsageAndGetText()
        interview.remember(READY, reply) // Only now that the reply arrived.
        _uiState.update { it.copy(messages = listOf(ChatMessage(fromInterviewer = true, text = question))) }
    }

    fun submit(answer: String) {
        val state = _uiState.value
        if (answer.isBlank() || state.waiting || state.messages.isEmpty() || state.step != InterviewStep.Interview) return

        val number = state.answered + 1 // Counted here, so the model never has to count.
        val message = "Answer $number of $TOTAL_QUESTIONS: ${answer.trim()}"
        if (number < TOTAL_QUESTIONS) {
            sendAnswer(number, answer.trim(), message)
        } else {
            // A new final answer: any half-finished result from an earlier attempt is out of date.
            _uiState.update { it.copy(fullMemory = null, lastThreeTurns = null) }
            finish(answer.trim(), message)
        }
    }

    private fun sendAnswer(number: Int, answer: String, message: String): Unit =
        request(retry = { sendAnswer(number, answer, message) }) { interview ->
            val reply = interview.ask(message, Memory.FULL)
            val nextQuestion = reply.countUsageAndGetText()
            // If ask() threw, we never get here, so a failed request leaves the history untouched.
            interview.remember(message, reply)
            _uiState.update {
                it.copy(
                    answered = number,
                    messages = it.messages + ChatMessage(false, answer) + ChatMessage(true, nextQuestion)
                )
            }
        }

    /**
     * Answer 5: asks the same question twice, once seeing the whole interview and once seeing only the
     * last 3 turns, to compare quality and cost. Neither reply is remembered: the interview is over.
     * On a retry, a result that already arrived is kept and only the missing one is asked again.
     */
    private fun finish(answer: String, message: String): Unit =
        request(retry = { finish(answer, message) }) { interview ->
            if (_uiState.value.fullMemory == null) {
                val reply = interview.ask(message, Memory.FULL)
                val result = FinalResult(reply.countUsageAndGetText(), reply.usage().input)
                _uiState.update { it.copy(fullMemory = result) }
            }
            if (_uiState.value.lastThreeTurns == null) {
                val reply = interview.ask(message, Memory.LAST_3)
                val result = FinalResult(reply.countUsageAndGetText(), reply.usage().input)
                _uiState.update { it.copy(lastThreeTurns = result) }
            }
            _uiState.update {
                it.copy(
                    answered = TOTAL_QUESTIONS,
                    messages = it.messages + ChatMessage(false, answer),
                    step = InterviewStep.Scorecard
                )
            }
        }

    fun retry() {
        if (!_uiState.value.waiting) retryLast?.invoke()
    }

    /** Back to setup, keeping the last topic and level selected. */
    fun newInterview() {
        interview = null
        retryLast = null
        _uiState.update { InterviewUiState(topic = it.topic, level = it.level) }
    }

    /**
     * Runs [block] with the dots showing. On failure it shows the error and remembers [retry] for the
     * Retry button; the answer box keeps its text because the screen clears it only after a success.
     */
    private fun request(retry: () -> Unit, block: suspend (Interview) -> Unit) {
        val interview = interview ?: return
        // Offline: show the message at once, without calling the model. Retry tries again.
        if (!getApplication<Application>().isOnline()) {
            retryLast = retry
            _uiState.update { it.copy(error = offlineMessage) }
            return
        }
        retryLast = null
        _uiState.update { it.copy(waiting = true, error = null) }
        viewModelScope.launch {
            try {
                block(interview)
                _uiState.update { it.copy(waiting = false) }
            } catch (e: Exception) {
                ensureActive() // If the ViewModel is being cleared, leave quietly.
                e.printStackTrace()
                retryLast = retry
                _uiState.update {
                    it.copy(
                        waiting = false,
                        error = if (e is EmptyReplyException) {
                            getApplication<Application>().getString(R.string.empty_response)
                        } else {
                            e.toAiError().message
                        }
                    )
                }
            }
        }
    }

    /**
     * Counts this request in the meter (it was paid for even if the text turns out empty), then
     * returns its text, or throws if there is none.
     */
    private fun GenerateContentResponse.countUsageAndGetText(): String {
        val usage = usage()
        _uiState.update {
            it.copy(
                usage = Usage(it.usage.input + usage.input, it.usage.output + usage.output),
                requestTokens = it.requestTokens + usage.input
            )
        }
        return text?.takeIf { it.isNotBlank() }?.trim() ?: throw EmptyReplyException()
    }
}
