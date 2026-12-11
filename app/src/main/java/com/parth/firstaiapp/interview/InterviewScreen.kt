package com.parth.firstaiapp.interview

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parth.firstaiapp.R
import com.parth.firstaiapp.shareImage
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val ScreenPadding = 16.dp
private val Gap = 12.dp
private val CardShape = RoundedCornerShape(16.dp)
private val ButtonHeight = 56.dp

/** Stateful entry point: the only composable here that knows about the ViewModel. */
@Composable
fun InterviewScreen(
    modifier: Modifier = Modifier,
    viewModel: InterviewViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    InterviewTheme {
        InterviewContent(
            uiState = uiState,
            onTopic = viewModel::selectTopic,
            onLevel = viewModel::selectLevel,
            onStart = { viewModel.start(uiState.topic, uiState.level) },
            onSend = viewModel::submit,
            onRetry = viewModel::retry,
            onNewInterview = viewModel::newInterview,
            modifier = modifier
        )
    }
}

/** Picks the screen for the current step. Draws only what it is given, so previews need no ViewModel. */
@Composable
private fun InterviewContent(
    uiState: InterviewUiState,
    onTopic: (Topic) -> Unit,
    onLevel: (Level) -> Unit,
    onStart: () -> Unit,
    onSend: (String) -> Unit,
    onRetry: () -> Unit,
    onNewInterview: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The half-typed answer lives here, not in the ViewModel: a TextField works best when its text is
    // Compose state that updates in the same frame as the keystroke. Saveable, so it survives rotation.
    var draft by rememberSaveable { mutableStateOf("") }
    // The box is cleared only once an answer is accepted, so after a failure your answer is still there.
    // Comparing with the last count seen (also saved) stops a rotation from clearing it.
    var clearedAt by rememberSaveable { mutableIntStateOf(uiState.answered) }
    LaunchedEffect(uiState.answered) {
        if (uiState.answered != clearedAt) {
            draft = ""
            clearedAt = uiState.answered
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // `when` over a sealed interface must cover every step, or it won't compile.
        when (uiState.step) {
            InterviewStep.Setup -> SetupScreen(uiState.topic, uiState.level, onTopic, onLevel, onStart)
            InterviewStep.Interview -> InterviewChat(
                uiState = uiState,
                draft = draft,
                onDraftChange = { draft = it },
                onSend = { onSend(draft) },
                onRetry = onRetry
            )
            InterviewStep.Scorecard -> ScorecardScreen(uiState, onNewInterview = onNewInterview)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Screen 1: Setup

@Composable
private fun SetupScreen(
    topic: Topic,
    level: Level,
    onTopic: (Topic) -> Unit,
    onLevel: (Level) -> Unit,
    onStart: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(ScreenPadding)) {
        // weight(1f) takes the height the button leaves, which pins the button to the bottom.
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Gap)
        ) {
            Text(
                text = stringResource(R.string.setup_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.setup_subtitle, TOTAL_QUESTIONS),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SectionLabel(R.string.topic_label)
            ChoiceChips(Topic.entries, selected = topic, onSelect = onTopic, labelRes = { it.labelRes })
            SectionLabel(R.string.level_label)
            ChoiceChips(Level.entries, selected = level, onSelect = onLevel, labelRes = { it.labelRes })
        }
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(ButtonHeight),
            shape = CardShape
        ) {
            Text(stringResource(R.string.start_interview), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SectionLabel(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() }
    )
}

/** One chip per option; exactly one is selected. Wraps onto a new line when the row is full. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceChips(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    labelRes: (T) -> Int
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            // A chip is drawn 32dp tall, but Material pads its touch area to 48dp.
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(stringResource(labelRes(option)), style = MaterialTheme.typography.bodyLarge) }
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Screen 2: Interview

@Composable
private fun InterviewChat(
    uiState: InterviewUiState,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit
) {
    val listState = rememberLazyListState()
    val itemCount = uiState.messages.size + if (uiState.waiting) 1 else 0
    // Scroll to the newest message (or the dots) whenever one is added.
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(start = ScreenPadding, end = ScreenPadding, top = ScreenPadding, bottom = Gap),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.question_of, uiState.question, TOTAL_QUESTIONS),
                style = MaterialTheme.typography.titleLarge
            )
            StepProgress(current = uiState.question, total = TOTAL_QUESTIONS)
            TokenMeter(uiState.requestTokens, uiState.totalTokens, uiState.usage.usd)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            state = listState,
            // Takes all the height left between the header and the answer box.
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Gap)
        ) {
            items(uiState.messages) { MessageBubble(it) }
            if (uiState.waiting) item { TypingDots() }
        }

        if (uiState.failed) ErrorRow(uiState, onRetry)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        AnswerBar(
            value = draft,
            onValueChange = onDraftChange,
            // No answering before the first question has arrived, or while a request is running.
            enabled = !uiState.waiting,
            sendEnabled = draft.isNotBlank() && !uiState.waiting && uiState.messages.isNotEmpty(),
            onSend = onSend
        )
    }
}

/** The error as text, plus a Retry button that repeats the request that failed. */
@Composable
private fun ErrorRow(uiState: InterviewUiState, onRetry: () -> Unit) {
    val message = uiState.error ?: uiState.errorRes?.let { stringResource(it) }.orEmpty()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap)
    ) {
        Text(
            text = stringResource(R.string.error_message, message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
        )
        TextButton(onClick = onRetry, modifier = Modifier.height(48.dp)) {
            Text(stringResource(R.string.retry), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** One segment per question; segments up to the current question are filled. */
@Composable
private fun StepProgress(current: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }, // The text above already says it.
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(total) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (index < current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
            )
        }
    }
}

/**
 * Total tokens and cost, plus one bar per request for its input tokens, oldest on the left. With
 * full memory every request resends the conversation so far, so the bars climb: that growth is
 * what memory costs.
 */
@Composable
private fun TokenMeter(requestTokens: List<Int>, totalTokens: Int, costUsd: Double) {
    val largest = requestTokens.maxOrNull()?.coerceAtLeast(1) ?: 1
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap)
    ) {
        Text(
            text = stringResource(R.string.token_meter, totalTokens, costUsd),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.height(20.dp).clearAndSetSemantics { },
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            requestTokens.forEachIndexed { index, tokens ->
                // key() gives each bar its own remembered animation, so only the new bar grows in.
                key(index) { MeterBar(fraction = tokens.toFloat() / largest) }
            }
        }
    }
}

@Composable
private fun MeterBar(fraction: Float) {
    // Starts at 0 the first time, then animates to each new height (bars shrink when a bigger one arrives).
    // Previews are still images, so they draw the final height straight away.
    val inPreview = LocalInspectionMode.current
    val height = remember { Animatable(if (inPreview) fraction else 0f) }
    LaunchedEffect(fraction) { height.animateTo(fraction, tween(600, easing = FastOutSlowInEasing)) }
    Box(
        Modifier
            .width(6.dp)
            .fillMaxHeight(height.value.coerceAtLeast(0.05f))
            .clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.secondary)
    )
}

