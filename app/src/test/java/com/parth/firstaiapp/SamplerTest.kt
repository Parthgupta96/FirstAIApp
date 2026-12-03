package com.parth.firstaiapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SamplerTest {
    private val temperatures = listOf(0.1, 0.5, 1.0, 2.0)

    @Test
    fun `probabilities add up to 1`() {
        temperatures.forEach { t ->
            // Doubles are rounded, so allow a tiny difference.
            assertEquals(1.0, probabilities(scores, t).sumOf { it.second }, 1e-9)
        }
    }

    @Test
    fun `Top-K 1 always picks flexible`() {
        temperatures.forEach { t ->
            val words = shortlist(probabilities(scores, t), topK = 1, topP = 1.0)
            repeat(1000) { assertEquals("flexible", pick(words)) }
        }
    }

    @Test
    fun `20 words are picked and moving a slider clears them`() {
        val viewModel = SamplingViewModel()
        viewModel.setTopK(2f)
        viewModel.pickWords()
        val picks = viewModel.uiState.value.picks!!
        assertEquals(20, picks.values.sum())
        assertEquals(0, picks["purple"]) // Removed by Top-K.

        viewModel.setTemperature(0.5f)
        assertNull(viewModel.uiState.value.picks)
    }

    @Test
    fun `words are picked as often as their probability after all three settings`() {
        val kept = SamplingUiState(temperature = 1.5, topK = 4, topP = 0.8).kept
        val draws = 100_000
        val counts = List(draws) { pick(kept) }.groupingBy { it }.eachCount()

        assertEquals(1.0, kept.sumOf { it.second }, 1e-9)
        assertEquals(kept.map { it.first }.toSet(), counts.keys)
        kept.forEach { (word, p) ->
            // Random, so allow 1 percentage point; chance error here is about 0.15.
            assertEquals(p, counts.getValue(word) / draws.toDouble(), 0.01)
        }
    }
}
