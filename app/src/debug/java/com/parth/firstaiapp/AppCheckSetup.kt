package com.parth.firstaiapp

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds: the debug provider. It prints a debug token to Logcat, which has to be registered in
 * the Firebase console (App Check > Manage debug tokens) once per device or emulator.
 * This file is only compiled into debug builds, the only ones that include the debug library.
 */
fun installAppCheck() {
    Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
}