/** Interviewer on the left in an outlined card; your answers on the right in a filled green card. */
@Composable
private fun MessageBubble(message: ChatMessage) {
    val colors = MaterialTheme.colorScheme
    val speaker = stringResource(if (message.fromInterviewer) R.string.interviewer else R.string.you)
    val description = stringResource(R.string.speaker_message, speaker, message.text)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromInterviewer) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            shape = CardShape,
            color = if (message.fromInterviewer) colors.surface else colors.primary,
            contentColor = if (message.fromInterviewer) colors.onSurface else colors.onPrimary,
            border = if (message.fromInterviewer) BorderStroke(1.dp, colors.outlineVariant) else null,
            // Short of full width, so the left/right sides stay obvious. TalkBack reads who said it.
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clearAndSetSemantics { contentDescription = description }
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

/** Three dots that fade in turn, in an interviewer-style card. */
@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "typing")
    val description = stringResource(R.string.interviewer_typing)
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        // A live region is announced by TalkBack when it appears.
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = description
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(3) { index ->
                val alpha by transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(450),
                        repeatMode = RepeatMode.Reverse,
                        // Each dot starts a little later than the one before, so they ripple.
                        initialStartOffset = StartOffset(index * 150)
                    ),
                    label = "dot$index"
                )
                Box(
                    Modifier
                        .size(8.dp)
                        // Reading alpha in graphicsLayer redraws each frame without recomposing.
                        .graphicsLayer { this.alpha = alpha }
                        .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                )
            }
        }
    }
}

