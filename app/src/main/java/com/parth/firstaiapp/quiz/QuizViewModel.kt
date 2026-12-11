package com.parth.firstaiapp.quiz

import androidx.annotation.StringRes
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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

/** What the player wins if the very first answer is wrong. */
private const val NOTHING = "₹0"

/** The quick topics. [labelRes] is what the chip shows, and also what is sent to the AI. */
enum class QuizTopic(@param:StringRes val labelRes: Int) {
    CRICKET(R.string.quiz_topic_cricket),
    BOLLYWOOD(R.string.quiz_topic_bollywood),
    SPACE(R.string.quiz_topic_space),
    INDIAN_HISTORY(R.string.quiz_topic_indian_history),
    FOOD(R.string.quiz_topic_food),
    GEOGRAPHY(R.string.quiz_topic_geography)
}

/** Which of the three screens is showing. */
sealed interface QuizStep {
    data object Topic : QuizStep
    data object Question : QuizStep
    data object Result : QuizStep
}

/** One "Report a wrong answer" tap. */
data class Report(val topic: String, val question: Question)

/** Everything the three screens draw. */
data class QuizUiState(
    val step: QuizStep = QuizStep.Topic,
    /** The chip that is selected, or null when the player typed their own topic. */
    val selectedTopic: QuizTopic? = null,
    val customTopic: String = "",
    /** The topic of the game being played (or being loaded). */
    val topic: String = "",
    /** True while the AI writes the questions: shows "Writing your questions…". */
    val loading: Boolean = false,
    /** Why the questions couldn't be loaded; shown with a Retry button. */
    val error: String? = null,
    val questions: List<Question> = emptyList(),
    /** 0-based index of the question on screen. */
    val index: Int = 0,
    /** The option the player tapped, or null before they answer. */
    val picked: Int? = null,
    /** Options removed by 50:50. */
    val hidden: Set<Int> = emptySet(),
    val fiftyFiftyUsed: Boolean = false,
    val askAiUsed: Boolean = false,
    /** True while "Ask the AI" is waiting for its reply. */
    val hintLoading: Boolean = false,
    /** What "Ask the AI" said about the current question. */
    val aiHint: String? = null,
    /** True once "Report a wrong answer" was tapped for the current question. */
    val reported: Boolean = false
) {
    val question: Question? get() = questions.getOrNull(index)
    val prize: String get() = prizes[index.coerceIn(prizes.indices)]
    val canStart: Boolean get() = selectedTopic != null || customTopic.isNotBlank()
    val answeredRight: Boolean get() = picked != null && picked == question?.answer
    val isLastQuestion: Boolean get() = index == questions.lastIndex
    val failed: Boolean get() = error != null

    /** The prize of the last question answered right. */
    val won: String
        get() = when {
            answeredRight && isLastQuestion -> prizes.last()
            index == 0 -> NOTHING
            else -> prizes[index - 1]
        }

    /** The question that ended the game, or null if the player answered all of them. */
    val missed: Question? get() = if (picked != null && !answeredRight) question else null
}

