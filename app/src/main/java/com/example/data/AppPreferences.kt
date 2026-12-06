package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gemiPrefsDataStore by preferencesDataStore(name = "gemi_s3_prefs")

data class UserPreferences(
  val darkMode: Boolean = true,
  val languageCode: String = "en",
  val ttsMuted: Boolean = true,
  val externalWorkspaceTreeUri: String? = null,
  val glassEffectEnabled: Boolean = true,
  val selectedAiModel: String = "gemini-4-hydrogen",
)

class AppPreferencesRepository(context: Context) {
  private val dataStore = context.applicationContext.gemiPrefsDataStore

  private object Keys {
    val DARK_MODE = booleanPreferencesKey("dark_mode")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val TTS_MUTED = booleanPreferencesKey("tts_muted")
    val EXTERNAL_TREE_URI = stringPreferencesKey("external_tree_uri")
    val GLASS_EFFECT = booleanPreferencesKey("glass_effect_enabled")
    val SELECTED_AI_MODEL = stringPreferencesKey("selected_ai_model")
  }

  val preferences: Flow<UserPreferences> =
    dataStore.data.map { prefs ->
      UserPreferences(
        darkMode = prefs[Keys.DARK_MODE] ?: true,
        languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
        ttsMuted = prefs[Keys.TTS_MUTED] ?: true,
        externalWorkspaceTreeUri = prefs[Keys.EXTERNAL_TREE_URI],
        glassEffectEnabled = prefs[Keys.GLASS_EFFECT] ?: true,
        selectedAiModel = prefs[Keys.SELECTED_AI_MODEL] ?: "gemini-4-hydrogen",
      )
    }

  suspend fun setDarkMode(enabled: Boolean) {
    dataStore.edit { it[Keys.DARK_MODE] = enabled }
  }

  suspend fun setLanguageCode(code: String) {
    val normalized = if (code == "es") "es" else "en"
    dataStore.edit { it[Keys.LANGUAGE_CODE] = normalized }
  }

  suspend fun setTtsMuted(muted: Boolean) {
    dataStore.edit { it[Keys.TTS_MUTED] = muted }
  }

  suspend fun setGlassEffectEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.GLASS_EFFECT] = enabled }
  }

  suspend fun setSelectedAiModel(model: String) {
    dataStore.edit { it[Keys.SELECTED_AI_MODEL] = model }
  }

  suspend fun setExternalWorkspaceTreeUri(uri: String?) {
    dataStore.edit { prefs ->
      if (uri.isNullOrBlank()) prefs.remove(Keys.EXTERNAL_TREE_URI)
      else prefs[Keys.EXTERNAL_TREE_URI] = uri
    }
  }
}