/** Sits at the bottom of the screen; the screen's imePadding keeps it above the keyboard. */
@Composable
private fun AnswerBar(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    sendEnabled: Boolean,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = Gap),
        horizontalArrangement = Arrangement.spacedBy(Gap),
        verticalAlignment = Alignment.Bottom
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.answer_placeholder)) },
            textStyle = MaterialTheme.typography.bodyLarge,
            minLines = 2,
            maxLines = 5, // Grows with the answer, then scrolls inside the box.
            shape = CardShape,
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant)
        )
        Button(
            onClick = onSend,
            enabled = sendEnabled,
            modifier = Modifier.height(ButtonHeight),
            shape = CardShape
        ) {
            Text(stringResource(R.string.send), style = MaterialTheme.typography.titleMedium)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Screen 3: Scorecard

@Composable
private fun ScorecardScreen(uiState: InterviewUiState, onNewInterview: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // A GraphicsLayer holds a recording of drawing commands that can be replayed or turned into a bitmap.
    val cardLayer = rememberGraphicsLayer()
    var shareError by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme

    Column(
        // No padding here: the captured column below carries its own, so the image gets margins too.
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Gap)
    ) {
        // Everything in this column, and nothing else, goes into the shared image.
        Column(
            modifier = Modifier
                .drawWithContent {
                    // Record the scorecard into the layer, then draw the layer so it still shows on screen.
                    cardLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(cardLayer)
                }
                // Without a background the image would be see-through outside the cards.
                .background(colors.background)
                .padding(ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Gap)
        ) {
            Text(
                text = stringResource(R.string.your_score),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurfaceVariant,
                modifier = Modifier.semantics { heading() }
            )
            uiState.fullMemory?.let { FullResult(it, showScore = true) }

            SectionLabel(R.string.memory_comparison)
            // IntrinsicSize.Min makes the row as tall as its tallest card, so both cards match in height.
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Gap)
            ) {
                MemoryCard(R.string.full_memory, uiState.fullMemory, Modifier.weight(1f))
                MemoryCard(R.string.last_three_turns, uiState.lastThreeTurns, Modifier.weight(1f))
            }

            SectionLabel(R.string.last_three_turns_said)
            uiState.lastThreeTurns?.let { FullResult(it, showScore = false) }

            Text(
                text = stringResource(R.string.interview_footer),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = ScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(Gap)
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        shareError = try {
                            shareImage(context, cardLayer, fileName = "interview.png")
                            null
                        } catch (e: Exception) {
                            e.localizedMessage ?: e.toString()
                        }
                    }
                },
                modifier = Modifier.weight(1f).height(ButtonHeight),
                shape = CardShape
            ) {
                Text(stringResource(R.string.share), style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = onNewInterview,
                modifier = Modifier.weight(1f).height(ButtonHeight),
                shape = CardShape
            ) {
                Text(stringResource(R.string.new_interview), style = MaterialTheme.typography.titleMedium)
            }
        }
        shareError?.let {
            Text(
                text = stringResource(R.string.error_message, it),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.error,
                modifier = Modifier.padding(horizontal = ScreenPadding)
            )
        }
    }
}

