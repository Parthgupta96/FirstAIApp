package com.parth.firstaiapp.interview

/** The four lines the interviewer is told to write after "Answer 5 of 5". */
data class InterviewScorecard(
    val score: Int,
    val strongest: String,
    val weakest: String,
    val studyNext: String
)

/**
 * Reads the lines that start with "Score:", "Strongest:", "Weakest:" and "Study next:".
 * Returns null if any of them is missing or empty, so the screen can show the plain reply instead.
 */
fun parseScorecard(reply: String): InterviewScorecard? {
    val lines = reply.lines().map { it.trim() }
    // The text after the first line that starts with [label], or null.
    fun valueOf(label: String): String? =
        lines.firstOrNull { it.startsWith(label) }?.removePrefix(label)?.trim()?.takeIf { it.isNotEmpty() }

    // "7/10" -> the first whole number, kept inside 0..10 in case the model goes off the scale.
    val score = valueOf("Score:")
        ?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
        ?.coerceIn(0, 10)
        ?: return null
    return InterviewScorecard(
        score = score,
        strongest = valueOf("Strongest:") ?: return null,
        weakest = valueOf("Weakest:") ?: return null,
        studyNext = valueOf("Study next:") ?: return null
    )
}
