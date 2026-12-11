package com.parth.firstaiapp

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Release builds: Play Integrity. Google Play vouches that the request comes from this app,
 * installed from Play, on a real device, so a copied API key alone can't call the model.
 * Needs the app's SHA-256 signing fingerprint registered for Play Integrity in the Firebase console.
 */
fun installAppCheck() {
    Firebase.appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
}
