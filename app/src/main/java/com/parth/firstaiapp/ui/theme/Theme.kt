package com.parth.firstaiapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Composable
fun FirstAIAppTheme(
    // Follows the phone's dark mode setting unless a caller (such as a preview) overrides it.
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        // No dynamic (wallpaper) colours: the palette is fixed so the app matches the design.
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
