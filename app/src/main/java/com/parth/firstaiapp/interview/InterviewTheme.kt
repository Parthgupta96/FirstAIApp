package com.parth.firstaiapp.interview

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The Mock Interviewer's own "calm notebook" palette. The rest of the app keeps its Lab Notebook
// colours; only screens wrapped in InterviewTheme use these.
//
// Material has no "warning" role, so the warning colour (#B3541E) is stored as `tertiary`, and the
// blue accent (#2747D4) as `secondary`.
private val InterviewLight = lightColorScheme(
    primary = Color(0xFF157447),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF2747D4),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFFB3541E),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFBF7EE),
    onBackground = Color(0xFF073042),
    surface = Color(0xFFFBF7EE),
    onSurface = Color(0xFF073042),
    surfaceVariant = Color(0xFFEFE9DC),
    onSurfaceVariant = Color(0xFF3D5560),
    outline = Color(0xFF7A8B91),
    outlineVariant = Color(0xFFD9D2C3),
    secondaryContainer = Color(0xFFDCE6DA), // Selected chip background.
    onSecondaryContainer = Color(0xFF073042)
)

// The design only gave light colours. These keep the same hues, lightened for a dark background.
private val InterviewDark = darkColorScheme(
    primary = Color(0xFF7DD3A4),
    onPrimary = Color(0xFF00391F),
    secondary = Color(0xFFB9C3FF),
    onSecondary = Color(0xFF0A1F7A),
    tertiary = Color(0xFFFFB68E),
    onTertiary = Color(0xFF552000),
    background = Color(0xFF10191D),
    onBackground = Color(0xFFE3ECEE),
    surface = Color(0xFF10191D),
    onSurface = Color(0xFFE3ECEE),
    surfaceVariant = Color(0xFF26343A),
    onSurfaceVariant = Color(0xFFBAC8CD),
    outline = Color(0xFF84969B),
    outlineVariant = Color(0xFF35464C),
    secondaryContainer = Color(0xFF1F4A33),
    onSecondaryContainer = Color(0xFFE3ECEE)
)

@Composable
fun InterviewTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) InterviewDark else InterviewLight,
        // Material's default type scale: 16sp body text and large headlines. The app's own scale uses
        // monospace labels, which don't fit this calmer screen.
        typography = Typography(),
        content = content
    )
}
