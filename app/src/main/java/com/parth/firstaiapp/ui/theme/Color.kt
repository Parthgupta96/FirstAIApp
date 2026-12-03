package com.parth.firstaiapp.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// A ColorScheme maps Material "roles" to colours. UI code asks for a role (e.g. `onSurface`,
// meaning "content drawn on top of a surface"), so switching light/dark needs no UI changes.

// Values taken from the Stitch "Lab Notebook" design.
val LightColors = lightColorScheme(
    primary = Color(0xFF0037B0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1D4ED8),
    onPrimaryContainer = Color(0xFFCAD3FF),
    primaryFixed = Color(0xFFDCE1FF),
    onPrimaryFixed = Color(0xFF001551),
    secondary = Color(0xFF515F74),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF131B2E),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF131B2E),
    surfaceVariant = Color(0xFFDAE2FD),
    onSurfaceVariant = Color(0xFF434655),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    outline = Color(0xFF747686),
    outlineVariant = Color(0xFFC4C5D7),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

// Stitch only drew a light screen. These dark values are derived from its cobalt palette.
val DarkColors = darkColorScheme(
    primary = Color(0xFFB7C4FF),
    onPrimary = Color(0xFF001551),
    primaryContainer = Color(0xFF0039B5),
    onPrimaryContainer = Color(0xFFDCE1FF),
    // "Fixed" roles deliberately keep the same colour in light and dark.
    primaryFixed = Color(0xFFDCE1FF),
    onPrimaryFixed = Color(0xFF001551),
    secondary = Color(0xFFB9C7DF),
    onSecondary = Color(0xFF0D1C2E),
    background = Color(0xFF0F1524),
    onBackground = Color(0xFFDAE2FD),
    surface = Color(0xFF0F1524),
    onSurface = Color(0xFFDAE2FD),
    surfaceVariant = Color(0xFF283044),
    onSurfaceVariant = Color(0xFFC4C5D7),
    surfaceContainerLowest = Color(0xFF0A0F1D),
    outline = Color(0xFF8E90A0),
    outlineVariant = Color(0xFF434655),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)
