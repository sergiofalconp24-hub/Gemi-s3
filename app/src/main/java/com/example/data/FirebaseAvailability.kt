package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

private const val TAG = "FirebaseAvailability"

/**
 * Answering one question everywhere: can this build talk to Firebase?
 *
 * A release APK built without `google-services.json` used to crash on the first `Firebase.auth`
 * access, which is why older versions closed instantly on launch. Every call site now asks here
 * first and falls back to local mode, so a missing config degrades the app instead of killing it.
 */
object FirebaseAvailability {
  @Volatile private var cached: Boolean? = null

  fun isConfigured(context: Context): Boolean {
    cached?.let { return it }
    val value =
      runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }
        .onFailure { Log.w(TAG, "no se pudo comprobar Firebase", it) }
        .getOrDefault(false)
    cached = value
    return value
  }

  /** Never throws, even when the SDK has no default app. */
  fun currentUserOrNull(): FirebaseUser? = runCatching { com.google.firebase.Firebase.auth.currentUser }.getOrNull()
}
