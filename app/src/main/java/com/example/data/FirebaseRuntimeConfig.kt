package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.io.File
import org.json.JSONObject

private const val TAG = "FirebaseRuntimeConfig"

/**
 * Lets the app pick up a `google-services.json` at runtime instead of needing a rebuild.
 *
 * Release APKs built without the file had no default FirebaseApp, so every auth call failed with
 * `Default FirebaseApp is not initialized`. The user can now import the file from Settings, the
 * options are stored next to the app's private data, and they are applied on the next launch
 * before any Firebase API is touched.
 */
object FirebaseRuntimeConfig {
  private const val FILE_NAME = "firebase-config.json"

  private fun file(context: Context) = File(context.applicationContext.filesDir, FILE_NAME)

  /** Reads the standard google-services.json and turns it into FirebaseOptions. */
  fun parse(jsonText: String, expectedPackage: String?): FirebaseOptions? = runCatching {
      val root = JSONObject(jsonText)
      val projectInfo = root.optJSONObject("project_info")
      val clients = root.optJSONArray("client")
      if (projectInfo == null || clients == null || clients.length() == 0) return null

      val client =
        (0 until clients.length())
          .mapNotNull { clients.optJSONObject(it) }
          .firstOrNull { candidate ->
            val pkg = candidate.optJSONObject("client_info")?.optJSONObject("android_client_info")
              ?.optString("package_name")
            expectedPackage == null || pkg == expectedPackage
          } ?: return null

      val appId = client.optJSONObject("client_info")?.optString("mobilesdk_app_id").orEmpty()
      val apiKey =
        client.optJSONArray("api_key")?.optJSONObject(0)?.optString("current_key").orEmpty()
      val projectId = projectInfo.optString("project_id").orEmpty()
      if (appId.isBlank() || apiKey.isBlank() || projectId.isBlank()) return null

      FirebaseOptions.Builder()
        .setApplicationId(appId)
        .setApiKey(apiKey)
        .setProjectId(projectId)
        .apply {
          projectInfo.optString("project_number").takeIf { it.isNotBlank() }?.let(::setGcmSenderId)
          projectInfo.optString("storage_bucket").takeIf { it.isNotBlank() }?.let(::setStorageBucket)
        }
        .build()
    }
    .onFailure { Log.w(TAG, "json inválido", it) }
    .getOrNull()

  /** Validates and stores the file. Returns false when it does not belong to this package. */
  fun save(context: Context, jsonText: String): Boolean {
    val options = parse(jsonText, context.packageName) ?: return false
    return runCatching {
        file(context).writeText(jsonText)
        if (FirebaseApp.getApps(context).isEmpty()) {
          FirebaseApp.initializeApp(context, options)
        }
        true
      }
      .getOrElse {
        Log.w(TAG, "no se pudo guardar la configuración", it)
        false
      }
  }

  fun hasStoredConfig(context: Context): Boolean = file(context).exists()

  /** Called from the very first line of the activity, before App Check or any ViewModel. */
  fun applyStored(context: Context) {
    if (FirebaseApp.getApps(context).isNotEmpty()) return
    val stored = file(context)
    if (!stored.exists()) return
    runCatching {
        val options = parse(stored.readText(), context.packageName)
        if (options != null) FirebaseApp.initializeApp(context, options)
      }
      .onFailure { Log.w(TAG, "no se pudo inicializar Firebase desde el archivo guardado", it) }
  }

  fun clear(context: Context) {
    runCatching { file(context).delete() }
  }
}
