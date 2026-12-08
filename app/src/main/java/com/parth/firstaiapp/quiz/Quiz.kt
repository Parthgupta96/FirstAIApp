package com.parth.firstaiapp.quiz

import com.google.android.gms.common.util.CollectionUtils.mapOf
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import org.json.JSONObject
import kotlin.collections.mapOf

val quizSchema = Schema.obj(
    mapOf(
        "questions" to Schema.array(
            Schema.obj(
                mapOf(
                    "question" to Schema.string(),
                    "options" to Schema.array(Schema.string()),
                    "answer" to Schema.integer(),
                    "explanation" to Schema.string(),
                    "level" to Schema.enumeration(listOf("easy", "medium", "hard")),
                )
            )
        )
    )
)

val quizMaster = """
    You write questions for a TV-style quiz game.
    - Write 12 questions on the player's topic, from easy to hard.
    - Each question has exactly 4 options, and only one is correct.
    - "answer" is the position of the correct option: 0, 1, 2 or 3.
    - Use well-known facts only. If you are not sure, pick another question.
    - "explanation" is one short sentence on why the answer is right.
    - If the topic is unsafe or makes no sense, use "General knowledge".
""".trimIndent()

val quizModel = Firebase.ai(backend = GenerativeBackend.googleAI())
    .generativeModel(
        modelName = "gemini-3.5-flash-lite",
        systemInstruction = content { text(quizMaster) },
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = quizSchema
        },
    )

data class Question(
    val question: String,
    val options: List<String>,
    val answer: Int,
    val explanation: String,
    val level: String,
)

fun parseQuiz(json: String): List<Question> {
    val list = JSONObject(json).getJSONArray("questions")
    return List(list.length()) { i ->
        val q = list.getJSONObject(i)
        val options = q.getJSONArray("options")
        Question(
            question = q.getString("question"),
            options = List(options.length()) { options.getString(it) },
            answer = q.getInt("answer"),
            explanation = q.getString("explanation"),
            level = q.getString("level"),
        )
    }
}

fun Question.isValid(): Boolean =
    question.isNotBlank() &&
            options.size == 4 &&
            options.map { it.trim().lowercase() }.distinct().size == 4 &&
            answer in 0..3

fun Question.shuffled(): Question {
    val order = options.indices.shuffled()
    return copy(options = order.map { options[it] }, answer = order.indexOf(answer))
}

suspend fun newGame(topic: String): List<Question>? {
    repeat(2) {
        val json = quizModel.generateContent("Topic: $topic").text.orEmpty()
        val all = runCatching { parseQuiz(json) }.getOrDefault(emptyList())
        val good = all.filter { it.isValid() }
        println("Valid: ${good.size} of ${all.size}")
        if (good.size >= 10) return good.take(10).map { it.shuffled() }
    }
    return null
}

val prizes = listOf(
    "₹1,000", "₹2,000", "₹5,000", "₹10,000", "₹20,000",
    "₹50,000", "₹1,00,000", "₹12,50,000", "₹50,00,000", "₹1 crore",
)

fun Question.fiftyFifty(): Set<Int> =
    (options.indices - answer).shuffled().take(2).toSet()