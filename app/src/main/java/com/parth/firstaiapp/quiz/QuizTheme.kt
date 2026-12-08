package com.parth.firstaiapp.quiz

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colours Material has no role for: gold prizes, cards, and right/wrong answers.
 * [goldText] is separate from [gold] because #F2C14E is too pale to read as text on a light background.
 */
@Immutable
data class QuizColors(
    val gold: Color,
    val onGold: Color,
    val goldText: Color,
    val card: Color,
    val correct: Color,
    val wrong: Color,
    /** Text on the correct and wrong colours. */
    val onAnswer: Color
)

private val Navy = Color(0xFF0B1D3A)

private val DarkQuizColors = QuizColors(
    gold = Color(0xFFF2C14E),
    onGold = Navy,
    goldText = Color(0xFFF2C14E),
    card = Color(0xFF13294B),
    correct = Color(0xFF2E9E62),
    wrong = Color(0xFFD9534F),
    onAnswer = Color.White
)

// The design only gave dark colours. The light theme keeps the same gold, green and red, on a pale
// blue-grey background with white cards and navy text.
private val LightQuizColors = DarkQuizColors.copy(
    goldText = Color(0xFF8A6100),
    card = Color.White
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFF2C14E),
    onPrimary = Navy,
    background = Navy,
    onBackground = Color.White,
    surface = Navy,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFC3CEDF),
    outline = Color(0xFF6E83A3),
    outlineVariant = Color(0xFF2A4168),
    secondaryContainer = Color(0xFFF2C14E), // Selected chip.
    onSecondaryContainer = Navy
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF8A6100),
    onPrimary = Color.White,
    background = Color(0xFFEEF2F8),
    onBackground = Navy,
    surface = Color(0xFFEEF2F8),
    onSurface = Navy,
    onSurfaceVariant = Color(0xFF44546E),
    outline = Color(0xFF74839B),
    outlineVariant = Color(0xFFC9D2E0),
    secondaryContainer = Color(0xFFF2C14E),
    onSecondaryContainer = Navy
)

/** Provides [QuizColors]; staticCompositionLocalOf because they never change while a theme is shown. */
private val LocalQuizColors = staticCompositionLocalOf { DarkQuizColors }

@Composable
fun QuizTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalQuizColors provides if (darkTheme) DarkQuizColors else LightQuizColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = Typography(), // Material's defaults: body text is 16sp.
            content = content
        )
    }
}

/** Read the quiz colours as `QuizTheme.colors`, the same way as `MaterialTheme.colorScheme`. */
object QuizTheme {
    val colors: QuizColors
        @Composable get() = LocalQuizColors.current
}