/** Runs one game at a time. A ViewModel survives rotation, so the game does too. */
/** An AndroidViewModel gets the Application, which it needs to check the network and read strings. */
class QuizViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    /** Reported questions. Kept in memory only, so they are lost when the app is closed. */
    private val _reports = mutableListOf<Report>()
    val reports: List<Report> get() = _reports

    /** Repeats the request that failed last. */
    private var retryLast: (() -> Unit)? = null

    private fun text(@StringRes id: Int) = getApplication<Application>().getString(id)

    fun selectTopic(topic: QuizTopic) = _uiState.update { it.copy(selectedTopic = topic, customTopic = "") }

    /** Typing your own topic unselects the chip, so it is always clear which topic will be used. */
    fun typeTopic(text: String) = _uiState.update { it.copy(customTopic = text, selectedTopic = null) }

    /** Asks the AI for 10 checked questions on [topic]. */
    fun start(topic: String) {
        if (topic.isBlank() || _uiState.value.loading) return
        retryLast = { start(topic) }
        // Offline: show the message at once, without calling the model.
        if (!getApplication<Application>().isOnline()) {
            _uiState.update { it.copy(topic = topic.trim(), error = offlineMessage) }
            return
        }
        _uiState.update { it.copy(topic = topic.trim(), loading = true, error = null) }
        viewModelScope.launch {
            try {
                // newGame asks up to twice and returns null if fewer than 10 questions pass isValid().
                val questions = newGame(topic.trim())
                _uiState.update {
                    if (questions == null) {
                        it.copy(loading = false, error = text(R.string.quiz_failed_checks))
                    } else {
                        // A fresh game: lifelines and progress start over; the topic choice is kept.
                        QuizUiState(
                            step = QuizStep.Question,
                            selectedTopic = it.selectedTopic,
                            customTopic = it.customTopic,
                            topic = it.topic,
                            questions = questions
                        )
                    }
                }
            } catch (e: Exception) {
                ensureActive() // If the ViewModel is being cleared, stop quietly.
                e.printStackTrace()
                _uiState.update { it.copy(loading = false, error = e.toAiError().message) }
            }
        }
    }

    /** Repeats the request that failed: the game for that topic, or the hint. */
    fun retry() {
        val state = _uiState.value
        if (state.loading || state.hintLoading) return
        retryLast?.invoke()
    }

    /** Locks in an answer. The screen then shows right or wrong, and a button to go on. */
    fun answer(option: Int) {
        val state = _uiState.value
        if (state.picked != null || option in state.hidden) return // One answer per question.
        _uiState.update { it.copy(picked = option) }
    }

    /** Hides the two wrong options chosen by fiftyFifty(). Once per game. */
    fun fiftyFifty() {
        val state = _uiState.value
        val question = state.question ?: return
        if (state.fiftyFiftyUsed || state.picked != null) return
        _uiState.update { it.copy(hidden = question.fiftyFifty(), fiftyFiftyUsed = true) }
    }

    /** Asks the hint model for a clue. Once per game; a failed request doesn't use it up. */
    fun askAi() {
        val state = _uiState.value
        val question = state.question ?: return
        if (state.askAiUsed || state.hintLoading || state.picked != null) return
        retryLast = ::askAi
        if (!getApplication<Application>().isOnline()) {
            _uiState.update { it.copy(error = offlineMessage) }
            return
        }
        val index = state.index
        _uiState.update { it.copy(hintLoading = true, error = null) }
        viewModelScope.launch {
            // Result holds either the hint or the exception, so both are handled in one place below.
            val result = try {
                Result.success(askForHint(question))
            } catch (e: Exception) {
                ensureActive()
                e.printStackTrace()
                Result.failure(e)
            }
            val hint = result.getOrNull()
            _uiState.update {
                when {
                    // The player moved on while waiting: this hint is for an old question.
                    it.index != index -> it.copy(hintLoading = false)
                    result.isFailure ->
                        it.copy(hintLoading = false, error = result.exceptionOrNull()?.toAiError()?.message)
                    // A null hint gave the answer away twice.
                    hint == null -> it.copy(hintLoading = false, error = text(R.string.hint_failed))
                    else -> it.copy(hintLoading = false, aiHint = hint, askAiUsed = true)
                }
            }
        }
    }

    /** Saves the question and topic, then the button says thanks. */
    fun report() {
        val state = _uiState.value
        val question = state.question ?: return
        if (state.reported) return
        _reports += Report(state.topic, question)
        _uiState.update { it.copy(reported = true) }
    }

    /** After an answer: up the ladder if it was right; otherwise (or after question 10) the result. */
    fun next() {
        val state = _uiState.value
        if (state.picked == null) return
        if (state.answeredRight && !state.isLastQuestion) {
            _uiState.update {
                it.copy(
                    index = it.index + 1, picked = null, hidden = emptySet(),
                    aiHint = null, error = null, hintLoading = false, reported = false
                )
            }
        } else {
            _uiState.update { it.copy(step = QuizStep.Result) }
        }
    }

    /** Back to the topic screen, keeping the last topic. */
    fun playAgain() = _uiState.update { QuizUiState(selectedTopic = it.selectedTopic, customTopic = it.customTopic) }
}
