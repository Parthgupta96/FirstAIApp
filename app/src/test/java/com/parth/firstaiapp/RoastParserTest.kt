package com.parth.firstaiapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoastParserTest {
    @Test
    fun readsTheExampleFormat() {
        val reply = """
            Roast: Three !! in one line. That's a trust exercise.
            Fix: val name = user?.profile?.name ?: "Guest"
            Score: 2/10
        """.trimIndent()

        assertEquals(
            Roast("Three !! in one line. That's a trust exercise.", "val name = user?.profile?.name ?: \"Guest\"", 2),
            parseRoast(reply)
        )
    }

    @Test
    fun keepsAMultiLineFixAndDropsCodeFences() {
        val reply = """
            Roast: Bold move.
            Fix:
            ```kotlin
            fun load() {
                viewModelScope.launch { loadUsers() }
            }
            ```
            Score: 4/10
        """.trimIndent()

        assertEquals(
            "fun load() {\n    viewModelScope.launch { loadUsers() }\n}",
            parseRoast(reply)?.fix
        )
    }

    @Test
    fun returnsNullWhenALabelIsMissing() {
        assertNull(parseRoast("Roast: Nice.\nScore: 9/10"))
        assertNull(parseRoast("Here is a review of your code..."))
    }

    @Test
    fun returnsNullWhenScoreHasNoNumber() {
        assertNull(parseRoast("Roast: a\nFix: b\nScore: great"))
    }

    @Test
    fun clampsScoreAndKeepsOnlyTheFirstRoast() {
        val reply = "Roast: a\nFix: b\nScore: 11/10\nRoast: second\nFix: c\nScore: 1/10"
        assertEquals(Roast("a", "b", 10), parseRoast(reply))
    }
}
