package com.parth.firstaiapp.quiz

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content

private val hintMaster = """
    You give hints in a TV-style quiz game.
    - Reply with exactly one short sentence, under 20 words.
    - Never name, quote, spell or translate the correct answer, and never point to an option by its position.
    - Give a clue that helps the player reason towards the right option.
""".trimIndent()

/**
 * Same Firebase setup as quizModel, but with no JSON schema: a hint is plain text.
 * Created the first time it is used, like quizModel.
 */
private val hintModel = Firebase.ai(backend = GenerativeBackend.googleAI())
    .generativeModel(
        modelName = "gemini-3.5-flash-lite",
        systemInstruction = content { text(hintMaster) },
    )

/**
 * A one-line hint for [question], or null if the model's reply was empty or gave the answer away
 * (it is asked twice before giving up). Network errors are thrown to the caller.
 */
suspend fun askForHint(question: Question): String? {
    val correct = question.options[question.answer]
    val prompt = buildString {
        appendLine("Question: ${question.question}")
        appendLine("Options:")
        question.options.forEach { appendLine("- $it") }
        append("Correct answer (do not reveal it): $correct")
    }
    repeat(2) {
        // Keep only the first non-empty line, so the hint is always one line.
        val hint = hintModel.generateContent(prompt).text
            ?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }
        // The prompt asks the model not to name the answer; this checks that it listened.
        if (hint != null && !hint.contains(correct.trim(), ignoreCase = true)) return hint
    }
    return null
}
