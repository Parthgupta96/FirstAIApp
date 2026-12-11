package com.parth.firstaiapp.quiz

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parth.firstaiapp.R

private val ScreenPadding = 16.dp
private val Gap = 16.dp
private val CardShape = RoundedCornerShape(16.dp)
private val ButtonHeight = 56.dp
private const val LETTERS = "ABCD"

/** Entry point: owns the ViewModel. Everything below it only receives state and callbacks. */
@Composable
fun QuizScreen(modifier: Modifier = Modifier, viewModel: QuizViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    QuizTheme {
        QuizContent(
            uiState = uiState,
            onTopic = viewModel::selectTopic,
            onTypeTopic = viewModel::typeTopic,
            onStart = viewModel::start,
            onRetry = viewModel::retry,
            onAnswer = viewModel::answer,
            onFiftyFifty = viewModel::fiftyFifty,
            onAskAi = viewModel::askAi,
            onReport = viewModel::report,
            onNext = viewModel::next,
            onPlayAgain = viewModel::playAgain,
            modifier = modifier
        )
    }
}

/** Picks the screen for the current step. Stateless: easy to preview with any state. */
@Composable
private fun QuizContent(
    uiState: QuizUiState,
    onTopic: (QuizTopic) -> Unit,
    onTypeTopic: (String) -> Unit,
    onStart: (topic: String) -> Unit,
    onRetry: () -> Unit,
    onAnswer: (Int) -> Unit,
    onFiftyFifty: () -> Unit,
    onAskAi: () -> Unit,
    onReport: () -> Unit,
    onNext: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (uiState.step) {
            QuizStep.Topic -> TopicScreen(uiState, onTopic, onTypeTopic, onStart, onRetry)
            QuizStep.Question -> QuestionScreen(uiState, onAnswer, onFiftyFifty, onAskAi, onReport, onNext)
            QuizStep.Result -> ResultScreen(uiState, onPlayAgain)
        }
    }
}

/** The topic as the player chose it: the chip's label or the text they typed. Sent to the AI. */
@Composable
private fun topicLabel(uiState: QuizUiState): String =
    uiState.selectedTopic?.let { stringResource(it.labelRes) } ?: uiState.customTopic.trim()

/** The gold button used for the main action on each screen. */
@Composable
private fun GoldButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = QuizTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(ButtonHeight),
        shape = CardShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.gold,
            contentColor = colors.onGold,
            // Disabled stays gold (faded) so the loading text is still readable.
            disabledContainerColor = colors.gold.copy(alpha = 0.5f),
            disabledContentColor = colors.onGold.copy(alpha = 0.8f)
        )
    ) { content() }
}

