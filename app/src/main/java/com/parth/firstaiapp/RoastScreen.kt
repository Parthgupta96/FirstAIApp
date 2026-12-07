package com.parth.firstaiapp

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.parth.firstaiapp.ui.theme.FirstAIAppTheme
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Stateful entry point: the only composable here that knows about the ViewModel. */
@Composable
fun RoastScreen(
    modifier: Modifier = Modifier,
    viewModel: RoastViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    RoastContent(
        uiState = uiState,
        onStyle = viewModel::selectStyle,
        onRoast = viewModel::roast,
        modifier = modifier
    )
}

@Composable
private fun RoastContent(
    uiState: RoastUiState,
    onStyle: (Style) -> Unit,
    onRoast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Saveable, so pasted code survives rotation and a visit to another screen.
    var code by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = code,
            onValueChange = { code = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            placeholder = { Text(stringResource(R.string.paste_code_placeholder)) },
            minLines = 6,
            maxLines = 12,
            shape = RoundedCornerShape(4.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )

        StyleChips(selected = uiState.style, onSelect = onStyle)

        Button(
            onClick = { onRoast(code) },
            enabled = code.isNotBlank() && !uiState.isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(4.dp)
        ) {
            Text(stringResource(R.string.roast_me), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }

        RoastResult(uiState)
    }
}

/** Picks which model answers: same code, different system instruction. */
@Composable
private fun StyleChips(selected: Style, onSelect: (Style) -> Unit) {
    // Scrolls sideways if the three chips don't fit on a narrow phone.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Style.entries.forEach { style ->
            FilterChip(
                selected = style == selected,
                onClick = { onSelect(style) },
                label = { Text(stringResource(style.labelRes)) }
            )
        }
    }
}

private val Style.labelRes: Int
    get() = when (this) {
        Style.PLAIN -> R.string.style_plain
        Style.PERSONA -> R.string.style_persona
        Style.EXAMPLES -> R.string.style_examples
    }

@Composable
private fun RoastResult(uiState: RoastUiState) {
    val roast = uiState.roast
    when {
        uiState.isBusy && uiState.reply.isEmpty() -> Text(
            stringResource(R.string.thinking),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // While streaming, and whenever the reply doesn't have all three labels: show it as it is.
        roast == null && uiState.reply.isNotEmpty() -> LabelledCard(stringResource(R.string.reply_label)) {
            Text(uiState.reply, style = MaterialTheme.typography.bodyMedium)
        }

        roast != null -> ShareableRoastCard(uiState.code, roast)
    }

    if (uiState.failed) {
        val message = uiState.error ?: uiState.errorRes?.let { stringResource(it) }.orEmpty()
        Text(
            text = stringResource(R.string.error_message, message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}

/** The card plus a Share button that turns only the card into a PNG. */
@Composable
private fun ShareableRoastCard(code: String, roast: Roast) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // A GraphicsLayer holds a recording of drawing commands that can be replayed or turned into a bitmap.
    val cardLayer = rememberGraphicsLayer()
    var shareError by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RoastCard(
            code = code,
            roast = roast,
            modifier = Modifier.drawWithContent {
                // Record the card into the layer, then draw the layer so it still shows on screen.
                cardLayer.record { this@drawWithContent.drawContent() }
                drawLayer(cardLayer)
            }
        )
        OutlinedButton(
            onClick = {
                scope.launch {
                    shareError = try {
                        shareCard(context, cardLayer)
                        null
                    } catch (e: Exception) {
                        e.localizedMessage ?: e.toString()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(4.dp)
        ) {
            Text(stringResource(R.string.share))
        }
        shareError?.let {
            Text(
                text = stringResource(R.string.error_message, it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

/** Saves the card as a PNG in the cache folder and opens the share sheet. */
private suspend fun shareCard(context: Context, layer: GraphicsLayer) {
    val bitmap = layer.toImageBitmap().asAndroidBitmap()
    // Disk work goes to the IO thread pool so the UI doesn't stutter.
    val file = withContext(Dispatchers.IO) {
        // Must match the folder in res/xml/file_paths.xml. Same name each time: the old one is replaced.
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        File(dir, "roast.png").also { file ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    // Other apps can't read our private files. FileProvider gives them a content:// link instead,
    // which only works for the apps we grant it to.
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri) // Lets the share sheet show a preview of the image.
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share)))
}

// The card is always dark, whatever the app theme, so the shared image looks the same everywhere.
private val CardBackground = Color(0xFF14161C)
private val CodeBackground = Color(0xFF22252E)
private val CardText = Color(0xFFF2F3F7)
private val CardMuted = Color(0xFF9AA0AE)
private val ScoreRed = Color(0xFFFF5A5F)
private val ScoreAmber = Color(0xFFFFB020)
private val ScoreGreen = Color(0xFF34D399)

private fun scoreColor(score: Int) = when (score) {
    in 0..4 -> ScoreRed
    in 5..7 -> ScoreAmber
    else -> ScoreGreen
}

@Composable
private fun RoastCard(code: String, roast: Roast, modifier: Modifier = Modifier) {
    val mono = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBackground)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = code,
            style = mono,
            color = CardMuted,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = roast.roast,
            color = CardText,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = roast.fix,
            style = mono,
            color = CardText,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CodeBackground)
                .padding(12.dp)
        )
        CountingScore(roast.score)
        Text(
            text = stringResource(R.string.roast_footer),
            style = MaterialTheme.typography.labelMedium,
            color = CardMuted
        )
    }
}

/** Counts up from 0 to [score], changing colour as it passes 5 and 8. */
@Composable
private fun CountingScore(score: Int) {
    // Animatable is a value you can animate from a coroutine. remember(score) starts at 0 for each new score.
    val shown = remember(score) { Animatable(0f) }
    LaunchedEffect(score) {
        // Compose skips straight to the end when the user has turned animations off.
        shown.animateTo(score.toFloat(), tween(durationMillis = 1200, easing = FastOutSlowInEasing))
    }
    val value = shown.value.roundToInt()
    val description = stringResource(R.string.score_description, score)

    Row(
        verticalAlignment = Alignment.Bottom,
        // Read the final score once, rather than every number on the way up.
        modifier = Modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        Text(
            text = value.toString(),
            color = scoreColor(value),
            fontSize = 96.sp,
            lineHeight = 96.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.alignByBaseline()
        )
        Text(
            text = stringResource(R.string.out_of_ten),
            color = CardMuted,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.alignByBaseline()
        )
    }
}

// Previews render in Android Studio without calling Gemini.
private const val SAMPLE_CODE = "val name = user!!.profile!!.name!!"

@Composable
private fun PreviewHost(uiState: RoastUiState, darkTheme: Boolean = false) {
    FirstAIAppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            RoastContent(uiState, {}, {})
        }
    }
}

private val sampleDone = RoastUiState(
    code = SAMPLE_CODE,
    reply = """
        Roast: Three !! in one line. That's not null safety, that's a trust exercise.
        Fix: val name = user?.profile?.name ?: "Guest"
        Score: 2/10
    """.trimIndent()
)

@Preview(heightDp = 900)
@Composable
private fun RoastCardPreview() = PreviewHost(sampleDone)

@Preview(heightDp = 600)
@Composable
private fun PlainReplyPreview() = PreviewHost(
    RoastUiState(style = Style.PLAIN, code = SAMPLE_CODE, reply = "This line uses the not-null assertion operator three times...")
)

@Preview(heightDp = 600)
@Composable
private fun ErrorDarkPreview() =
    PreviewHost(RoastUiState(errorRes = R.string.empty_response), darkTheme = true)
