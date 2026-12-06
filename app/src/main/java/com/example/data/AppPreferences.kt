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
  val githubToken: String? = null,
  val githubDefaultRepo: String? = null,
  val aiProviderId: String = "gemini",
  val aiApiKey: String? = null,
  val aiModelOverride: String? = null,
  val aiBaseUrlOverride: String? = null,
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
    val GITHUB_TOKEN = stringPreferencesKey("github_token")
    val GITHUB_DEFAULT_REPO = stringPreferencesKey("github_default_repo")
    val AI_PROVIDER = stringPreferencesKey("ai_provider")
    val AI_API_KEY = stringPreferencesKey("ai_api_key_enc")
    val AI_MODEL_OVERRIDE = stringPreferencesKey("ai_model_override")
    val AI_BASE_URL = stringPreferencesKey("ai_base_url")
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
        githubToken = prefs[Keys.GITHUB_TOKEN],
        githubDefaultRepo = prefs[Keys.GITHUB_DEFAULT_REPO],
        aiProviderId = prefs[Keys.AI_PROVIDER] ?: "gemini",
        aiApiKey = SecureStore.decrypt(prefs[Keys.AI_API_KEY]),
        aiModelOverride = prefs[Keys.AI_MODEL_OVERRIDE],
        aiBaseUrlOverride = prefs[Keys.AI_BASE_URL],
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

  suspend fun setGitHubToken(token: String?) {
    dataStore.edit { prefs ->
      val clean = token?.trim().orEmpty()
      if (clean.isEmpty()) prefs.remove(Keys.GITHUB_TOKEN) else prefs[Keys.GITHUB_TOKEN] = clean
    }
  }

  suspend fun setGitHubDefaultRepo(repo: String?) {
    dataStore.edit { prefs ->
      val clean = repo?.trim().orEmpty()
      if (clean.isEmpty()) prefs.remove(Keys.GITHUB_DEFAULT_REPO)
      else prefs[Keys.GITHUB_DEFAULT_REPO] = clean
    }
  }

  suspend fun setAiProvider(providerId: String, model: String?, apiKey: String?, baseUrl: String?) {
    dataStore.edit { prefs ->
      prefs[Keys.AI_PROVIDER] = providerId
      val cleanModel = model?.trim().orEmpty()
      if (cleanModel.isEmpty()) prefs.remove(Keys.AI_MODEL_OVERRIDE)
      else prefs[Keys.AI_MODEL_OVERRIDE] = cleanModel
      val cleanBase = baseUrl?.trim().orEmpty()
      if (cleanBase.isEmpty()) prefs.remove(Keys.AI_BASE_URL) else prefs[Keys.AI_BASE_URL] = cleanBase
      val cleanKey = apiKey?.trim().orEmpty()
      if (cleanKey.isEmpty()) {
        prefs.remove(Keys.AI_API_KEY)
      } else {
        // Never persist a provider key in clear text: Keystore encryption, or drop it entirely.
        val sealed = SecureStore.encrypt(cleanKey)
        if (sealed == null) prefs.remove(Keys.AI_API_KEY) else prefs[Keys.AI_API_KEY] = sealed
      }
    }
  }

  suspend fun setExternalWorkspaceTreeUri(uri: String?) {
    dataStore.edit { prefs ->
      if (uri.isNullOrBlank()) prefs.remove(Keys.EXTERNAL_TREE_URI)
      else prefs[Keys.EXTERNAL_TREE_URI] = uri
    }
  }
}