// ---------------------------------------------------------------------------------------------
// Screen 1: Topic

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicScreen(
    uiState: QuizUiState,
    onTopic: (QuizTopic) -> Unit,
    onTypeTopic: (String) -> Unit,
    onStart: (topic: String) -> Unit,
    onRetry: () -> Unit
) {
    val topic = topicLabel(uiState)
    Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
        // weight(1f) gives the scrolling part all the height the button leaves, pinning the button
        // to the bottom.
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Gap)
        ) {
            Text(
                text = stringResource(R.string.ai_crorepati),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = QuizTheme.colors.goldText,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.quiz_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuizTopic.entries.forEach { topic ->
                    // Drawn 32dp tall, but Material pads a chip's touch area to 48dp.
                    FilterChip(
                        selected = topic == uiState.selectedTopic,
                        onClick = { onTopic(topic) },
                        enabled = !uiState.loading,
                        label = { Text(stringResource(topic.labelRes), style = MaterialTheme.typography.bodyLarge) }
                    )
                }
            }
            OutlinedTextField(
                value = uiState.customTopic,
                onValueChange = onTypeTopic,
                label = { Text(stringResource(R.string.quiz_custom_topic)) },
                singleLine = true,
                enabled = !uiState.loading,
                shape = CardShape,
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.fillMaxWidth()
            )
            if (uiState.failed && !uiState.loading) {
                // liveRegion makes TalkBack read the error as soon as it appears.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text(
                        text = uiState.error?.let { stringResource(R.string.error_message, it) }
                            ?: stringResource(uiState.errorRes ?: R.string.unknown_error),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    // Retries the topic that failed, even if the chips changed since.
                    TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.retry), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        GoldButton(
            onClick = { onStart(topic) },
            enabled = uiState.canStart && !uiState.loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = QuizTheme.colors.onGold
                )
                Text(
                    text = stringResource(R.string.writing_questions),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 12.dp)
                )
            } else {
                Text(stringResource(R.string.start_game), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Screen 2: Question

@Composable
private fun QuestionScreen(
    uiState: QuizUiState,
    onAnswer: (Int) -> Unit,
    onFiftyFifty: () -> Unit,
    onAskAi: () -> Unit,
    onReport: () -> Unit,
    onNext: () -> Unit
) {
    val question = uiState.question ?: return
    val colors = QuizTheme.colors
    val answered = uiState.picked != null

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Gap)
    ) {
        Text(
            text = stringResource(R.string.question_for, uiState.index + 1, uiState.prize),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.goldText,
            modifier = Modifier.semantics { heading() }
        )
        PrizeLadder(current = uiState.index, total = prizes.size)

        Surface(shape = CardShape, color = colors.card, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = question.question,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(20.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            question.options.forEachIndexed { i, option ->
                OptionButton(
                    letter = LETTERS[i],
                    text = option,
                    look = optionLook(uiState, i, question.answer),
                    onClick = { onAnswer(i) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // A disabled button is drawn greyed out, which shows the lifeline is used.
            OutlinedButton(
                onClick = onFiftyFifty,
                enabled = !uiState.fiftyFiftyUsed && !answered,
                shape = CardShape,
                modifier = Modifier.weight(1f).height(ButtonHeight)
            ) { Text(stringResource(R.string.fifty_fifty), style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(
                onClick = onAskAi,
                enabled = !uiState.askAiUsed && !uiState.hintLoading && !answered,
                shape = CardShape,
                modifier = Modifier.weight(1f).height(ButtonHeight)
            ) {
                Text(
                    text = stringResource(if (uiState.hintLoading) R.string.ai_thinking else R.string.ask_the_ai),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (uiState.hintFailed) {
            Text(
                text = stringResource(R.string.hint_failed),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        uiState.aiHint?.let { hint ->
            Surface(
                shape = CardShape,
                color = colors.card,
                border = BorderStroke(1.dp, colors.goldText),
                // liveRegion makes TalkBack read the hint as soon as it appears.
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.ai_says), style = MaterialTheme.typography.labelLarge, color = colors.goldText)
                    Text(hint, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        if (answered) {
            GoldButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                val next = uiState.answeredRight && !uiState.isLastQuestion
                Text(
                    text = stringResource(if (next) R.string.next_question else R.string.see_result),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        TextButton(
            onClick = onReport,
            enabled = !uiState.reported,
            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
        ) {
            Text(
                text = stringResource(if (uiState.reported) R.string.reported_thanks else R.string.report_wrong_answer),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

/** How an option is drawn: before answering, or after (the right one always turns green). */
private enum class OptionLook { Normal, Correct, Wrong, Dimmed, Hidden }

private fun optionLook(uiState: QuizUiState, option: Int, correct: Int): OptionLook = when {
    option in uiState.hidden -> OptionLook.Hidden
    uiState.picked == null -> OptionLook.Normal
    option == correct -> OptionLook.Correct
    option == uiState.picked -> OptionLook.Wrong
    else -> OptionLook.Dimmed
}

@Composable
private fun OptionButton(letter: Char, text: String, look: OptionLook, onClick: () -> Unit) {
    val colors = QuizTheme.colors
    val container = when (look) {
        OptionLook.Correct -> colors.correct
        OptionLook.Wrong -> colors.wrong
        // A removed option fades into the background but keeps its slot.
        OptionLook.Hidden -> colors.card.copy(alpha = 0.4f)
        else -> colors.card
    }
    val content = when (look) {
        OptionLook.Correct, OptionLook.Wrong -> colors.onAnswer
        OptionLook.Dimmed -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        OptionLook.Hidden -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    // Colour alone isn't enough (colour blindness, TalkBack), so right and wrong also get a mark and a
    // spoken state.
    val state = when (look) {
        OptionLook.Correct -> stringResource(R.string.answer_correct)
        OptionLook.Wrong -> stringResource(R.string.answer_wrong)
        else -> null
    }
    Surface(
        onClick = onClick,
        // Only tappable before answering. A 50:50-removed option keeps its slot so nothing jumps.
        enabled = look == OptionLook.Normal,
        shape = CardShape,
        color = container,
        contentColor = content,
        border = if (look == OptionLook.Normal) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ButtonHeight)
            .semantics { if (state != null) stateDescription = state }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = letter.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (look == OptionLook.Normal) colors.goldText else content
            )
            Text(
                text = if (look == OptionLook.Hidden) "" else text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(start = 16.dp)
            )
            when (look) {
                OptionLook.Correct -> Text("✓", style = MaterialTheme.typography.titleMedium)
                OptionLook.Wrong -> Text("✗", style = MaterialTheme.typography.titleMedium)
                else -> Unit
            }
        }
    }
}

/** Ten slim bars: gold up to and including the current question, faint after it. */
@Composable
private fun PrizeLadder(current: Int, total: Int) {
    val description = stringResource(R.string.ladder_description, current + 1, total)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        // One spoken label for the whole ladder instead of ten unlabelled boxes.
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }
    ) {
        repeat(total) { step ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .background(
                        color = when {
                            step < current -> QuizTheme.colors.gold.copy(alpha = 0.55f)
                            step == current -> QuizTheme.colors.gold
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape
                    )
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Screen 3: Result

@Composable
private fun ResultScreen(uiState: QuizUiState, onPlayAgain: () -> Unit) {
    val colors = QuizTheme.colors
    val context = LocalContext.current
    val shareText = stringResource(R.string.quiz_share_text, uiState.won, uiState.topic)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Gap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.you_won, uiState.won),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = colors.goldText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp).semantics { heading() }
        )
        Text(
            text = uiState.topic,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        uiState.missed?.let { missed ->
            Surface(shape = CardShape, color = colors.card, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.question_you_missed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(missed.question, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(
                            R.string.right_answer,
                            "${LETTERS[missed.answer]}. ${missed.options[missed.answer]}"
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.correct
                    )
                    Text(missed.explanation, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    // ACTION_SEND with plain text: the share sheet lists every app that accepts text.
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(send, null))
                },
                shape = CardShape,
                modifier = Modifier.weight(1f).height(ButtonHeight)
            ) { Text(stringResource(R.string.share), style = MaterialTheme.typography.titleMedium) }
            GoldButton(onClick = onPlayAgain, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.play_again), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Previews. They use their own sample question, so they keep working after FakeQuiz.kt is deleted.

private val previewQuestion = Question(
    question = "Who was the first Indian to travel to space?",
    options = listOf("Rakesh Sharma", "Kalpana Chawla", "Sunita Williams", "Ravish Malhotra"),
    answer = 0,
    explanation = "Rakesh Sharma flew aboard the Soviet Soyuz T-11 in 1984.",
    level = "medium"
)

private val previewQuestions = List(prizes.size) { previewQuestion }

@Composable
private fun QuizPreview(uiState: QuizUiState, dark: Boolean) {
    QuizTheme(darkTheme = dark) {
        QuizContent(uiState, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "Topic · light, questions failed", showBackground = true, heightDp = 700)
@Composable
private fun TopicLightPreview() = QuizPreview(
    QuizUiState(selectedTopic = QuizTopic.SPACE, topic = "Space", errorRes = R.string.quiz_failed_checks),
    dark = false
)

@Preview(name = "Topic · dark, loading", showBackground = true, heightDp = 700)
@Composable
private fun TopicDarkPreview() =
    QuizPreview(QuizUiState(customTopic = "Indian railways", loading = true), dark = true)

@Preview(name = "Question · light, lifelines used", showBackground = true, heightDp = 900)
@Composable
private fun QuestionLightPreview() = QuizPreview(
    QuizUiState(
        step = QuizStep.Question,
        selectedTopic = QuizTopic.SPACE,
        questions = previewQuestions,
        index = 6,
        hidden = setOf(2, 3),
        fiftyFiftyUsed = true,
        askAiUsed = true,
        aiHint = "Think of the 1984 Soviet mission, and the pilot from the Indian Air Force."
    ),
    dark = false
)

@Preview(name = "Question · dark, wrong answer", showBackground = true, heightDp = 900)
@Composable
private fun QuestionDarkPreview() = QuizPreview(
    QuizUiState(
        step = QuizStep.Question,
        selectedTopic = QuizTopic.SPACE,
        questions = previewQuestions,
        index = 6,
        picked = 1
    ),
    dark = true
)

@Preview(name = "Result · light, lost", showBackground = true, heightDp = 700)
@Composable
private fun ResultLightPreview() = QuizPreview(
    // Missed question 9, so the prize is question 8's: ₹12,50,000.
    QuizUiState(
        step = QuizStep.Result,
        selectedTopic = QuizTopic.SPACE,
        topic = "Space",
        questions = previewQuestions,
        index = 8,
        picked = 2
    ),
    dark = false
)

@Preview(name = "Result · dark, won", showBackground = true, heightDp = 700)
@Composable
private fun ResultDarkPreview() = QuizPreview(
    QuizUiState(
        step = QuizStep.Result,
        customTopic = "Indian railways",
        topic = "Indian railways",
        questions = previewQuestions,
        index = 9,
        picked = 0
    ),
    dark = true
)
