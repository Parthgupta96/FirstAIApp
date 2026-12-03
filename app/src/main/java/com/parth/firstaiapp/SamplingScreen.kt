package com.parth.firstaiapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parth.firstaiapp.ui.theme.FirstAIAppTheme
import kotlinx.coroutines.delay

/** Stateful entry point. Everything here is local maths: no AI model is called. */
@Composable
fun SamplingScreen(
    modifier: Modifier = Modifier,
    viewModel: SamplingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    SamplingContent(
        uiState = uiState,
        onTemperature = viewModel::setTemperature,
        onTopK = viewModel::setTopK,
        onTopP = viewModel::setTopP,
        onPick = viewModel::pickWords,
        modifier = modifier
    )
}

@Composable
private fun SamplingContent(
    uiState: SamplingUiState,
    onTemperature: (Float) -> Unit,
    onTopK: (Float) -> Unit,
    onTopP: (Float) -> Unit,
    onPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Outside the scrolling column, so it stays at the top while the rest scrolls.
        Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            SentenceCard(if (uiState.adjusted) uiState.kept else emptyList())
        }
        Column(
            modifier = Modifier
                // Takes the height the button leaves, so the button stays visible below.
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LabelledCard(stringResource(R.string.settings_label)) {
                Column {
                    SettingSlider(
                        label = stringResource(R.string.temperature),
                        valueText = stringResource(R.string.two_decimals, uiState.temperature),
                        value = uiState.temperature.toFloat(),
                        range = 0.1f..2f,
                        onValueChange = onTemperature
                    )
                    SettingSlider(
                        label = stringResource(R.string.top_k),
                        valueText = uiState.topK.toString(),
                        value = uiState.topK.toFloat(),
                        range = 1f..6f,
                        steps = 4, // Stops between the two ends: 2, 3, 4 and 5.
                        onValueChange = onTopK
                    )
                    SettingSlider(
                        label = stringResource(R.string.top_p),
                        valueText = stringResource(R.string.two_decimals, uiState.topP),
                        value = uiState.topP.toFloat(),
                        range = 0.1f..1f,
                        onValueChange = onTopP
                    )
                }
            }
            LabelledCard(stringResource(R.string.words_label)) {
                uiState.words.forEach { (word, probability) ->
                    WordBar(
                        word = word,
                        probability = probability,
                        kept = word in uiState.keptWords,
                        picks = uiState.picks?.get(word)
                    )
                }
                Text(
                    text = stringResource(R.string.sampling_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onPick,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .heightIn(min = 56.dp), // As tall as the chat input bar; grows with large fonts.
            shape = RoundedCornerShape(4.dp)
        ) {
            Text(stringResource(R.string.pick_words, PICK_COUNT))
        }
    }
}

/**
 * Keeps filling the blank with a random draw from [kept], so likelier words show up more often.
 * With no words it shows the blank itself.
 */
@Composable
private fun SentenceCard(kept: List<Pair<String, Double>>) {
    val words = kept.map { it.first }
    var shown by remember(words) { mutableStateOf(if (kept.isEmpty()) null else pick(kept)) }
    // Lets the running loop read the newest probabilities. Restarting it on every small slider
    // movement instead would reset the delay and flicker through words during a drag.
    val latestKept by rememberUpdatedState(kept)
    LaunchedEffect(words) { // Restarts only when the set of words changes.
        while (words.size > 1) {
            delay(800)
            shown = pick(latestKept)
        }
    }

    val start = stringResource(R.string.sampling_sentence)
    val blank = stringResource(R.string.sampling_blank)
    // A fixed description, so TalkBack reads all the choices instead of a word that keeps changing.
    val spoken = "$start ${words.ifEmpty { listOf(blank) }.joinToString()}"

    LabelledCard(stringResource(R.string.sentence_label)) {
        Text(
            text = buildAnnotatedString {
                append("$start ")
                val word = shown
                if (word == null) {
                    append(blank)
                } else {
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) { append(word) }
                }
            },
            style = MaterialTheme.typography.bodyLarge,
            minLines = 2, // A long word wraps; reserving the line stops the screen jumping.
            modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }
        )
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    steps: Int = 0 // 0 means the slider moves smoothly.
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Badge(valueText)
    }
    Slider(
        value = value,
        onValueChange = onValueChange, // Called continuously during a drag, so the bars move live.
        valueRange = range,
        steps = steps,
        // The default track colour is not part of this app's palette.
        colors = SliderDefaults.colors(
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            activeTickColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        // TalkBack would otherwise read an unnamed percentage.
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = valueText
        }
    )
}

@Composable
private fun WordBar(word: String, probability: Double, kept: Boolean, picks: Int?) {
    val colors = MaterialTheme.colorScheme
    // picks is null before the button is pressed, and null != 0, so nothing extra is greyed then.
    val active = kept && picks != 0
    val textColor = if (active) colors.onSurface else colors.outline
    val removed = stringResource(R.string.removed)
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {
            // Grey alone means nothing to a screen reader.
            if (!kept) stateDescription = removed
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = word,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.weight(1f)
            )
            if (picks != null) Badge(stringResource(R.string.picked_times, picks))
            Text(
                text = stringResource(R.string.percent, probability * 100),
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
        // Outer box is the full-width track; the inner one fills the word's share of it.
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.surfaceVariant)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(probability.toFloat())
                    .height(12.dp)
                    .background(if (active) colors.primary else colors.outline)
            )
        }
    }
}

@Composable
private fun PreviewHost(uiState: SamplingUiState, darkTheme: Boolean = false) {
    FirstAIAppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SamplingContent(uiState, {}, {}, {}, {})
        }
    }
}

@Preview(heightDp = 850)
@Composable
private fun SamplingPreview() = PreviewHost(SamplingUiState(topK = 3))

@Preview(heightDp = 850)
@Composable
private fun SamplingDarkPreview() = PreviewHost(
    SamplingUiState(topK = 2, picks = mapOf("flexible" to 12, "open" to 8)),
    darkTheme = true
)
