package com.parth.firstaiapp

/** One roast, split out of the model's reply. */
data class Roast(val roast: String, val fix: String, val score: Int)

private const val ROAST = "Roast:"
private const val FIX = "Fix:"
private const val SCORE = "Score:"

/**
 * Reads a reply shaped like the examples in Prompts.kt:
 *
 *     Roast: ...
 *     Fix: ...      (may run over several lines)
 *     Score: 3/10
 *
 * Each section runs from its label to the next label, so a fix can be many lines long.
 * Returns null if any of the three is missing, so the screen can show the plain reply instead.
 */
fun parseRoast(reply: String): Roast? {
    val sections = mutableMapOf<String, MutableList<String>>()
    var current: MutableList<String>? = null

    for (line in reply.lines()) {
        val label = listOf(ROAST, FIX, SCORE).firstOrNull { line.trimStart().startsWith(it) }
        when {
            // A label seen twice means a second roast has started: keep only the first.
            label != null && label in sections -> break
            label != null -> {
                current = mutableListOf(line.trimStart().removePrefix(label).trim())
                sections[label] = current
            }
            else -> current?.add(line) // Text before the first label is ignored.
        }
    }

    val roast = sections[ROAST]?.joinToString("\n")?.trim()
    val fix = sections[FIX]
        // The model often wraps code in Markdown fences (```kotlin ... ```); the card draws its own box.
        ?.filterNot { it.trimStart().startsWith("```") }
        // trimIndent drops blank first/last lines and the indent every code line shares.
        ?.joinToString("\n")?.trimIndent()
    // "3/10" -> the first whole number, kept inside 0..10 in case the model goes off the scale.
    val score = sections[SCORE]?.first()
        ?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
        ?.coerceIn(0, 10)

    if (roast.isNullOrEmpty() || fix.isNullOrEmpty() || score == null) return null
    return Roast(roast, fix, score)
}
