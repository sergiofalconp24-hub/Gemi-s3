package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.UiStrings
import com.example.model.ApprovalStatus
import com.example.model.FileActionType
import com.example.model.FileProposal
import com.example.ui.theme.LocalGemiColors
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed

@Composable
fun FileApprovalCard(
  proposal: FileProposal,
  strings: UiStrings,
  onApprove: () -> Unit,
  onReject: () -> Unit,
  onPreviewWeb: (String) -> Unit,
  onOpenFile: (String, String) -> Unit,
  onShareFile: (String, String) -> Unit,
) {
  val colors = LocalGemiColors.current
  val icon =
    when (proposal.actionType) {
      FileActionType.CREATE -> Icons.Outlined.NoteAdd
      FileActionType.EDIT -> Icons.Outlined.Edit
      FileActionType.DELETE -> Icons.Outlined.DeleteOutline
      FileActionType.EXPORT_PDF -> Icons.Outlined.PictureAsPdf
      FileActionType.RUN_COMMAND -> Icons.Outlined.Terminal
      FileActionType.GITHUB -> Icons.Outlined.Public
    }
  val actionLabel =
    when (proposal.actionType) {
      FileActionType.CREATE -> "CREATE"
      FileActionType.EDIT -> "EDIT"
      FileActionType.DELETE -> "DELETE"
      FileActionType.EXPORT_PDF -> "PDF"
      FileActionType.RUN_COMMAND -> "RUN"
      FileActionType.GITHUB -> (proposal.githubOp ?: "github").uppercase()
    }
  val accent =
    when (proposal.actionType) {
      FileActionType.DELETE -> StatusRed
      FileActionType.RUN_COMMAND -> StatusAmber
      FileActionType.GITHUB -> colors.brandBlue
      else -> colors.brandBlue
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = colors.cardBg,
    border = BorderStroke(1.dp, colors.cardBorder),
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            imageVector = icon,
            contentDescription = actionLabel,
            tint = accent,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = actionLabel,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text =
              if (proposal.actionType == FileActionType.GITHUB) {
                buildString {
                  append(proposal.relativePath)
                  proposal.githubPath?.takeIf { it.isNotBlank() && it != proposal.relativePath }?.let {
                    append(" • ")
                    append(it)
                  }
                }
              } else {
                proposal.commandToRun ?: proposal.relativePath
              },
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (proposal.status != ApprovalStatus.PENDING) {
          val badgeColor =
            when (proposal.status) {
              ApprovalStatus.APPROVED -> StatusGreen
              ApprovalStatus.REJECTED -> colors.mutedPlaceholder
              ApprovalStatus.FAILED -> StatusRed
              ApprovalStatus.PENDING -> accent
            }
          val badgeText =
            when (proposal.status) {
              ApprovalStatus.APPROVED -> strings.approvedBadge
              ApprovalStatus.REJECTED -> strings.rejectedBadge
              ApprovalStatus.FAILED -> "Error"
              ApprovalStatus.PENDING -> ""
            }
          Text(
            text = badgeText,
            color = badgeColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      val preview = proposal.proposedContent
      if (!preview.isNullOrBlank()) {
        Spacer(Modifier.height(8.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 140.dp)
              .background(colors.background, RoundedCornerShape(10.dp))
              .padding(8.dp)
              .verticalScroll(rememberScrollState())
              .horizontalScroll(rememberScrollState())
        ) {
          Text(
            text = preview.take(1600),
            color = colors.textPrimary.copy(alpha = 0.85f),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
          )
        }
      }

      if (!proposal.resultMessage.isNullOrBlank()) {
        Spacer(Modifier.height(6.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 220.dp)
              .verticalScroll(rememberScrollState())
        ) {
          Text(
            text = proposal.resultMessage.orEmpty(),
            color = if (proposal.status == ApprovalStatus.FAILED) StatusRed else colors.mutedPlaceholder,
            fontSize = 12.sp,
            fontFamily =
              if (proposal.actionType == FileActionType.GITHUB) FontFamily.Monospace
              else FontFamily.Default,
          )
        }
      }

      if (proposal.status == ApprovalStatus.PENDING) {
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onApprove,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = Color.White,
              ),
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("approve_${proposal.proposalId}"),
          ) {
            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.approveAction, fontSize = 13.sp)
          }
          OutlinedButton(
            onClick = onReject,
            border = BorderStroke(1.dp, colors.cardBorder),
            shape = RoundedCornerShape(12.dp),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("reject_${proposal.proposalId}"),
          ) {
            Icon(
              Icons.Outlined.Close,
              contentDescription = null,
              tint = colors.textPrimary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(strings.rejectAction, color = colors.textPrimary, fontSize = 13.sp)
          }
        }
      } else if (proposal.status == ApprovalStatus.APPROVED && !proposal.exportedFilePath.isNullOrBlank()) {
        Spacer(Modifier.height(8.dp))
        val pathLower = proposal.relativePath.lowercase()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          if (pathLower.endsWith(".html") || pathLower.endsWith(".htm")) {
            OutlinedButton(
              onClick = { onPreviewWeb(proposal.exportedFilePath) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.previewWebAction, fontSize = 12.sp)
            }
          } else if (pathLower.endsWith(".pdf")) {
            OutlinedButton(
              onClick = { onOpenFile(proposal.exportedFilePath, "application/pdf") },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Icon(
                Icons.Outlined.Description,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(strings.openPdfAction, fontSize = 12.sp)
            }
          }
          OutlinedButton(
            onClick = {
              val mime =
                if (pathLower.endsWith(".pdf")) "application/pdf"
                else if (pathLower.endsWith(".html")) "text/html"
                else "text/plain"
              onShareFile(proposal.exportedFilePath, mime)
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.shareFileAction, fontSize = 12.sp)
          }
        }
      }
    }
  }
}

@Composable
fun CommandOutputLogCard(
  logs: List<String>,
  isRunning: Boolean,
  strings: UiStrings,
  onCancel: () -> Unit,
) {
  if (logs.isEmpty() && !isRunning) return
  val colors = LocalGemiColors.current
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF0C0E12),
    border = BorderStroke(1.dp, colors.cardBorder),
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            if (isRunning) Icons.Outlined.PlayArrow else Icons.Outlined.Terminal,
            contentDescription = null,
            tint = colors.brandBlue,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "Console",
            color = Color(0xFFE5E5E5),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
        if (isRunning) {
          OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.heightIn(min = 36.dp),
          ) {
            Icon(Icons.Outlined.Stop, contentDescription = null, tint = StatusRed, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.cancelRunAction, color = StatusRed, fontSize = 11.sp)
          }
        }
      }
      Spacer(Modifier.height(6.dp))
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 180.dp)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
      ) {
        Text(
          text = logs.joinToString("\n"),
          color = Color(0xFFD6E2FF),
          fontSize = 11.sp,
          fontFamily = FontFamily.Monospace,
        )
      }
    }
  }
}
