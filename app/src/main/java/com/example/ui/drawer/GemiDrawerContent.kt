package com.example.ui.drawer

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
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
  onCreateProject: (String, ProjectStack, ExecutionBridge) -> Unit,
  onDeleteProject: (String) -> Unit,
  onSelectSession: (String) -> Unit,
  onToggleDarkMode: (Boolean) -> Unit,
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

      HorizontalDivider(color = colors.cardBorder)

      // 3. Permissions & Privileges
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.brandBlue, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            text = strings.drawerPermissions,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
        IconButton(onClick = onRefreshDiagnostics) {
          Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = colors.iconTint, modifier = Modifier.size(18.dp))
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

      if (!bridgeDiagnostics?.diagnosticSummary.isNullOrBlank()) {
        Text(
          text = bridgeDiagnostics!!.diagnosticSummary,
          color = colors.mutedPlaceholder,
          fontSize = 11.sp,
        )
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
    }
  }

  if (showCreateProjectDialog) {
    CreateProjectDialog(
      strings = strings,
      onDismiss = { showCreateProjectDialog = false },
      onCreate = { name, stack, bridge ->
        showCreateProjectDialog = false
        onCreateProject(name, stack, bridge)
      },
    )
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
  onCreate: (String, ProjectStack, ExecutionBridge) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var stack by remember { mutableStateOf(ProjectStack.GENERAL) }
  var bridge by remember { mutableStateOf(ExecutionBridge.AUTO) }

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
        onClick = { onCreate(name.ifBlank { "Workspace" }, stack, bridge) },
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
