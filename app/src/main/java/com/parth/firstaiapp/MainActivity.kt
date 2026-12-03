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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.initialize
import com.parth.firstaiapp.ui.theme.FirstAIAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        Firebase.initialize(context = this)
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        
        enableEdgeToEdge()
        setContent {
            FirstAIAppTheme {
                AppContent()
            }
        }
    }
}

// TopAppBar is still marked experimental in Material 3, so using it needs this opt-in.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent() {
    // ponytail: a boolean is enough for two screens; use Navigation 3 when there are more.
    var showSampling by rememberSaveable { mutableStateOf(false) }
    // Remembers each screen's rememberSaveable values while the other one is showing.
    val stateHolder = rememberSaveableStateHolder()

    // Only intercepts Back on the playground; on the chat screen Back leaves the app as usual.
    BackHandler(enabled = showSampling) { showSampling = false }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (showSampling) R.string.sampling_playground else R.string.app_name
                        )
                    )
                },
                navigationIcon = {
                    if (showSampling) {
                        IconButton(onClick = { showSampling = false }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_back),
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                },
                actions = {
                    if (!showSampling) {
                        TextButton(onClick = { showSampling = true }) {
                            Text(stringResource(R.string.open_sampling))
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
        stateHolder.SaveableStateProvider(if (showSampling) "sampling" else "chat") {
            if (showSampling) SamplingScreen(screenModifier) else ChatScreen(screenModifier)
        }
    }
}
