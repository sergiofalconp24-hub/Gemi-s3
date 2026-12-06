package com.example.ui.drawer

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.contracts.BridgeDiagnostics
import com.example.contracts.ToolchainStatus
import com.example.data.UserPreferences
import com.example.ai.AiProvider
import com.example.i18n.UiStrings
import com.example.model.ChatSession
import com.example.model.ExecutionBridge
import com.example.model.ProjectEntity
import com.example.model.ProjectStack
import com.example.permissions.PermissionStatusSnapshot
import com.example.ui.theme.LiquidBackdrop
import com.example.ui.theme.LocalGemiColors
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GemiDrawerContent(
  strings: UiStrings,
  prefs: UserPreferences,
  userDisplayName: String,
  userEmail: String,
  projects: List<ProjectEntity>,
  activeProject: ProjectEntity?,
  sessions: List<ChatSession>,
  activeSessionId: String?,
  permSnapshot: PermissionStatusSnapshot,
  bridgeDiagnostics: BridgeDiagnostics?,
  toolchains: List<ToolchainStatus>,
  onSelectProject: (String) -> Unit,
  onCreateProject: (String, ProjectStack, ExecutionBridge, String?) -> Unit,
  onDeleteProject: (String) -> Unit,
  onSelectSession: (String) -> Unit,
  onToggleDarkMode: (Boolean) -> Unit,
  onToggleGlassEffect: (Boolean) -> Unit,
  onSelectAiModel: (String) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onSaveGitHub: (String, String) -> Unit,
  onSaveAiProvider: (AiProvider, String, String, String) -> Unit,
  onImportFirebaseConfig: () -> Unit,
  onRequestNotifications: () -> Unit,
  onRequestStorage: () -> Unit,
  onRequestAllFilesExternal: () -> Unit,
  onRequestCamera: () -> Unit,
  onRequestBackgroundUnrestricted: () -> Unit,
  onInspectSystemConfig: () -> Unit,
  onRequestTermux: () -> Unit,
  onRequestShizuku: () -> Unit,
  onRefreshDiagnostics: () -> Unit,
  onRunSetupScript: () -> Unit,
  onInspectWorkspace: () -> Unit,
  onSignOut: () -> Unit,
) {
  val colors = LocalGemiColors.current
  val context = LocalContext.current
  var showCreateProjectDialog by remember { mutableStateOf(false) }
  var showPermissionsDialog by remember { mutableStateOf(false) }
  var showGitHubDialog by remember { mutableStateOf(false) }
  var configuringProvider by remember { mutableStateOf<AiProvider?>(null) }

  ModalDrawerSheet(
    drawerContainerColor = if (colors.isGlass) Color.Transparent else colors.drawerBackground,
    modifier = Modifier.widthIn(max = 340.dp).fillMaxHeight(),
  ) {
    Box(Modifier.fillMaxSize()) {
      if (colors.isGlass) {
        LiquidBackdrop(modifier = Modifier.fillMaxSize(), dark = prefs.darkMode)
      }
      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Account
        GlassCard {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .background(
                    Brush.linearGradient(listOf(colors.brandBlue, colors.brandBlue.copy(alpha = 0.55f))),
                    CircleShape,
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = initialsOf(userDisplayName.ifBlank { userEmail }),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  userDisplayName.ifBlank {
                    if (strings.languageCode == "es") "Modo local" else "Local mode"
                  },
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (userEmail.isBlank()) {
                Text(
                  text =
                    if (strings.languageCode == "es") "Sin cuenta · datos en este dispositivo"
                    else "No account · data on this device",
                  color = colors.mutedPlaceholder,
                  fontSize = 10.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (userEmail.isNotBlank()) {
                Text(
                  text = userEmail,
                  color = colors.mutedPlaceholder,
                  fontSize = 11.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = REPO_DISPLAY_URL,
                color = colors.brandBlue,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                  Modifier.clip(RoundedCornerShape(4.dp))
                    .clickable {
                      runCatching {
                        context.startActivity(
                          Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))
                        )
                      }
                    }
                    .padding(vertical = 1.dp),
              )
            }
            IconButton(
              onClick = onSignOut,
              modifier = Modifier.testTag("sign_out_button"),
            ) {
              Icon(
                Icons.AutoMirrored.Outlined.Logout,
                contentDescription = strings.drawerSignOut,
                tint = StatusRed,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          if (userDisplayName.isBlank() && userEmail.isBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                if (strings.languageCode == "es") {
                  "Este build no trae configuración de Firebase. Importa tu google-services.json para activar la cuenta y el historial en la nube."
                } else {
                  "This build ships without Firebase configuration. Import your google-services.json to enable the account and cloud history."
                },
              color = colors.mutedPlaceholder,
              fontSize = 10.sp,
              lineHeight = 13.sp,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
              onClick = onImportFirebaseConfig,
              modifier = Modifier.fillMaxWidth().testTag("import_firebase_button"),
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (strings.languageCode == "es") "Conectar Firebase" else "Connect Firebase",
                fontSize = 11.sp,
              )
            }
          }
        }

        // Projects
        GlassCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = strings.drawerProjects,
              color = colors.textPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            )
            IconButton(
              onClick = { showCreateProjectDialog = true },
              modifier = Modifier.size(32.dp).testTag("drawer_new_project_btn"),
            ) {
              Icon(Icons.Outlined.Add, contentDescription = strings.drawerNewProject, tint = colors.brandBlue, modifier = Modifier.size(18.dp))
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            projects.forEach { proj ->
              val isSelected = proj.id == activeProject?.id
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .background(
                      if (isSelected) colors.activeChipBg else Color.Transparent,
                      RoundedCornerShape(10.dp),
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectProject(proj.id) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = proj.name,
                    color = if (isSelected) colors.activeChipText else colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${proj.stack} • ${proj.preferredBridge}",
                    color = colors.mutedPlaceholder,
                    fontSize = 10.sp,
                    maxLines = 1,
                  )
                }
                if (projects.size > 1) {
                  IconButton(onClick = { onDeleteProject(proj.id) }, modifier = Modifier.size(28.dp)) {
                    Icon(
                      Icons.Outlined.DeleteOutline,
                      contentDescription = strings.deleteLabel,
                      tint = colors.mutedPlaceholder,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // History
        if (sessions.isNotEmpty()) {
          GlassCard {
            Text(
              text = strings.drawerHistory,
              color = colors.textPrimary,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              sessions.take(5).forEach { sess ->
                val selected = sess.id == activeSessionId
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .background(
                        if (selected) colors.activeChipBg else Color.Transparent,
                        RoundedCornerShape(8.dp),
                      )
                      .clip(RoundedCornerShape(8.dp))
                      .clickable { onSelectSession(sess.id) }
                      .padding(horizontal = 8.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = if (selected) colors.activeChipText else colors.mutedPlaceholder,
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = sess.title,
                    color = if (selected) colors.activeChipText else colors.textPrimary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }

        // Appearance
        GlassCard {
          Text(
            text = strings.drawerAppearance,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(Modifier.height(6.dp))
          SettingRow(
            icon = if (prefs.darkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
            title = if (prefs.darkMode) strings.drawerDarkMode else strings.drawerLightMode,
          ) {
            Switch(
              checked = prefs.darkMode,
              onCheckedChange = onToggleDarkMode,
              modifier = Modifier.testTag("theme_mode_switch"),
            )
          }
          SettingRow(
            icon = Icons.Outlined.AutoAwesome,
            title = strings.drawerGlassEffect,
            subtitle = if (strings.languageCode == "es") "Vidrio líquido con reflejos vivos" else "Liquid glass with live highlights",
            tint = colors.brandBlue,
          ) {
            Switch(
              checked = prefs.glassEffectEnabled,
              onCheckedChange = onToggleGlassEffect,
              modifier = Modifier.testTag("glass_effect_switch"),
            )
          }
          SettingRow(icon = Icons.Outlined.Language, title = strings.drawerLanguage) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              LanguageChip(label = "EN", selected = prefs.languageCode != "es", onClick = { onSelectLanguage("en") })
              LanguageChip(label = "ES", selected = prefs.languageCode == "es", onClick = { onSelectLanguage("es") })
            }
          }
        }

        // AI provider (multi-model, one of them free and keyless)
        GlassCard {
          val spanish = strings.languageCode == "es"
          val activeProvider = AiProvider.fromId(prefs.aiProviderId)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Outlined.Public, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(8.dp))
              Text(
                text = if (spanish) "Proveedor de IA" else "AI provider",
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
            if (activeProvider.free) {
              Surface(shape = RoundedCornerShape(999.dp), color = StatusGreen.copy(alpha = 0.16f)) {
                Text(
                  text = if (spanish) "SIN COSTE" else "NO COST",
                  color = StatusGreen,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            } else {
              Surface(shape = RoundedCornerShape(999.dp), color = colors.activeChipBg) {
                Text(
                  text = if (spanish) "TU CLAVE" else "YOUR KEY",
                  color = colors.mutedPlaceholder,
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(2.dp))
          Text(
            text =
              (if (spanish) activeProvider.hint else activeProvider.hint),
            color = colors.mutedPlaceholder,
            fontSize = 10.sp,
            lineHeight = 13.sp,
          )
          Spacer(Modifier.height(8.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AiProvider.picker().forEach { option ->
              val isActive = option.id == activeProvider.id
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isActive) colors.brandBlue.copy(alpha = 0.18f) else colors.composerBg,
                border = BorderStroke(1.dp, if (isActive) colors.brandBlue else colors.composerBorder),
                modifier =
                  Modifier.testTag("provider_${option.id}")
                    .clickable {
                      if (option.needsKey || option.id != activeProvider.id) {
                        configuringProvider = option
                      } else {
                        onSaveAiProvider(option, option.defaultModel, "", option.baseUrl)
                      }
                    },
              ) {
                Text(
                  text = option.label,
                  color = if (isActive) colors.brandBlue else colors.textPrimary,
                  fontSize = 10.sp,
                  fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
              }
            }
          }
          Spacer(Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = prefs.aiModelOverride ?: activeProvider.defaultModel,
              color = colors.mutedPlaceholder,
              fontSize = 10.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = if (spanish) "Configurar" else "Configure",
              color = colors.brandBlue,
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.clickable { configuringProvider = activeProvider },
            )
          }
        }

        // AI model
        GlassCard {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(8.dp))
              Text(strings.drawerAiModel, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Surface(shape = RoundedCornerShape(999.dp), color = StatusGreen.copy(alpha = 0.16f)) {
              Text(
                text = "FREE",
                color = StatusGreen,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          Spacer(Modifier.height(4.dp))

          val freeModels =
            listOf(
              Triple("gemini-4-hydrogen", "Gemini 4 Hydrogen", if (strings.languageCode == "es") "Insignia • Inteligencia superior" else "Flagship • Higher intelligence"),
              Triple("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", if (strings.languageCode == "es") "Ultra rápido • Menor latencia" else "Ultra fast • Minimal latency"),
              Triple("gemini-3.8-flash", "Gemini 3.8 Flash", if (strings.languageCode == "es") "Equilibrado • Multimodal" else "Balanced • Multimodal"),
            )

          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            freeModels.forEach { (modelId, modelName, modelDesc) ->
              val isSelected = prefs.selectedAiModel == modelId
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .background(
                      if (isSelected) colors.activeChipBg else Color.Transparent,
                      RoundedCornerShape(9.dp),
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onSelectAiModel(modelId) }
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = modelName,
                    color = if (isSelected) colors.activeChipText else colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                  )
                  Text(text = modelDesc, color = colors.mutedPlaceholder, fontSize = 10.sp, maxLines = 1)
                }
                if (isSelected) {
                  Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(15.dp))
                }
              }
            }
          }
        }

        // Environment
        GlassCard {
          Text(
            text = strings.drawerSandbox,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(Modifier.height(6.dp))

          val totalPerms = 9
          val grantedPerms =
            listOf(
              permSnapshot.notificationsGranted,
              permSnapshot.sharedStorageGranted,
              permSnapshot.allFilesExternalGranted,
              permSnapshot.cameraGranted,
              permSnapshot.batteryUnrestrictedGranted,
              permSnapshot.systemConfigAccessible,
              permSnapshot.termuxInstalled && permSnapshot.termuxRunCommandGranted,
              permSnapshot.shizukuGranted,
              permSnapshot.rootAvailable,
            ).count { it }

          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { showPermissionsDialog = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.drawerPermissions, color = colors.textPrimary, fontSize = 12.sp)
              Text(
                text = "$grantedPerms/$totalPerms",
                color = if (grantedPerms == totalPerms) StatusGreen else StatusAmber,
                fontSize = 10.sp,
              )
            }
            Icon(
              Icons.AutoMirrored.Outlined.NavigateNext,
              contentDescription = strings.drawerOpenPermissions,
              tint = colors.iconTint,
              modifier = Modifier.size(16.dp),
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            val displayedTools =
              if (toolchains.isEmpty()) {
                listOf("python3", "node", "git", "rustc", "go", "kotlinc", "g++", "dotnet")
                  .map { ToolchainStatus(it, available = false) }
              } else {
                toolchains
              }
            displayedTools.forEach { tc ->
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (tc.available) StatusGreen.copy(alpha = 0.16f) else colors.cardBg,
                border = BorderStroke(1.dp, if (tc.available) StatusGreen else colors.cardBorder),
              ) {
                Text(
                  text = tc.tool,
                  color = if (tc.available) StatusGreen else colors.mutedPlaceholder,
                  fontSize = 10.sp,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
              }
            }
          }

          Spacer(Modifier.height(6.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = onRunSetupScript,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).heightIn(min = 40.dp),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            ) {
              Icon(Icons.Outlined.Terminal, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.drawerRunSetupScript, fontSize = 11.sp, maxLines = 1)
            }
            OutlinedButton(
              onClick = onInspectWorkspace,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).heightIn(min = 40.dp),
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            ) {
              Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.drawerOpenWorkspace, fontSize = 11.sp, maxLines = 1)
            }
          }
        }

        // GitHub
        GlassCard {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { showGitHubDialog = true }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Outlined.Public, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("GitHub", color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
              Text(
                text =
                  when {
                    !prefs.githubToken.isNullOrBlank() && !prefs.githubDefaultRepo.isNullOrBlank() ->
                      prefs.githubDefaultRepo.orEmpty()
                    !prefs.githubToken.isNullOrBlank() ->
                      if (strings.languageCode == "es") "Token guardado • sin repositorio por defecto" else "Token saved • no default repo"
                    else ->
                      if (strings.languageCode == "es") "Conecta un token para trabajar con repositorios" else "Connect a token to work with repositories"
                  },
                color = colors.mutedPlaceholder,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(
              Icons.AutoMirrored.Outlined.NavigateNext,
              contentDescription = null,
              tint = colors.iconTint,
              modifier = Modifier.size(16.dp),
            )
          }
        }

        Text(
          text = "Gemi s3 • Created by Sergio Falcón and Google IA Studio",
          color = colors.mutedPlaceholder,
          fontSize = 10.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        )
      }
    }
  }

  if (showCreateProjectDialog) {
    CreateProjectDialog(
      strings = strings,
      onDismiss = { showCreateProjectDialog = false },
      onCreate = { name, stack, bridge, folderUri ->
        showCreateProjectDialog = false
        onCreateProject(name, stack, bridge, folderUri)
      },
    )
  }

  configuringProvider?.let { selected ->
    ProviderSettingsDialog(
      provider = selected,
      initialModel = if (selected.id == prefs.aiProviderId) prefs.aiModelOverride.orEmpty() else "",
      initialKey = if (selected.id == prefs.aiProviderId) prefs.aiApiKey.orEmpty() else "",
      initialBaseUrl = if (selected.id == prefs.aiProviderId) prefs.aiBaseUrlOverride.orEmpty() else "",
      strings = strings,
      onSave = { model, key, base ->
        onSaveAiProvider(selected, model, key, base)
        configuringProvider = null
      },
      onDismiss = { configuringProvider = null },
    )
  }

  if (showGitHubDialog) {
    GitHubSettingsDialog(
      strings = strings,
      initialToken = prefs.githubToken.orEmpty(),
      initialRepo = prefs.githubDefaultRepo.orEmpty(),
      onSave = { token, repo ->
        showGitHubDialog = false
        onSaveGitHub(token, repo)
      },
      onDismiss = { showGitHubDialog = false },
    )
  }

  if (showPermissionsDialog) {
    PermissionsManagementDialog(
      strings = strings,
      permSnapshot = permSnapshot,
      bridgeDiagnostics = bridgeDiagnostics,
      onRequestNotifications = onRequestNotifications,
      onRequestStorage = onRequestStorage,
      onRequestAllFilesExternal = onRequestAllFilesExternal,
      onRequestCamera = onRequestCamera,
      onRequestBackgroundUnrestricted = onRequestBackgroundUnrestricted,
      onInspectSystemConfig = onInspectSystemConfig,
      onRequestTermux = onRequestTermux,
      onRequestShizuku = onRequestShizuku,
      onRefreshDiagnostics = onRefreshDiagnostics,
      onDismiss = { showPermissionsDialog = false },
    )
  }
}

@Composable
private fun PermissionsManagementDialog(
  strings: UiStrings,
  permSnapshot: PermissionStatusSnapshot,
  bridgeDiagnostics: BridgeDiagnostics?,
  onRequestNotifications: () -> Unit,
  onRequestStorage: () -> Unit,
  onRequestAllFilesExternal: () -> Unit,
  onRequestCamera: () -> Unit,
  onRequestBackgroundUnrestricted: () -> Unit,
  onInspectSystemConfig: () -> Unit,
  onRequestTermux: () -> Unit,
  onRequestShizuku: () -> Unit,
  onRefreshDiagnostics: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalGemiColors.current
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      shape = RoundedCornerShape(20.dp),
      color = colors.drawerBackground,
      border = BorderStroke(1.dp, colors.cardBorder),
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = strings.drawerPermissions,
              color = colors.textPrimary,
              fontSize = 16.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Row {
            IconButton(onClick = onRefreshDiagnostics) {
              Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = colors.iconTint, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onDismiss) {
              Icon(Icons.Outlined.Close, contentDescription = strings.closeLabel, tint = colors.iconTint, modifier = Modifier.size(20.dp))
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        if (!bridgeDiagnostics?.diagnosticSummary.isNullOrBlank()) {
          Text(
            text = bridgeDiagnostics.diagnosticSummary,
            color = colors.mutedPlaceholder,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 8.dp),
          )
        }

        Column(
          modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PermissionRow(strings.permNotifications, permSnapshot.notificationsGranted, strings, onRequestNotifications)
          PermissionRow(strings.permStorage, permSnapshot.sharedStorageGranted, strings, onRequestStorage)
          PermissionRow(strings.permExternalStorage, permSnapshot.allFilesExternalGranted, strings, onRequestAllFilesExternal)
          PermissionRow(strings.permCamera, permSnapshot.cameraGranted, strings, onRequestCamera)
          PermissionRow(strings.permBackground, permSnapshot.batteryUnrestrictedGranted, strings, onRequestBackgroundUnrestricted)
          PermissionRow(strings.permSystemConfig, permSnapshot.systemConfigAccessible, strings, onInspectSystemConfig)
          PermissionRow(
            strings.permTermux,
            permSnapshot.termuxInstalled && permSnapshot.termuxRunCommandGranted,
            strings,
            onRequestTermux,
          )
          PermissionRow(strings.permShizuku, permSnapshot.shizukuGranted, strings, onRequestShizuku)
          PermissionRow(strings.permRoot, permSnapshot.rootAvailable, strings, onRefreshDiagnostics)
        }

        Spacer(Modifier.height(12.dp))

        Button(
          onClick = onDismiss,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
        ) {
          Text(strings.closeLabel)
        }
      }
    }
  }
}

@Composable
private fun LanguageChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val colors = LocalGemiColors.current
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (selected) colors.activeChipBg else colors.inactiveChipBg,
    border = BorderStroke(1.dp, if (selected) colors.activeChipBorder else colors.inactiveChipBorder),
    modifier = Modifier.clickable(onClick = onClick),
  ) {
    Text(
      text = label,
      color = if (selected) colors.activeChipText else colors.inactiveChipText,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
}

@Composable
private fun PermissionRow(
  label: String,
  granted: Boolean,
  strings: UiStrings,
  onAction: () -> Unit,
) {
  val colors = LocalGemiColors.current
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(colors.cardBg, RoundedCornerShape(10.dp))
        .clickable(onClick = onAction)
        .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      color = colors.textPrimary,
      fontSize = 12.sp,
      modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(8.dp))
    Box(
      modifier =
        Modifier.background(
            if (granted) StatusGreen.copy(alpha = 0.16f) else StatusAmber.copy(alpha = 0.16f),
            RoundedCornerShape(999.dp),
          )
          .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
      Text(
        text = if (granted) strings.grantedBadge else "${strings.missingBadge} • ${strings.grantAction}",
        color = if (granted) StatusGreen else StatusAmber,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateProjectDialog(
  strings: UiStrings,
  onDismiss: () -> Unit,
  onCreate: (String, ProjectStack, ExecutionBridge, String?) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var stack by remember { mutableStateOf(ProjectStack.GENERAL) }
  var bridge by remember { mutableStateOf(ExecutionBridge.AUTO) }
  var selectedFolderUri by remember { mutableStateOf<String?>(null) }
  val context = LocalContext.current

  val folderPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
        } catch (_: Exception) {}
        selectedFolderUri = uri.toString()
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.drawerNewProject) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(strings.projectNameHint) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedButton(
          onClick = { folderPickerLauncher.launch(null) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        ) {
          Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (selectedFolderUri != null) "Carpeta: ${selectedFolderUri!!.takeLast(32)}" else "Seleccionar carpeta de almacenamiento",
            fontSize = 12.sp,
          )
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ProjectStack.entries.forEach { s ->
            val selected = s == stack
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = if (selected) LocalGemiColors.current.activeChipBg else LocalGemiColors.current.inactiveChipBg,
              border = BorderStroke(1.dp, if (selected) LocalGemiColors.current.activeChipBorder else LocalGemiColors.current.inactiveChipBorder),
              modifier = Modifier.clickable { stack = s },
            ) {
              Text(
                text = if (strings.languageCode == "es") s.labelEs else s.labelEn,
                color = if (selected) LocalGemiColors.current.activeChipText else LocalGemiColors.current.inactiveChipText,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              )
            }
          }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          ExecutionBridge.entries.forEach { b ->
            val selected = b == bridge
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = if (selected) LocalGemiColors.current.activeChipBg else LocalGemiColors.current.inactiveChipBg,
              border = BorderStroke(1.dp, if (selected) LocalGemiColors.current.activeChipBorder else LocalGemiColors.current.inactiveChipBorder),
              modifier = Modifier.clickable { bridge = b },
            ) {
              Text(
                text = if (strings.languageCode == "es") b.labelEs else b.labelEn,
                color = if (selected) LocalGemiColors.current.activeChipText else LocalGemiColors.current.inactiveChipText,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(name.ifBlank { "Workspace" }, stack, bridge, selectedFolderUri) },
        enabled = name.isNotBlank(),
      ) {
        Text(strings.createLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
    },
  )
}

private const val REPO_URL = "https://github.com/sergiofalconp24-hub/Gemi-s3"
private const val REPO_DISPLAY_URL = "github.com/sergiofalconp24-hub/Gemi-s3"

@Composable
private fun GlassCard(
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val colors = LocalGemiColors.current
  val shape = RoundedCornerShape(16.dp)
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clip(shape).clickable { onClick() } else Modifier)
        .liquidGlass(
          shape = shape,
          baseColor = if (selected) colors.activeChipBg else colors.cardBg,
          borderColor = if (selected) colors.activeChipBorder else colors.cardBorder,
          enabled = colors.isGlass,
        )
        .padding(horizontal = 12.dp, vertical = 10.dp),
    content = content,
  )
}

@Composable
private fun SettingRow(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  tint: Color = LocalGemiColors.current.iconTint,
  trailing: @Composable () -> Unit = {},
) {
  val colors = LocalGemiColors.current
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
    Spacer(Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, color = colors.textPrimary, fontSize = 12.sp)
      if (subtitle != null) {
        Text(subtitle, color = colors.mutedPlaceholder, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
    trailing()
  }
}

private fun initialsOf(value: String): String {
  val parts = value.trim().split(" ", "@", ".", "_").filter { it.isNotBlank() }
  val letters = parts.take(2).mapNotNull { part -> part.firstOrNull()?.uppercaseChar() }
  return if (letters.isEmpty()) "G" else letters.joinToString("")
}

@Composable
private fun GitHubSettingsDialog(
  strings: UiStrings,
  initialToken: String,
  initialRepo: String,
  onSave: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val spanish = strings.languageCode == "es"
  var token by remember { mutableStateOf(initialToken) }
  var repo by remember { mutableStateOf(initialRepo) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (spanish) "GitHub" else "GitHub") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (spanish) {
              "Pega un token personal (fine-grained o classic) con permisos de lectura y, si quieres que la IA escriba, Contents e Issues. Se guarda solo en este dispositivo."
            } else {
              "Paste a personal access token (fine-grained or classic) with read access, plus Contents and Issues if you want the assistant to write. It stays on this device."
            },
          fontSize = 11.sp,
          color = LocalGemiColors.current.mutedPlaceholder,
        )
        OutlinedTextField(
          value = token,
          onValueChange = { token = it },
          label = { Text(if (spanish) "Token" else "Token") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = repo,
          onValueChange = { repo = it },
          label = { Text(if (spanish) "Repositorio por defecto" else "Default repository") },
          placeholder = { Text("usuario/repositorio") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { onSave(token.trim(), repo.trim()) }) {
        Text(if (spanish) "Guardar" else "Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
    },
  )
}

@Composable
private fun ProviderSettingsDialog(
  provider: AiProvider,
  initialModel: String,
  initialKey: String,
  initialBaseUrl: String,
  strings: UiStrings,
  onSave: (String, String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val spanish = strings.languageCode == "es"
  var model by remember(provider.id) { mutableStateOf(initialModel.ifBlank { provider.defaultModel }) }
  var key by remember(provider.id) { mutableStateOf(initialKey) }
  var baseUrl by remember(provider.id) { mutableStateOf(initialBaseUrl.ifBlank { provider.baseUrl }) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(provider.label) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (spanish) {
              "La clave se cifra con el Android Keystore y solo se envía al servidor de este proveedor. Si dejas la clave vacía, se borra."
            } else {
              "The key is encrypted with the Android Keystore and sent only to this provider. Leaving it empty removes it."
            },
          fontSize = 11.sp,
          color = LocalGemiColors.current.mutedPlaceholder,
        )
        OutlinedTextField(
          value = model,
          onValueChange = { model = it },
          label = { Text(if (spanish) "Modelo" else "Model") },
          placeholder = { Text(provider.defaultModel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("provider_model_field"),
        )
        if (provider.needsKey) {
          OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(if (spanish) "API key" else "API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("provider_key_field"),
          )
        }
        if (provider != AiProvider.perplexity && provider != AiProvider.ollama) {
          OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text(if (spanish) "URL base" else "Base URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSave(model.trim(), key.trim(), baseUrl.trim()) }) {
        Text(if (spanish) "Usar" else "Use")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelLabel) } },
  )
}
