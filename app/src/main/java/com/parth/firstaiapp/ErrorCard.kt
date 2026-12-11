package com.parth.firstaiapp

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The error message in a card, with a Retry button that repeats the last request.
 * Uses the theme's error colours, so it fits every screen's own theme.
 */
@Composable
fun ErrorCard(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        // liveRegion makes TalkBack read the message as soon as the card appears.
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.ERROR_CARD)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).testTag(TestTags.ERROR_MESSAGE)
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 48.dp).testTag(TestTags.ERROR_RETRY)
            ) {
                Text(stringResource(R.string.retry), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}
