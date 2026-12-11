package com.parth.firstaiapp

/**
 * Names for the elements scripts/smoke-test.sh taps and waits for. A test tag is a hidden label on
 * a composable: it doesn't change what users see or what TalkBack reads, and it stays the same when
 * the on-screen text or language changes. MainActivity turns on testTagsAsResourceId, so UI
 * Automator sees each tag as the element's resource-id.
 * Keep these in step with the script.
 */
object TestTags {
    const val NAV_ROAST = "nav_roast"
    const val NAV_INTERVIEW = "nav_interview"
    const val NAV_QUIZ = "nav_quiz"

    const val ERROR_CARD = "error_card"
    const val ERROR_MESSAGE = "error_message"
    const val ERROR_RETRY = "error_retry"

    const val CHAT_INPUT = "chat_input"
    const val CHAT_SEND = "chat_send"
    /** The timing line under a reply; it appears once the stream has finished. */
    const val CHAT_REPLY_DONE = "chat_reply_done"

    const val ROAST_INPUT = "roast_input"
    const val ROAST_BUTTON = "roast_button"
    /** Shown under the roast card once a full roast has arrived. */
    const val ROAST_SHARE = "roast_share"

    const val INTERVIEW_START = "interview_start"
    const val INTERVIEWER_MESSAGE = "interviewer_message"

    /** One per chip, e.g. "quiz_topic_SPACE". */
    fun quizTopic(name: String) = "quiz_topic_$name"
    const val QUIZ_START = "quiz_start"
    const val QUIZ_QUESTION = "quiz_question"
}
