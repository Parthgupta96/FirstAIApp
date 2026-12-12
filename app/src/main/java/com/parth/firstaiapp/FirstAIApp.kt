package com.parth.firstaiapp

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.initialize

/**
 * Runs once when the app process starts, before any screen. Registered in AndroidManifest.xml with
 * android:name. Setting up Firebase here, not in MainActivity, means App Check is ready before the
 * first model call, whatever starts the app.
 */
class FirstAIApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(context = this)
        // Comes from src/debug or src/release, depending on the build type.
        installAppCheck()
    }
}
