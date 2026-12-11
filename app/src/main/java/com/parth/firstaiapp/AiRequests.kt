package com.parth.firstaiapp

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.ai.type.GenerateContentResponse
import kotlinx.coroutines.flow.Flow

/**
 * True if the phone has a network that can reach the internet. Checked before each request so an
 * offline phone gets the message at once instead of waiting for retries and the 30-second timeout.
 * Needs the ACCESS_NETWORK_STATE permission (granted at install, no prompt).
 */
fun Context.isOnline(): Boolean {
    val connectivity = getSystemService(ConnectivityManager::class.java) ?: return true
    val network = connectivity.activeNetwork ?: return false
    return connectivity.getNetworkCapabilities(network)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

/** The same text a network failure gets from toAiError(), so both cases read the same. */
val offlineMessage: String get() = java.io.IOException().toAiError().message

/**
 * Collects a stream, retrying with [withRetry] only while no text has arrived. Once text is on
 * screen, a retry would start the reply again and repeat it, so a later failure is thrown as it is.
 */
suspend fun collectWithRetry(stream: () -> Flow<GenerateContentResponse>, onText: (String) -> Unit) {
    var started = false
    try {
        withRetry {
            try {
                stream().collect { chunk ->
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) {
                        started = true
                        onText(text)
                    }
                }
            } catch (e: Throwable) {
                // toAiError() sees an unknown type with no cause, calls it Permanent, and withRetry
                // stops. The original error is unwrapped below.
                throw if (started) NoRetry(e) else e
            }
        }
    } catch (e: NoRetry) {
        throw e.original
    }
}

/** Carries a failure past withRetry without a retry. Not a `cause`, because toAiError() reads that. */
private class NoRetry(val original: Throwable) : Exception()
