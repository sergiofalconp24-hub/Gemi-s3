package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ButtonDefaults
import com.example.i18n.UiStrings
import com.example.ui.theme.LocalGemiColors
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.contracts.TerminalSessionState
import com.example.workspace.WorkspaceFileItem
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPreviewDialog(
  entryHtmlPath: String,
  strings: UiStrings,
  onDismiss: () -> Unit,
) {
  val colors = LocalGemiColors.current
  val consoleLogs = remember { mutableStateListOf<String>() }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      shape = RoundedCornerShape(20.dp),
      color = colors.background,
      border = BorderStroke(1.dp, colors.cardBorder),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = File(entryHtmlPath).name,
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = strings.closeLabel, tint = colors.iconTint)
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
              WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                webViewClient =
                  object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                      view: WebView?,
                      request: WebResourceRequest?,
                    ): Boolean = false
                  }
                webChromeClient =
                  object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                      if (consoleMessage != null) {
                        consoleLogs.add(
                          "[${consoleMessage.messageLevel()}] ${consoleMessage.message()}"
                        )
                      }
                      return true
                    }
                  }
                loadUrl("file://$entryHtmlPath")
              }
            },
          )
        }

        if (consoleLogs.isNotEmpty()) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 110.dp)
                .background(Color(0xFF0C0E12))
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
          ) {
            Text(
              text = consoleLogs.joinToString("\n"),
              color = Color(0xFFD6E2FF),
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
            )
          }
        }
      }
    }
  }
}

@Composable
fun WorkspaceFilesDialog(
  projectName: String,
  files: List<WorkspaceFileItem>,
  setupLogs: List<String>,
  strings: UiStrings,
  onReadFile: (String) -> String?,
  onPreviewWeb: (String) -> Unit,
  onShareFile: (String, String) -> Unit,
  onDeleteFileConfirmed: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalGemiColors.current
  var selectedContent by remember { mutableStateOf<Pair<String, String>?>(null) }
  var pendingDeletePath by remember { mutableStateOf<String?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      shape = RoundedCornerShape(20.dp),
      color = colors.background,
      border = BorderStroke(1.dp, colors.cardBorder),
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = projectName,
            color = colors.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = strings.closeLabel, tint = colors.iconTint)
          }
        }

        if (setupLogs.isNotEmpty()) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 130.dp)
                .background(Color(0xFF0C0E12), RoundedCornerShape(10.dp))
                .padding(8.dp)
                .verticalScroll(rememberScrollState())
          ) {
            Text(
              text = setupLogs.joinToString("\n"),
              color = Color(0xFFD6E2FF),
              fontSize = 11.sp,
              fontFamily = FontFamily.Monospace,
            )
          }
          Spacer(Modifier.height(10.dp))
        }

        if (selectedContent != null) {
          val (path, text) = selectedContent!!
          Text(text = path, color = colors.brandBlue, fontSize = 13.sp, fontWeight = FontWeight.Medium)
          Spacer(Modifier.height(6.dp))
          Box(
            modifier =
              Modifier.weight(1f)
                .fillMaxWidth()
                .background(colors.cardBg, RoundedCornerShape(12.dp))
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
          ) {
            Text(text = text, color = colors.textPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
          }
          Spacer(Modifier.height(8.dp))
          TextButton(onClick = { selectedContent = null }) {
            Text(strings.closeLabel)
          }
        } else {
          LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(files, key = { it.relativePath }) { item ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.cardBg,
                border = BorderStroke(1.dp, colors.cardBorder),
                onClick = {
                  val txt = onReadFile(item.relativePath) ?: "(binary file: ${item.sizeBytes} B)"
                  selectedContent = item.relativePath to txt
                },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(item.relativePath, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("${item.sizeBytes} B • ${item.mimeType}", color = colors.mutedPlaceholder, fontSize = 11.sp)
                  }
                  Row {
                    if (item.relativePath.endsWith(".html", true)) {
                      IconButton(onClick = { onPreviewWeb(item.absolutePath) }) {
                        Icon(Icons.Outlined.Public, contentDescription = strings.previewWebAction, tint = colors.brandBlue)
                      }
                    }
                    IconButton(onClick = { onShareFile(item.absolutePath, item.mimeType) }) {
                      Icon(Icons.Outlined.Share, contentDescription = strings.shareFileAction, tint = colors.iconTint)
                    }
                    IconButton(onClick = { pendingDeletePath = item.relativePath }) {
                      Icon(Icons.Outlined.DeleteOutline, contentDescription = strings.deleteLabel, tint = StatusRed)
                    }
                  }
                }
              }
            }
          }
        }

        if (pendingDeletePath != null) {
          Spacer(Modifier.height(8.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.cardBg,
            border = BorderStroke(1.dp, StatusRed),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "${strings.deleteLabel} ${pendingDeletePath}?",
                color = colors.textPrimary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
              )
              Row {
                TextButton(onClick = { pendingDeletePath = null }) {
                  Text(strings.cancelLabel)
                }
                Spacer(Modifier.width(4.dp))
                Button(
                  onClick = {
                    val p = pendingDeletePath!!
                    pendingDeletePath = null
                    onDeleteFileConfirmed(p)
                  }
                ) {
                  Text(strings.deleteLabel)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun TerminalConsoleDialog(
  session: TerminalSessionState,
  strings: UiStrings,
  onCancel: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalGemiColors.current
  Dialog(
    onDismissRequest = { if (!session.isRunning) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF0C0E12),
      border = BorderStroke(1.dp, colors.cardBorder),
    ) {
      Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Outlined.Terminal,
              contentDescription = null,
              tint = colors.brandBlue,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
              Text(
                text = session.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = session.workingDir,
                color = colors.mutedPlaceholder,
                fontSize = 10.sp,
              )
            }
          }
          if (!session.isRunning) {
            IconButton(onClick = onDismiss) {
              Icon(Icons.Outlined.Close, contentDescription = strings.closeLabel, tint = Color.White)
            }
          }
        }

        Spacer(Modifier.height(12.dp))

        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .background(Color(0xFF141720), RoundedCornerShape(12.dp))
              .padding(12.dp)
              .verticalScroll(rememberScrollState())
              .horizontalScroll(rememberScrollState())
        ) {
          Text(
            text = session.logs.joinToString("\n"),
            color = Color(0xFFD6E2FF),
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
          )
        }

        Spacer(Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (session.isRunning) "Running..." else "Exit Code: ${session.exitCode ?: 0}",
            color = if (session.isRunning) colors.brandBlue else if (session.exitCode == 0) StatusGreen else StatusRed,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )

          if (session.isRunning) {
            Button(
              onClick = onCancel,
              colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(Icons.Outlined.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.cancelRunAction, color = Color.White, fontSize = 12.sp)
            }
          } else {
            Button(
              onClick = onDismiss,
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(strings.closeLabel, fontSize = 12.sp)
            }
          }
        }
      }
    }
  }
}
