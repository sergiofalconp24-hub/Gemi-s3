package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiAiRepository
import com.example.ai.configureAppCheck
import com.example.auth.AuthScreen
import com.example.bridge.AndroidCommandRunner
import com.example.data.AppPreferencesRepository
import com.example.data.FirebaseAvailability
import com.example.data.FirebaseRuntimeConfig
import com.example.data.GemiProjectRepository
import com.example.data.LocalProjectRepository
import com.example.data.FirestoreProjectRepository
import com.example.data.UserPreferences
import com.example.diagnostics.CrashReporter
import com.example.i18n.AppI18n
import com.example.permissions.PermissionInspector
import com.example.ui.ChatScreen
import com.example.ui.theme.GemiS3Theme
import com.example.viewmodel.ChatViewModel
import com.example.voice.VoiceController
import com.example.workspace.WorkspaceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Apply a google-services.json imported from Settings before anything touches Firebase.
    FirebaseRuntimeConfig.applyStored(this)

    // Capture the last crash so the next launch can show what went wrong instead of dying silently.
    CrashReporter.install(this)

    // Configure Firebase App Check with launch intent before any UI or ViewModels
    configureAppCheck(this, intent)

    enableEdgeToEdge()
    setContent {
      AppNavigation()
    }
  }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation() {
  val context = LocalContext.current
  val prefsRepo = remember { AppPreferencesRepository(context) }
  val prefs by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
  val strings = remember(prefs.languageCode) { AppI18n.forCode(prefs.languageCode) }

  // A build without google-services.json has no default FirebaseApp: touching `Firebase.auth`
  // used to crash before the first frame. Everything below degrades to an offline workspace.
  val auth = remember { runCatching { Firebase.auth }.getOrNull() }
  val firebaseReady = auth != null && FirebaseAvailability.isConfigured(context)

  val currentUser by
    if (auth != null && firebaseReady) {
      auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    } else {
      remember { mutableStateOf<FirebaseUser?>(null) }
    }
  val user = currentUser

  GemiS3Theme(darkTheme = prefs.darkMode, glassEffect = prefs.glassEffectEnabled) {
    if (user == null && firebaseReady) {
      AuthScreen(
        strings = strings,
        onAuthSuccess = {},
      )
    } else {
      val uid = user?.uid ?: LocalProjectRepository.LOCAL_USER_ID
      key(uid) {
        val chatViewModel: ChatViewModel =
          viewModel(
            key = uid,
            factory =
              viewModelFactory {
                initializer {
                  val app = checkNotNull(this[APPLICATION_KEY])
                  val repository: GemiProjectRepository =
                    if (firebaseReady) {
                      val dbId = app.getString(R.string.firestore_database_id)
                      FirestoreProjectRepository(FirebaseFirestore.getInstance(dbId))
                    } else {
                      LocalProjectRepository(app)
                    }
                  val workspaceMgr = WorkspaceManager(app)
                  val runner = AndroidCommandRunner(app, workspaceMgr)
                  val voiceCtrl = VoiceController(app)
                  ChatViewModel(
                    currentUserId = uid,
                    projectRepo = repository,
                    aiRepo = GeminiAiRepository(),
                    prefsRepo = AppPreferencesRepository(app),
                    workspaceManager = workspaceMgr,
                    commandRunner = runner,
                    voiceController = voiceCtrl,
                    inspectPermissionsFn = { diag -> PermissionInspector.inspect(app, diag) },
                  )
                }
              },
          )
        ChatScreen(viewModel = chatViewModel)
      }
    }
  }
}