/** The score (optional) and the three feedback cards, or the plain reply if it couldn't be read. */
@Composable
private fun FullResult(result: FinalResult, showScore: Boolean) {
    val card = result.scorecard
    if (card == null) {
        NotebookCard(Modifier.fillMaxWidth()) {
            Text(result.reply, style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    val colors = MaterialTheme.colorScheme
    if (showScore) CountingScore(card.score)
    FeedbackCard(R.string.strongest_answer, card.strongest, accent = colors.primary)
    FeedbackCard(R.string.weakest_answer, card.weakest, accent = colors.tertiary)
    FeedbackCard(R.string.study_next, card.studyNext, accent = colors.secondary)
}

/** Counts up from 0 to [score] when the scorecard first appears. */
@Composable
private fun CountingScore(score: Int) {
    // Previews are still images, so they start at the final number instead of 0.
    val start = if (LocalInspectionMode.current) score.toFloat() else 0f
    val shown = remember(score) { Animatable(start) }
    LaunchedEffect(score) {
        shown.animateTo(score.toFloat(), tween(durationMillis = 1200, easing = FastOutSlowInEasing))
    }
    val description = stringResource(R.string.score_description, score)

    Row(
        verticalAlignment = Alignment.Bottom,
        // Read the final score once, not every number on the way up.
        modifier = Modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        Text(
            text = shown.value.roundToInt().toString(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 112.sp,
            lineHeight = 112.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.alignByBaseline()
        )
        Text(
            text = stringResource(R.string.out_of_ten),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.alignByBaseline()
        )
    }
}

/** 16dp rounded card with a thin border and no shadow. */
@Composable
private fun NotebookCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun FeedbackCard(@StringRes labelRes: Int, text: String, accent: Color) {
    NotebookCard(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.titleSmall,
            color = accent,
            modifier = Modifier.semantics { heading() }
        )
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** One column of the comparison: the score and the input tokens of that final request. */
@Composable
private fun MemoryCard(@StringRes labelRes: Int, result: FinalResult?, modifier: Modifier = Modifier) {
    NotebookCard(modifier.fillMaxHeight()) {
        Text(stringResource(labelRes), style = MaterialTheme.typography.titleSmall)
        val score = result?.scorecard?.score
        Text(
            text = if (score != null) stringResource(R.string.score_out_of_ten, score) else stringResource(R.string.no_score),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        if (result != null) {
            Text(
                text = stringResource(R.string.input_tokens, result.inputTokens),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Previews: every screen in light and dark. The sample data lives here, so the app has no fake data.

@Composable
private fun PreviewHost(uiState: InterviewUiState, darkTheme: Boolean) {
    InterviewTheme(darkTheme = darkTheme) {
        InterviewContent(uiState, {}, {}, {}, {}, {}, {})
    }
}

private val previewInterview = InterviewUiState(
    step = InterviewStep.Interview,
    answered = 2,
    messages = listOf(
        ChatMessage(true, "What is recomposition in Jetpack Compose, and what triggers it?"),
        ChatMessage(false, "Compose runs a composable again when state it reads changes."),
        ChatMessage(true, "How would you stop a list item from recomposing when another item changed?"),
        ChatMessage(false, "Give each item a stable key and stable parameters, so Compose can skip it."),
        ChatMessage(true, "What does remember do, and how is it different from rememberSaveable?")
    ),
    requestTokens = listOf(160, 380, 700),
    usage = Usage(input = 1_240, output = 180)
)

private val previewScorecard = InterviewUiState(
    step = InterviewStep.Scorecard,
    answered = TOTAL_QUESTIONS,
    fullMemory = FinalResult(
        reply = """
            Score: 7/10
            Strongest: Answer 1, a clear explanation of what triggers recomposition.
            Weakest: Answer 3, missed that only rememberSaveable survives process death.
            Study next: Stability and skipping
        """.trimIndent(),
        inputTokens = 1_820
    ),
    lastThreeTurns = FinalResult(
        reply = """
            Score: 6/10
            Strongest: Answer 4, good use of LaunchedEffect.
            Weakest: Answers 1 and 2 are missing, so I can't judge them.
            Study next: Side effects in Compose
        """.trimIndent(),
        inputTokens = 960
    )
)

@Preview(name = "Setup", heightDp = 700)
@Composable
private fun SetupPreview() = PreviewHost(InterviewUiState(), darkTheme = false)

@Preview(name = "Setup dark", heightDp = 700)
@Composable
private fun SetupDarkPreview() = PreviewHost(InterviewUiState(), darkTheme = true)

@Preview(name = "Interview", heightDp = 800)
@Composable
private fun InterviewPreview() = PreviewHost(previewInterview, darkTheme = false)

@Preview(name = "Interview dark, error", heightDp = 800)
@Composable
private fun InterviewDarkPreview() =
    PreviewHost(previewInterview.copy(errorRes = R.string.unknown_error), darkTheme = true)

@Preview(name = "Scorecard", heightDp = 1500)
@Composable
private fun ScorecardPreview() = PreviewHost(previewScorecard, darkTheme = false)

@Preview(name = "Scorecard dark", heightDp = 1500)
@Composable
private fun ScorecardDarkPreview() = PreviewHost(previewScorecard, darkTheme = true)
