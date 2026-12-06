package com.example.ui

import android.Manifest
import android.content.Intent
import android.widget.Toast
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.GemiWhaleEmblem
import com.example.auth.signOutSecurely
import com.example.diagnostics.CrashReporter
import com.example.i18n.AppI18n
import com.example.data.FirebaseAvailability
import com.example.data.FirebaseRuntimeConfig
import com.example.i18n.UiStrings
import com.example.permissions.PermissionInspector
import com.example.ui.components.CommandOutputLogCard
import com.example.ui.components.FileApprovalCard
import com.example.ui.components.MarkdownText
import com.example.ui.components.TerminalConsoleDialog
import com.example.ui.components.ThinkingPanel
import com.example.ui.components.WebPreviewDialog
import com.example.ui.components.WorkspaceFilesDialog
import com.example.ui.drawer.GemiDrawerContent
import com.example.ui.theme.LocalGemiColors
import com.example.ui.theme.StatusRed
import com.example.viewmodel.ChatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
  val colors = LocalGemiColors.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val drawerState = rememberDrawerState(DrawerValue.Closed)

  val prefs by viewModel.preferences.collectAsStateWithLifecycle()
  val strings = remember(prefs.languageCode) { AppI18n.forCode(prefs.languageCode) }

  val projects by viewModel.projects.collectAsStateWithLifecycle()
  val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
  val sessions by viewModel.sessions.collectAsStateWithLifecycle()
  val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
  val messages by viewModel.messages.collectAsStateWithLifecycle()
  val composerText by viewModel.composerText.collectAsStateWithLifecycle()
  val thinkEnabled by viewModel.thinkEnabled.collectAsStateWithLifecycle()
  val searchEnabled by viewModel.searchEnabled.collectAsStateWithLifecycle()
  val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
  val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
  val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
  val permSnapshot by viewModel.permissionSnapshot.collectAsStateWithLifecycle()
  val bridgeDiagnostics by viewModel.bridgeDiagnostics.collectAsStateWithLifecycle()
  val toolchains by viewModel.toolchains.collectAsStateWithLifecycle()
  val localFiles by viewModel.localFiles.collectAsStateWithLifecycle()
  val runningJobId by viewModel.runningJobId.collectAsStateWithLifecycle()
  val activeTerminalSession by viewModel.activeTerminalSession.collectAsStateWithLifecycle()
  val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
  val thinkingTrace by viewModel.thinkingTrace.collectAsStateWithLifecycle()

  val lifecycleOwner = LocalLifecycleOwner.current
  androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissionsAndBridges()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  var showAttachSheet by remember { mutableStateOf(false) }
  var previewWebPath by remember { mutableStateOf<String?>(null) }
  var showWorkspaceDialog by remember { mutableStateOf(false) }
  val setupLogs = remember { mutableStateListOf<String>() }

  // Camera capture URI for report photos
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val uri = pendingCameraUri
      if (success && uri != null) {
        decodeBitmapFromUri(context, uri)?.let { bmp ->
          viewModel.attachImage(bmp, "Camera Report")
        }
      }
    }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.refreshPermissionsAndBridges()
      if (granted) {
        val dir = File(context.cacheDir, "camera_reports").apply { mkdirs() }
        val file = File(dir, "report_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
      }
    }

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      viewModel.refreshPermissionsAndBridges()
      if (granted) viewModel.startVoiceCapture()
    }

  val genericPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      viewModel.refreshPermissionsAndBridges()
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        decodeBitmapFromUri(context, uri)?.let { bmp ->
          viewModel.attachImage(bmp, "Image")
        }
      }
    }

  val firebaseConfigLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val text =
          runCatching {
              context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            .getOrNull()
        val ok = text != null && FirebaseRuntimeConfig.save(context, text)
        Toast.makeText(
            context,
            if (ok) {
              context.getString(android.R.string.ok) + " · " +
                (if (prefs.languageCode == "es") "reinicia la app para entrar en la nube"
                else "restart the app to enter the cloud")
            } else {
              if (prefs.languageCode == "es") {
                "Ese archivo no es un google-services.json de este paquete"
              } else {
                "That file is not a google-services.json for this package"
              }
            },
            Toast.LENGTH_LONG,
          )
          .show()
        if (ok) {
          runCatching {
            val restart =
              Intent(context, com.example.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
              }
            context.startActivity(restart)
          }
        }
      }
    }

  val safTreeLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
        } catch (_: Exception) {
        }
        viewModel.setExternalTreeUri(uri.toString())
        viewModel.refreshPermissionsAndBridges()
      }
    }

  val listState = rememberLazyListState()
  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val currentUser = FirebaseAvailability.currentUserOrNull()
  val credentialManager = remember { CredentialManager.create(context) }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      GemiDrawerContent(
        strings = strings,
        prefs = prefs,
        userDisplayName = currentUser?.displayName.orEmpty(),
        userEmail = currentUser?.email.orEmpty(),
        projects = projects,
        activeProject = activeProject,
        sessions = sessions,
        activeSessionId = activeSessionId,
        permSnapshot = permSnapshot,
        bridgeDiagnostics = bridgeDiagnostics,
        toolchains = toolchains,
        onSelectProject = {
          viewModel.selectProject(it)
          scope.launch { drawerState.close() }
        },
        onCreateProject = { name, stack, bridge, folderUri -> viewModel.createProject(name, stack, bridge, folderUri) },
        onDeleteProject = { viewModel.deleteProject(it) },
        onSelectSession = {
          viewModel.selectSession(it)
          scope.launch { drawerState.close() }
        },
        onToggleDarkMode = { viewModel.setDarkMode(it) },
        onToggleGlassEffect = { viewModel.setGlassEffectEnabled(it) },
        onSelectAiModel = { viewModel.selectAiModel(it) },
        onSelectLanguage = { viewModel.setLanguage(it) },
        onSaveGitHub = { token, repo -> viewModel.saveGitHubSettings(token, repo) },
        onSaveAiProvider = { provider, model, key, base ->
          viewModel.saveAiProvider(provider, model, key, base)
        },
        onImportFirebaseConfig = { firebaseConfigLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        onRequestNotifications = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            genericPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        },
        onRequestStorage = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            safTreeLauncher.launch(null)
          } else {
            genericPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
          }
        },
        onRequestAllFilesExternal = {
          context.startActivity(PermissionInspector.buildAllFilesAccessIntent(context))
        },
        onRequestCamera = {
          genericPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        onRequestBackgroundUnrestricted = {
          context.startActivity(PermissionInspector.buildIgnoreBatteryOptimizationIntent(context))
        },
        onInspectSystemConfig = {
          val report = viewModel.workspaceManager.readSystemConfigReport()
          setupLogs.clear()
          setupLogs.addAll(report.lines())
          showWorkspaceDialog = true
        },
        onRequestTermux = {
          genericPermissionLauncher.launch(PermissionInspector.TERMUX_RUN_PERMISSION)
        },
        onRequestShizuku = {
          try {
            if (Shizuku.pingBinder()) Shizuku.requestPermission(0)
          } catch (_: Throwable) {
          }
          viewModel.refreshPermissionsAndBridges()
        },
        onRefreshDiagnostics = { viewModel.refreshPermissionsAndBridges() },
        onRunSetupScript = {
          viewModel.runSetupScript()
        },
        onInspectWorkspace = { showWorkspaceDialog = true },
        onSignOut = {
          scope.launch { drawerState.close() }
          signOutSecurely(credentialManager = credentialManager, scope = scope)
        },
      )
    },
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .background(colors.background)
          .statusBarsPadding()
          .imePadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Bar (56dp height, 16dp horizontal padding)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 680.dp)
            .height(56.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { scope.launch { drawerState.open() } },
          modifier = Modifier.size(48.dp).testTag("sidebar_menu_btn"),
        ) {
          AsymmetricMenuIcon(tint = colors.iconTint, modifier = Modifier.size(22.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { viewModel.toggleMute() },
            modifier = Modifier.size(48.dp).testTag("mute_toggle_btn"),
          ) {
            Icon(
              imageVector =
                if (prefs.ttsMuted) Icons.AutoMirrored.Outlined.VolumeOff
                else Icons.AutoMirrored.Outlined.VolumeUp,
              contentDescription = "Mute toggle",
              tint = colors.iconTint,
            )
          }
          IconButton(
            onClick = { viewModel.startNewChat() },
            modifier = Modifier.size(48.dp).testTag("new_chat_btn"),
          ) {
            NewChatBubblePlusIcon(tint = colors.iconTint, modifier = Modifier.size(22.dp))
          }
        }
      }

      // Optional error banner only when a real error occurs
      if (!errorBanner.isNullOrBlank()) {
        Surface(
          color = StatusRed.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f)),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .widthIn(max = 640.dp)
              .padding(horizontal = 16.dp, vertical = 4.dp)
              .clickable { viewModel.dismissError() },
        ) {
          Text(
            text = errorBanner.orEmpty(),
            color = StatusRed,
            fontSize = 12.sp,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      // Center Area: Empty State vs Active Thread
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (messages.isEmpty()) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 28.dp),
          ) {
            GemiWhaleEmblem(
              tint = colors.brandBlue,
              modifier = Modifier.size(38.dp).testTag("brand_emblem"),
            )
            Spacer(Modifier.height(14.dp))
            Text(
              text = strings.timeGreeting(),
              color = colors.textPrimary,
              fontSize = 21.sp,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("greeting_heading"),
            )
          }
        } else {
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            if (isGenerating && thinkEnabled) {
              item(key = "thinking_panel") {
                ThinkingPanel(
                  trace = thinkingTrace,
                  isSpanish = strings.languageCode == "es",
                  modifier = Modifier.padding(horizontal = 4.dp),
                )
              }
            }
            items(messages, key = { it.id }) { msg ->
              val isUser = msg.role == "user"
              Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
              ) {
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = if (isUser) colors.userBubbleBg else Color.Transparent,
                  modifier = Modifier.widthIn(max = 560.dp),
                ) {
                  Column(modifier = Modifier.padding(horizontal = if (isUser) 14.dp else 4.dp, vertical = 8.dp)) {
                    if (!msg.attachmentSummary.isNullOrBlank()) {
                      Text(
                        text = "[${msg.attachmentSummary}]",
                        color = colors.brandBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                      )
                      Spacer(Modifier.height(4.dp))
                    }
                    MarkdownText(
                      text =
                        if (msg.displayText.isBlank() && msg.isStreaming) "..."
                        else msg.displayText,
                      color = colors.textPrimary,
                      fontSize = 15.sp,
                      lineHeight = 22.sp,
                    )
                  }
                }

                msg.proposals.forEach { prop ->
                  FileApprovalCard(
                    proposal = prop,
                    strings = strings,
                    onApprove = { viewModel.approveProposal(msg.id, prop) },
                    onReject = { viewModel.rejectProposal(prop) },
                    onPreviewWeb = { path -> previewWebPath = path },
                    onOpenFile = { path, mime ->
                      try {
                        context.startActivity(viewModel.workspaceManager.getViewIntent(path, mime))
                      } catch (_: Exception) {
                        context.startActivity(
                          Intent.createChooser(
                            viewModel.workspaceManager.getShareIntent(path, mime),
                            strings.shareFileAction,
                          )
                        )
                      }
                    },
                    onShareFile = { path, mime ->
                      context.startActivity(
                        Intent.createChooser(
                          viewModel.workspaceManager.getShareIntent(path, mime),
                          strings.shareFileAction,
                        )
                      )
                    },
                  )
                }

                if (msg.commandLogs.isNotEmpty()) {
                  CommandOutputLogCard(
                    logs = msg.commandLogs,
                    isRunning = runningJobId != null,
                    strings = strings,
                    onCancel = { viewModel.cancelRunningCommand() },
                  )
                }
              }
            }
          }
        }
      }

      // Bottom Composer (Strictly matching JSON specification)
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 680.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = colors.composerBg,
          border =
            BorderStroke(
              1.dp,
              if (isRecordingVoice) colors.brandBlue else colors.composerBorder,
            ),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)) {
            if (pendingAttachment != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp),
              ) {
                Image(
                  bitmap = pendingAttachment!!.bitmap.asImageBitmap(),
                  contentDescription = pendingAttachment!!.label,
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = pendingAttachment!!.label,
                  color = colors.textPrimary,
                  fontSize = 12.sp,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.clearAttachment() }) {
                  Icon(Icons.Outlined.Close, contentDescription = "Remove attachment", tint = colors.mutedPlaceholder)
                }
              }
            }

            // Input Field + Press-and-Hold Voice Trigger
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 44.dp, max = 140.dp)
                  .padding(bottom = 12.dp)
                  .pointerInput(permSnapshot.audioRecordGranted) {
                    detectTapGestures(
                      onLongPress = {
                        if (permSnapshot.audioRecordGranted) {
                          viewModel.startVoiceCapture()
                        } else {
                          audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                      },
                      onPress = {
                        tryAwaitRelease()
                        if (isRecordingVoice) viewModel.stopVoiceCapture()
                      },
                    )
                  }
                  .testTag("composer_input_box"),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (composerText.isEmpty()) {
                Text(
                  text = if (isRecordingVoice) strings.recordingHint else strings.inputPlaceholder,
                  color = if (isRecordingVoice) colors.brandBlue else colors.mutedPlaceholder,
                  fontSize = 15.sp,
                )
              }
              BasicTextField(
                value = composerText,
                onValueChange = { viewModel.updateComposerText(it) },
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 15.sp),
                cursorBrush = SolidColor(colors.brandBlue),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { viewModel.sendMessage() }),
                modifier = Modifier.fillMaxWidth().testTag("composer_text_field"),
              )
            }

            // Bottom Toolbar inside Composer
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComposerModeChip(
                  label = strings.thinkLabel,
                  icon = Icons.Outlined.Hub,
                  selected = thinkEnabled,
                  onClick = { viewModel.toggleThinkMode() },
                  modifier = Modifier.testTag("think_mode_chip"),
                )
                ComposerModeChip(
                  label = strings.searchLabel,
                  icon = Icons.Outlined.Public,
                  selected = searchEnabled,
                  onClick = { viewModel.toggleSearchMode() },
                  modifier = Modifier.testTag("search_mode_chip"),
                )
              }

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .size(34.dp)
                      .clip(CircleShape)
                      .border(1.dp, colors.iconTint.copy(alpha = 0.35f), CircleShape)
                      .clickable { showAttachSheet = true }
                      .testTag("attach_btn"),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    Icons.Outlined.Add,
                    contentDescription = "Attach",
                    tint = colors.iconTint,
                    modifier = Modifier.size(18.dp),
                  )
                }

                val hasPayload = composerText.isNotBlank() || pendingAttachment != null
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .size(34.dp)
                      .clip(CircleShape)
                      .background(if (hasPayload) colors.brandBlue else Color.Transparent)
                      .border(
                        1.dp,
                        if (hasPayload) colors.brandBlue else colors.iconTint.copy(alpha = 0.35f),
                        CircleShape,
                      )
                      .clickable {
                        if (hasPayload && !isGenerating) {
                          viewModel.sendMessage()
                        } else if (isRecordingVoice) {
                          viewModel.stopVoiceCapture()
                        } else if (permSnapshot.audioRecordGranted) {
                          viewModel.startVoiceCapture()
                        } else {
                          audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                      }
                      .testTag("voice_wave_btn"),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector =
                      if (hasPayload) Icons.AutoMirrored.Outlined.Send
                      else Icons.Outlined.GraphicEq,
                    contentDescription = if (hasPayload) "Send" else "Voice mode",
                    tint = if (hasPayload) Color.White else colors.iconTint,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        // Subtle home indicator pill matching spec
        Box(
          modifier =
            Modifier.padding(bottom = 6.dp)
              .width(38.dp)
              .height(4.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(colors.homeIndicator)
        )
      }
    }
  }

  if (showAttachSheet) {
    ModalBottomSheet(
      onDismissRequest = { showAttachSheet = false },
      containerColor = colors.drawerBackground,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AttachOptionRow(Icons.Outlined.Image, strings.attachPhotoPicker) {
          showAttachSheet = false
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        }
        AttachOptionRow(Icons.Outlined.CameraAlt, strings.attachCameraReport) {
          showAttachSheet = false
          if (permSnapshot.cameraGranted) {
            val dir = File(context.cacheDir, "camera_reports").apply { mkdirs() }
            val file = File(dir, "report_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
          } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
          }
        }
        AttachOptionRow(Icons.Outlined.FolderOpen, strings.attachWorkspaceFile) {
          showAttachSheet = false
          showWorkspaceDialog = true
        }
        Spacer(Modifier.height(12.dp))
      }
    }
  }

  if (previewWebPath != null) {
    WebPreviewDialog(
      entryHtmlPath = previewWebPath!!,
      strings = strings,
      onDismiss = { previewWebPath = null },
    )
  }

  if (showWorkspaceDialog && activeProject != null) {
    WorkspaceFilesDialog(
      projectName = activeProject!!.name,
      files = localFiles,
      setupLogs = setupLogs,
      strings = strings,
      onReadFile = { rel ->
        viewModel.workspaceManager.readFileSnippet(activeProject!!.workspaceDirName, rel, maxChars = 12000)
      },
      onPreviewWeb = { path -> previewWebPath = path },
      onShareFile = { path, mime ->
        context.startActivity(
          Intent.createChooser(viewModel.workspaceManager.getShareIntent(path, mime), strings.shareFileAction)
        )
      },
      onDeleteFileConfirmed = { rel ->
        viewModel.workspaceManager.deleteFile(activeProject!!.workspaceDirName, rel)
        viewModel.refreshPermissionsAndBridges()
      },
      onDismiss = { showWorkspaceDialog = false },
    )
  }

  if (activeTerminalSession != null) {
    TerminalConsoleDialog(
      session = activeTerminalSession!!,
      strings = strings,
      onCancel = { viewModel.cancelActiveTerminal() },
      onDismiss = { viewModel.closeTerminal() },
    )
  }

  // If the previous run crashed, explain it instead of silently disappearing again.
  var crashReport by remember { mutableStateOf(CrashReporter.lastCrash(context)) }
  val clipboard = LocalClipboardManager.current
  crashReport?.let { report ->
    AlertDialog(
      onDismissRequest = {
        CrashReporter.clear(context)
        crashReport = null
      },
      title = { Text(strings.crashTitle) },
      text = {
        Column(
          modifier =
            Modifier.heightIn(max = 320.dp)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
        ) {
          Text(
            text = report,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { clipboard.setText(AnnotatedString(report)) }) {
          Text(strings.crashCopyAction)
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            CrashReporter.clear(context)
            crashReport = null
          }
        ) {
          Text(strings.crashDismissAction)
        }
      },
    )
  }
}

