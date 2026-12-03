package com.parth.firstaiapp

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.rememberMarkdownState
import com.parth.firstaiapp.ui.theme.FirstAIAppTheme
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlinx.coroutines.delay

/** Stateful entry point: the only composable here that knows about the ViewModel. */
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    ChatContent(
        uiState = uiState,
        onSend = viewModel::sendMessage,
        onStop = viewModel::stop,
        modifier = modifier
    )
}

/** Draws whatever state it is given, so previews can show every state without calling Gemini. */
@Composable
private fun ChatContent(
    uiState: ChatUiState,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Saveable, so a half-typed prompt survives a visit to the playground.
    var input by rememberSaveable { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                // weight(1f) takes all the height the input bar leaves, pinning the bar to the bottom.
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (uiState) {
                is ChatUiState.Initial -> Text(
                    text = stringResource(R.string.type_a_prompt),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                is ChatUiState.Exchange -> {
                    PromptCard(uiState.prompt, uiState.tokenCount)
                    LabelledCard(stringResource(R.string.reply_label)) { ReplyContent(uiState) }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InputBar(
            value = input,
            onValueChange = { input = it },
            sendEnabled = input.isNotBlank() && !uiState.isBusy,
            showStop = uiState.isBusy,
            onStop = onStop,
            onSend = {
                onSend(input)
                input = "" // The prompt is now visible in its card, so the field can start fresh.
            }
        )
    }
}

@Composable
private fun PromptCard(prompt: String, tokenCount: Int? = null) {
    LabelledCard(
        label = stringResource(R.string.prompt_label),
        // The count is a separate request, so there is no badge until it answers.
        badge = tokenCount?.let { stringResource(R.string.token_count, it) }
    ) {
        Text(prompt, style = MaterialTheme.typography.bodyLarge)
    }
}

/** What goes inside the REPLY card for each state. */
@Composable
private fun ReplyContent(state: ChatUiState.Exchange) {
    when (state) {
        is ChatUiState.Loading -> ThinkingIndicator()

        is ChatUiState.Cancelled -> Text(
            text = stringResource(R.string.stopped),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        is ChatUiState.Reply -> {
            val shown = rememberTypedText(state.response, streaming = state.total == null)
            MarkdownReply(shown)
            if (state.total == null || shown.length < state.response.length) TypingCaret()
            if (state.total != null) {
                val stats = stringResource(
                    R.string.reply_stats,
                    state.ttft.inWholeMilliseconds,
                    state.total.toDouble(DurationUnit.SECONDS)
                )
                Text(
                    text = if (state.stopped) "$stats · ${stringResource(R.string.stopped)}" else stats,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is ChatUiState.Error -> {
            if (state.partialResponse.isNotEmpty()) MarkdownReply(state.partialResponse)
            val message = state.message
                ?: state.messageResId?.let { stringResource(it) }
                ?: stringResource(R.string.unknown_error)
            Text(
                text = stringResource(R.string.error_message, message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/**
 * Chunks arrive in bursts of many words. This reveals them a few characters at a time so the reply
 * looks typed. It only affects drawing: the timings come from the ViewModel.
 */
@Composable
private fun rememberTypedText(text: String, streaming: Boolean): String {
    // An already finished reply (e.g. after rotating the phone) is shown in full straight away.
    var shown by remember { mutableIntStateOf(if (streaming) 0 else text.length) }
    LaunchedEffect(text) { // Restarts for each chunk, continuing from where it had got to.
        // Scale 0 means the user turned animations off in system settings.
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) shown = text.length
        while (shown < text.length) {
            // The further behind it is, the bigger the step, so it never lags far.
            val step = ((text.length - shown) / 10).coerceAtLeast(2)
            shown = (shown + step).coerceAtMost(text.length)
            delay(40)
        }
    }
    return text.take(shown)
}

@Composable
private fun TypingCaret() {
    val transition = rememberInfiniteTransition(label = "caret")
    val alpha = transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
        label = "blink"
    )
    Box(
        Modifier
            .size(width = 2.dp, height = 16.dp)
            .graphicsLayer { this.alpha = alpha.value }
            .background(MaterialTheme.colorScheme.primary)
    )
}

/** Bordered card with a label, an optional badge and a divider above its content. */
@Composable
internal fun LabelledCard(
    label: String,
    badge: String? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        // Surface sets the default text colour for its content.
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Lets screen reader users jump between cards by heading.
                    modifier = Modifier.semantics { heading() }
                )
                if (badge != null) Badge(badge)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

/** Small highlighted value, shared by the chat and sampling screens. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryFixed,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryFixed, RoundedCornerShape(2.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/**
 * Gemini replies in Markdown, where symbols mean formatting (`#` heading, `**` bold, `*` bullet).
 * Text() prints those symbols as they are; Markdown() parses them and draws styled text instead.
 */
@Composable
private fun MarkdownReply(reply: String) {
    val type = MaterialTheme.typography
    val body = type.bodyMedium
    val smallHeading = body.copy(fontWeight = FontWeight.SemiBold)

    Markdown(
        // retainState keeps the old text on screen while new text is parsed. Without it the reply
        // would go blank on every update while streaming.
        markdownState = rememberMarkdownState(reply, retainState = true),
        colors = markdownColor(text = MaterialTheme.colorScheme.onSurface),
        // The library's default headings use display sizes, which are too big inside a card.
        typography = markdownTypography(
            h1 = type.titleLarge,
            h2 = type.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            h3 = smallHeading,
            h4 = smallHeading,
            h5 = smallHeading,
            h6 = smallHeading,
            text = body,
            paragraph = body,
            list = body,
            ordered = body,
            bullet = body,
            quote = body.copy(fontStyle = FontStyle.Italic),
            code = body.copy(fontFamily = FontFamily.Monospace),
            inlineCode = body.copy(fontFamily = FontFamily.Monospace),
            table = body,
            textLink = TextLinkStyles(
                SpanStyle(
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline
                )
            )
        ),
        modifier = Modifier.fillMaxWidth(),
        // If parsing ever fails, show the raw reply: the library's default shows nothing.
        error = { Text(reply, style = body) }
    )
}

@Composable
private fun ThinkingIndicator() {
    // Runs for as long as this composable is on screen, and stops when the state changes.
    // Compose also stops it when the user turns animations off in system settings.
    val transition = rememberInfiniteTransition(label = "thinking")
    val pulse = transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        // A live region is read aloud by TalkBack when it appears.
        modifier = Modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_sparkle),
            contentDescription = null, // Decorative: the text beside it says the same thing.
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .size(24.dp)
                // Reading pulse.value inside this lambda redraws each frame without recomposing.
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                }
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.thinking),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { alpha = pulse.value }
        )
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    sendEnabled: Boolean,
    showStop: Boolean,
    onStop: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.ask_gemini_placeholder)) },
            maxLines = 3,
            shape = RoundedCornerShape(4.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
        if (showStop) {
            OutlinedIconButton(
                onClick = onStop,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(4.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_stop),
                    contentDescription = stringResource(R.string.stop)
                )
            }
        }
        FilledIconButton(
            onClick = onSend,
            enabled = sendEnabled,
            modifier = Modifier.size(56.dp), // Same height as a one-line text field.
            shape = RoundedCornerShape(4.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_send),
                contentDescription = stringResource(R.string.send)
            )
        }
    }
}

// Previews render in Android Studio without running the app or calling Gemini.
private const val SAMPLE_PROMPT = "Explain what a token is in an LLM."

@Composable
private fun PreviewHost(uiState: ChatUiState, darkTheme: Boolean = false) {
    FirstAIAppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            ChatContent(uiState = uiState, onSend = {}, onStop = {})
        }
    }
}

