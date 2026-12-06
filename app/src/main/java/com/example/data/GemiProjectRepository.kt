package com.example.data

import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.ExecutionBridge
import com.example.model.ProjectEntity
import com.example.model.ProjectFileMeta
import com.example.model.ProjectStack
import kotlinx.coroutines.flow.Flow

/**
 * Storage contract for projects, sessions and messages.
 *
 * Two implementations exist: [FirestoreProjectRepository] when Firebase is configured, and
 * [LocalProjectRepository] for devices where the app runs without a Firebase project. Keeping one
 * interface means the chat, the drawer and the workspace behave exactly the same in both modes.
 */
interface GemiProjectRepository {
  suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit>

  fun observeProjects(userId: String): Flow<List<ProjectEntity>>

  suspend fun createProject(
    name: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
  ): Result<ProjectEntity>

  suspend fun updateProject(
    projectId: String,
    name: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
  ): Result<Unit>

  suspend fun deleteProject(projectId: String): Result<Unit>

  fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectFileMeta>>

  suspend fun upsertProjectFileMeta(
    projectId: String,
    relativePath: String,
    mimeType: String,
    sizeBytes: Long,
    previewSnippet: String,
  ): Result<Unit>

  suspend fun deleteProjectFileMeta(projectId: String, relativePath: String): Result<Unit>

  fun observeSessions(userId: String, projectId: String): Flow<List<ChatSession>>

  suspend fun createSession(projectId: String, title: String): Result<ChatSession>

  suspend fun updateSessionTitle(projectId: String, sessionId: String, title: String): Result<Unit>

  fun observeMessages(userId: String, projectId: String, sessionId: String): Flow<List<ChatMessage>>

  suspend fun addMessage(
    projectId: String,
    sessionId: String,
    role: String,
    text: String,
    thinkEnabled: Boolean,
    searchEnabled: Boolean,
    attachmentSummary: String? = null,
  ): Result<String>
}
