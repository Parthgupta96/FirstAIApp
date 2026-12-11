package com.parth.firstaiapp.interview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScorecardParserTest {
    @Test
    fun readsAllFourLines() {
        val reply = """
            Score: 7/10
            Strongest: Answer 1, clear explanation of recomposition.
            Weakest: Answer 3, missed process death.
            Study next: Stability and skipping
        """.trimIndent()

        assertEquals(
            InterviewScorecard(
                score = 7,
                strongest = "Answer 1, clear explanation of recomposition.",
                weakest = "Answer 3, missed process death.",
                studyNext = "Stability and skipping"
            ),
            parseScorecard(reply)
        )
    }

    @Test
    fun ignoresTextAroundTheLinesAndIndentation() {
        val reply = "Thanks for your time.\n  Score: 9/10\n  Strongest: a\n  Weakest: b\n  Study next: c\nGood luck!"
        assertEquals(InterviewScorecard(9, "a", "b", "c"), parseScorecard(reply))
    }

    @Test
    fun returnsNullWhenALineIsMissingOrEmpty() {
        assertNull(parseScorecard("Score: 7/10\nStrongest: a\nWeakest: b"))
        assertNull(parseScorecard("Score: 7/10\nStrongest: a\nWeakest: b\nStudy next:"))
        assertNull(parseScorecard("What is a coroutine?"))
    }

    @Test
    fun returnsNullWhenScoreHasNoNumberAndClampsHighScores() {
        assertNull(parseScorecard("Score: great\nStrongest: a\nWeakest: b\nStudy next: c"))
        assertEquals(10, parseScorecard("Score: 12/10\nStrongest: a\nWeakest: b\nStudy next: c")?.score)
    }
}
