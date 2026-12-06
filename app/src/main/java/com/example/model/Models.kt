package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProjectStack(val labelEn: String, val labelEs: String) {
  GENERAL("General", "General"),
  ANDROID_KOTLIN("Android / Kotlin", "Android / Kotlin"),
  WEB("Full Web App", "Web Completa"),
  PYTHON("Python 3", "Python 3"),
  NODE("Node.js", "Node.js"),
  RUST("Rust", "Rust"),
  GO("Go", "Go"),
  CPP("C++", "C++"),
  CSHARP("C#", "C#");

  companion object {
    fun fromRaw(raw: String?): ProjectStack =
      entries.firstOrNull { it.name == raw } ?: GENERAL
  }
}

enum class ExecutionBridge(val labelEn: String, val labelEs: String) {
  AUTO("Auto (Best Bridge)", "Auto (Mejor Bridge)"),
  INTERNAL_SANDBOX("Internal Sandbox", "Sandbox Interno"),
  TERMUX("Termux", "Termux"),
  SHIZUKU("Shizuku", "Shizuku"),
  ROOT("Root (su)", "Root (su)");

  companion object {
    fun fromRaw(raw: String?): ExecutionBridge =
      entries.firstOrNull { it.name == raw } ?: AUTO
  }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProjectEntity(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val stack: String = ProjectStack.GENERAL.name,
  val preferredBridge: String = ExecutionBridge.AUTO.name,
  val workspaceDirName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProjectFileMeta(
  @DocumentId val id: String = "",
  val userId: String = "",
  val projectId: String = "",
  val relativePath: String = "",
  val mimeType: String = "text/plain",
  val sizeBytes: Long = 0L,
  val previewSnippet: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatSession(
  @DocumentId val id: String = "",
  val userId: String = "",
  val projectId: String = "",
  val title: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val userId: String = "",
  val projectId: String = "",
  val sessionId: String = "",
  val role: String = "user",
  val text: String = "",
  val thinkEnabled: Boolean = false,
  val searchEnabled: Boolean = false,
  val attachmentSummary: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class FileActionType {
  CREATE,
  EDIT,
  DELETE,
  EXPORT_PDF,
  RUN_COMMAND,
  GITHUB,
}

enum class ApprovalStatus {
  PENDING,
  APPROVED,
  REJECTED,
  FAILED,
}

data class FileProposal(
  val proposalId: String,
  val projectId: String,
  val actionType: FileActionType,
  val relativePath: String,
  val proposedContent: String? = null,
  val previousContentSnippet: String? = null,
  val commandToRun: String? = null,
  val githubOp: String? = null,
  val githubPath: String? = null,
  val githubQuery: String? = null,
  val githubTitle: String? = null,
  val status: ApprovalStatus = ApprovalStatus.PENDING,
  val resultMessage: String? = null,
  val exportedFilePath: String? = null,
)

data class ChatUiMessage(
  val id: String,
  val role: String,
  val displayText: String,
  val thinkEnabled: Boolean = false,
  val searchEnabled: Boolean = false,
  val attachmentSummary: String? = null,
  val localImageUri: String? = null,
  val proposals: List<FileProposal> = emptyList(),
  val commandLogs: List<String> = emptyList(),
  val isStreaming: Boolean = false,
)
