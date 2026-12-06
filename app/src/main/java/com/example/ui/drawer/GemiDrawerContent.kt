package com.example.ui.drawer

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.contracts.BridgeDiagnostics
import com.example.contracts.ToolchainStatus
import com.example.data.UserPreferences
import com.example.i18n.UiStrings
import com.example.model.ChatSession
import com.example.model.ExecutionBridge
import com.example.model.ProjectEntity
import com.example.model.ProjectStack
import com.example.permissions.PermissionStatusSnapshot
import com.example.ui.theme.LocalGemiColors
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
  var showCreateProjectDialog by remember { mutableStateOf(false) }
  var showPermissionsDialog by remember { mutableStateOf(false) }

  ModalDrawerSheet(
    drawerContainerColor = colors.drawerBackground,
    modifier = Modifier.widthIn(max = 340.dp).fillMaxHeight(),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Projects
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strings.drawerProjects,
          color = colors.textPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
        )
        IconButton(
          onClick = { showCreateProjectDialog = true },
          modifier = Modifier.testTag("drawer_new_project_btn"),
        ) {
          Icon(Icons.Outlined.Add, contentDescription = strings.drawerNewProject, tint = colors.brandBlue)
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        projects.forEach { proj ->
          val isSelected = proj.id == activeProject?.id
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isSelected) colors.activeChipBg else colors.cardBg,
            border = BorderStroke(1.dp, if (isSelected) colors.activeChipBorder else colors.cardBorder),
            modifier =
              Modifier.fillMaxWidth().clickable { onSelectProject(proj.id) },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = proj.name,
                  color = if (isSelected) colors.activeChipText else colors.textPrimary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${proj.stack} • ${proj.preferredBridge}",
                  color = colors.mutedPlaceholder,
                  fontSize = 11.sp,
                )
              }
              if (projects.size > 1) {
                IconButton(onClick = { onDeleteProject(proj.id) }) {
                  Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = strings.deleteLabel,
                    tint = colors.mutedPlaceholder,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }

      // Chat History for active project
      if (sessions.isNotEmpty()) {
        Text(
          text = strings.drawerHistory,
          color = colors.textPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          sessions.take(8).forEach { sess ->
            val selected = sess.id == activeSessionId
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(
                    if (selected) colors.activeChipBg else Color.Transparent,
                    RoundedCornerShape(10.dp),
                  )
                  .clickable { onSelectSession(sess.id) }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Outlined.ChatBubbleOutline,
                contentDescription = null,
                tint = if (selected) colors.activeChipText else colors.mutedPlaceholder,
                modifier = Modifier.size(15.dp),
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

      HorizontalDivider(color = colors.cardBorder)

      // 2. Theme & Language
      Text(
        text = strings.drawerAppearance,
        color = colors.textPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            if (prefs.darkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
            contentDescription = null,
            tint = colors.iconTint,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (prefs.darkMode) strings.drawerDarkMode else strings.drawerLightMode,
            color = colors.textPrimary,
            fontSize = 13.sp,
          )
        }
        Switch(
          checked = prefs.darkMode,
          onCheckedChange = onToggleDarkMode,
          modifier = Modifier.testTag("theme_mode_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = colors.brandBlue,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = strings.drawerGlassEffect,
            color = colors.textPrimary,
            fontSize = 13.sp,
          )
        }
        Switch(
          checked = prefs.glassEffectEnabled,
          onCheckedChange = onToggleGlassEffect,
          modifier = Modifier.testTag("glass_effect_switch"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Outlined.Language, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(strings.drawerLanguage, color = colors.textPrimary, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          LanguageChip(
            label = "EN",
            selected = prefs.languageCode != "es",
            onClick = { onSelectLanguage("en") },
          )
          LanguageChip(
            label = "ES",
            selected = prefs.languageCode == "es",
            onClick = { onSelectLanguage("es") },
          )
        }
      }

      // Free Gemini AI Models Selection
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.drawerAiModel, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = StatusGreen.copy(alpha = 0.16f),
          ) {
            Text(
              text = "FREE",
              color = StatusGreen,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }

        val freeModels = listOf(
          Triple("gemini-4-hydrogen", "Gemini 4 Hydrogen", if (strings.languageCode == "es") "Insignia • Inteligencia superior" else "Flagship • Higher intelligence"),
          Triple("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", if (strings.languageCode == "es") "Ultra rápido • Menor latencia" else "Ultra fast • Minimal latency"),
          Triple("gemini-3.8-flash", "Gemini 3.8 Flash", if (strings.languageCode == "es") "Equilibrado • Multimodal" else "Balanced • Multimodal"),
        )

        freeModels.forEach { (modelId, modelName, modelDesc) ->
          val isSelected = prefs.selectedAiModel == modelId
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isSelected) colors.activeChipBg else colors.cardBg,
            border = BorderStroke(1.dp, if (isSelected) colors.activeChipBorder else colors.cardBorder),
            modifier = Modifier.fillMaxWidth().clickable { onSelectAiModel(modelId) },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = modelName,
                  color = if (isSelected) colors.activeChipText else colors.textPrimary,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = modelDesc,
                  color = colors.mutedPlaceholder,
                  fontSize = 10.sp,
                )
              }
              if (isSelected) {
                Icon(
                  Icons.Outlined.Check,
                  contentDescription = "Selected",
                  tint = colors.brandBlue,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = colors.cardBorder)

      // 3. Permissions & Privileges (Menú Aparte)
      val totalPerms = 9
      val grantedPerms = listOf(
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

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.cardBg,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth().clickable { showPermissionsDialog = true },
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column {
              Text(
                text = strings.drawerPermissions,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = if (strings.languageCode == "es") "$grantedPerms de $totalPerms concedidos • Toca para gestionar" else "$grantedPerms of $totalPerms granted • Tap to manage",
                color = if (grantedPerms == totalPerms) StatusGreen else StatusAmber,
                fontSize = 11.sp,
              )
            }
          }
          Icon(
            Icons.AutoMirrored.Outlined.NavigateNext,
            contentDescription = strings.drawerOpenPermissions,
            tint = colors.iconTint,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      HorizontalDivider(color = colors.cardBorder)

      // 4. Isolated Environment & Toolchains
      Text(
        text = strings.drawerSandbox,
        color = colors.textPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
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
              fontSize = 11.sp,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      OutlinedButton(
        onClick = onRunSetupScript,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Icon(Icons.Outlined.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(strings.drawerRunSetupScript, fontSize = 12.sp)
      }

      OutlinedButton(
        onClick = onInspectWorkspace,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(strings.drawerOpenWorkspace, fontSize = 12.sp)
      }

      HorizontalDivider(color = colors.cardBorder)

      // 5. Secure Sign-Out
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = userDisplayName.ifBlank { userEmail },
          color = colors.textPrimary,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
        )
        if (userEmail.isNotBlank()) {
          Text(text = userEmail, color = colors.mutedPlaceholder, fontSize = 11.sp)
        }
        Button(
          onClick = onSignOut,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = StatusRed.copy(alpha = 0.15f),
              contentColor = StatusRed,
            ),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("sign_out_button"),
        ) {
          Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(8.dp))
          Text(strings.drawerSignOut, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
      }

      Spacer(Modifier.height(12.dp))
      Text(
        text = "Created by Sergio Falcón and Google IA Studio",
        color = colors.mutedPlaceholder,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
      )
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
