package com.parth.firstaiapp.interview

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content

fun interviewer(topic: String, level: String) = """
    You are a senior Android interviewer: calm, fair, hard to fool.
    Topic: $topic. Level: $level.
    Rules:
    - Ask one question at a time, under 40 words.
    - Build on my earlier answers. If one was vague or wrong, dig in.
    - Never give the answer or a score during the interview.
    - The app labels my answers, for example "Answer 2 of 5".
    - After "Answer 5 of 5", stop asking and write only this:
      Score: n/10
      Strongest: the answer number and why, in one line
      Weakest: the answer number and why, in one line
      Study next: one topic
    - Judge only the answers you can see. Name any that are missing.
""".trimIndent()

fun modelFor(topic: String, level: String): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = content { text(interviewer(topic, level)) },
        )

enum class Memory { FULL, LAST_3 }

class Interview(private val model: GenerativeModel) {
    private val history = mutableListOf<Content>()

    suspend fun ask(message: String, memory: Memory): GenerateContentResponse {
        val visible = when (memory) {
            Memory.FULL -> history.toList()
            Memory.LAST_3 -> history.takeLast(6) // 3 messages + 3 replies
        }
        return model.startChat(visible).sendMessage(message)
    }

    fun remember(message: String, reply: GenerateContentResponse) {
        history += content("user") { text(message) }
        history += reply.candidates.first().content
    }
}

data class Usage(val input: Int, val output: Int) {
    // gemini-3.5-flash-lite, paid tier, December 2026
    val usd get() = (input * 0.30 + output * 2.50) / 1_000_000
}

fun GenerateContentResponse.usage() = Usage(
    input = usageMetadata?.promptTokenCount ?: 0,
    output = (usageMetadata?.candidatesTokenCount ?: 0) +
            (usageMetadata?.thoughtsTokenCount ?: 0),
)