private val sampleSuccess = ChatUiState.Reply(
    prompt = SAMPLE_PROMPT,
    response = """
        # Tokens
        A **token** is the basic unit of text an LLM reads.

        * Often a *word* or part of one
        * Sometimes `punctuation`
    """.trimIndent(),
    tokenCount = 9,
    ttft = 640.milliseconds,
    total = 2.1.seconds
)

@Preview(heightDp = 500)
@Composable
private fun InitialPreview() = PreviewHost(ChatUiState.Initial)

@Preview(heightDp = 500)
@Composable
private fun ThinkingPreview() = PreviewHost(ChatUiState.Loading(SAMPLE_PROMPT))

@Preview(heightDp = 500)
@Composable
private fun SuccessPreview() = PreviewHost(sampleSuccess)

@Preview(heightDp = 500)
@Composable
private fun StreamingPreview() = PreviewHost(sampleSuccess.copy(total = null))

@Preview(heightDp = 500)
@Composable
private fun ErrorPreview() =
    PreviewHost(ChatUiState.Error(SAMPLE_PROMPT, messageResId = R.string.empty_response))

@Preview(heightDp = 500)
@Composable
private fun InitialDarkPreview() = PreviewHost(ChatUiState.Initial, darkTheme = true)

@Preview(heightDp = 500)
@Composable
private fun ThinkingDarkPreview() =
    PreviewHost(ChatUiState.Loading(SAMPLE_PROMPT), darkTheme = true)

@Preview(heightDp = 500)
@Composable
private fun SuccessDarkPreview() = PreviewHost(sampleSuccess, darkTheme = true)

@Preview(heightDp = 500)
@Composable
private fun ErrorDarkPreview() = PreviewHost(
    ChatUiState.Error(SAMPLE_PROMPT, messageResId = R.string.empty_response),
    darkTheme = true
)