@Composable
private fun ComposerModeChip(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalGemiColors.current
  Surface(
    shape = RoundedCornerShape(9999.dp),
    color = if (selected) colors.activeChipBg else colors.inactiveChipBg,
    border = BorderStroke(1.dp, if (selected) colors.activeChipBorder else colors.inactiveChipBorder),
    modifier = modifier.minimumInteractiveComponentSize().height(34.dp).clickable(onClick = onClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) colors.activeChipText else colors.inactiveChipText,
        modifier = Modifier.size(15.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = label,
        color = if (selected) colors.activeChipText else colors.inactiveChipText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}

@Composable
private fun AttachOptionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  val colors = LocalGemiColors.current
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(20.dp))
    Spacer(Modifier.width(12.dp))
    Text(label, color = colors.textPrimary, fontSize = 14.sp)
  }
}

@Composable
private fun AsymmetricMenuIcon(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val stroke = Stroke(width = size.height * 0.10f, cap = StrokeCap.Round)
    drawLine(
      color = tint,
      start = Offset(size.width * 0.14f, size.height * 0.28f),
      end = Offset(size.width * 0.86f, size.height * 0.28f),
      strokeWidth = stroke.width,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(size.width * 0.14f, size.height * 0.52f),
      end = Offset(size.width * 0.62f, size.height * 0.52f),
      strokeWidth = stroke.width,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(size.width * 0.14f, size.height * 0.76f),
      end = Offset(size.width * 0.76f, size.height * 0.76f),
      strokeWidth = stroke.width,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
private fun NewChatBubblePlusIcon(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val strokeW = w * 0.085f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.12f, h * 0.14f),
      size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.66f),
      cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.20f, w * 0.20f),
      style = Stroke(width = strokeW),
    )
    drawLine(
      color = tint,
      start = Offset(w * 0.50f, h * 0.34f),
      end = Offset(w * 0.50f, h * 0.60f),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(w * 0.37f, h * 0.47f),
      end = Offset(w * 0.63f, h * 0.47f),
      strokeWidth = strokeW,
      cap = StrokeCap.Round,
    )
  }
}

private fun decodeBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
  return try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val source = ImageDecoder.createSource(context.contentResolver, uri)
      ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
        decoder.isMutableRequired = true
      }
    } else {
      @Suppress("DEPRECATION")
      MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
  } catch (_: Exception) {
    null
  }
}
