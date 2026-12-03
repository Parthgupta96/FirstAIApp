package com.parth.firstaiapp

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

const val PICK_COUNT = 20

data class SamplingUiState(
    val temperature: Double = 1.0,
    val topK: Int = scores.size,
    val topP: Double = 1.0,
    /** False until a slider first moves; the sentence shows a blank until then. */
    val adjusted: Boolean = false,
    /** How often each word was picked. Null until the button is pressed. */
    val picks: Map<String, Int>? = null
) {
    // Worked out from the sliders, so the bars can never disagree with them. copy() builds a new
    // object, which recalculates these once per slider change.

    /** Every word's chance after temperature, before anything is removed. */
    val words: List<Pair<String, Double>> = probabilities(scores, temperature)

    /** The words that survive Top-K and Top-P, with chances rescaled to add up to 1. */
    val kept: List<Pair<String, Double>> = shortlist(words, topK, topP)
    val keptWords: List<String> = kept.map { it.first }
}

class SamplingViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SamplingUiState())
    val uiState: StateFlow<SamplingUiState> = _uiState.asStateFlow()

    // Moving a slider clears the picks: they came from the old settings.
    fun setTemperature(value: Float) =
        _uiState.update { it.copy(temperature = value.toHundredths(), adjusted = true, picks = null) }

    fun setTopK(value: Float) =
        _uiState.update { it.copy(topK = value.roundToInt(), adjusted = true, picks = null) }

    fun setTopP(value: Float) =
        _uiState.update { it.copy(topP = value.toHundredths(), adjusted = true, picks = null) }

    fun pickWords() = _uiState.update { state ->
        val counts = List(PICK_COUNT) { pick(state.kept) }.groupingBy { it }.eachCount()
        // eachCount() skips words that were never picked, so fill those in with 0.
        state.copy(picks = state.words.associate { (word, _) -> word to (counts[word] ?: 0) })
    }

    // Keeps the value used in the maths identical to the two decimals shown on screen.
    private fun Float.toHundredths(): Double = (this * 100).roundToInt() / 100.0
}
