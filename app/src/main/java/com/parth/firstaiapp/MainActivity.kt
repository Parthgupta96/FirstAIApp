package com.parth.firstaiapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.parth.firstaiapp.interview.InterviewScreen
import com.parth.firstaiapp.quiz.QuizScreen
import com.parth.firstaiapp.ui.theme.FirstAIAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FirstAIAppTheme {
                AppContent()
            }
        }
    }
}

/** The app's screens. rememberSaveable can store an enum, so the open screen survives rotation. */
private enum class Screen(val titleRes: Int) {
    CHAT(R.string.app_name),
    SAMPLING(R.string.sampling_playground),
    ROAST(R.string.roast_my_code),
    INTERVIEW(R.string.mock_interviewer),
    QUIZ(R.string.ai_crorepati)
}

// TopAppBar is still marked experimental in Material 3, so using it needs this opt-in.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent() {
    // ponytail: an enum is enough for a few screens with no arguments; use Navigation 3 when
    // screens need a back stack or arguments.
    var screen by rememberSaveable { mutableStateOf(Screen.CHAT) }
    // Remembers each screen's rememberSaveable values while another one is showing.
    val stateHolder = rememberSaveableStateHolder()

    // Only intercepts Back away from chat; on the chat screen Back leaves the app as usual.
    BackHandler(enabled = screen != Screen.CHAT) { screen = Screen.CHAT }

    Scaffold(
        // Lets UI Automator (and scripts/smoke-test.sh) see each testTag as a resource-id.
        modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(screen.titleRes)) },
                navigationIcon = {
                    if (screen != Screen.CHAT) {
                        IconButton(onClick = { screen = Screen.CHAT }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_back),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                },
                actions = {
                    if (screen == Screen.CHAT) {
                        TextButton(onClick = { screen = Screen.SAMPLING }) {
                            Text(stringResource(R.string.open_sampling))
                        }
                        TextButton(onClick = { screen = Screen.ROAST }, modifier = Modifier.testTag(TestTags.NAV_ROAST)) {
                            Text(stringResource(R.string.open_roast))
                        }
                        TextButton(
                            onClick = { screen = Screen.INTERVIEW },
                            modifier = Modifier.testTag(TestTags.NAV_INTERVIEW)
                        ) {
                            Text(stringResource(R.string.open_interview))
                        }
                        TextButton(onClick = { screen = Screen.QUIZ }, modifier = Modifier.testTag(TestTags.NAV_QUIZ)) {
                            Text(stringResource(R.string.open_quiz))
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val screenModifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding()
        stateHolder.SaveableStateProvider(screen.name) {
            when (screen) {
                Screen.CHAT -> ChatScreen(screenModifier)
                Screen.SAMPLING -> SamplingScreen(screenModifier)
                Screen.ROAST -> RoastScreen(screenModifier)
                Screen.INTERVIEW -> InterviewScreen(screenModifier)
                Screen.QUIZ -> QuizScreen(screenModifier)
            }
        }
    }
}
