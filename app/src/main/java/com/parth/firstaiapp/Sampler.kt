package com.parth.firstaiapp

import kotlin.math.exp
import kotlin.random.Random

val scores = mapOf(
    "flexible" to 3.0, "open" to 2.6, "fun" to 2.0,
    "everywhere" to 1.4, "chaotic" to 0.6, "purple" to -1.0,
)

fun probabilities(
    scores: Map<String, Double>,
    temperature: Double,
): List<Pair<String, Double>> {
    val weights = scores.mapValues { exp(it.value / temperature) }
    val total = weights.values.sum()
    return weights.map { (word, w) -> word to w / total }
        .sortedByDescending { it.second }
}

fun shortlist(
    words: List<Pair<String, Double>>,
    topK: Int,
    topP: Double,
): List<Pair<String, Double>> {
    var sum = 0.0
    val kept = words.take(topK).takeWhile { (_, p) ->
        (sum < topP).also { sum += p }
    }
    val total = kept.sumOf { it.second }
    return kept.map { (word, p) -> word to p / total }
}

fun pick(words: List<Pair<String, Double>>): String {
    var r = Random.nextDouble()
    for ((word, p) in words) {
        r -= p
        if (r < 0) return word
    }
    return words.last().first
}