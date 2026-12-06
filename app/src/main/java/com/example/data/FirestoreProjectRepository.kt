package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.ExecutionBridge
import com.example.model.ProjectEntity
import com.example.model.ProjectFileMeta
import com.example.model.ProjectStack
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreProjectRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : GemiProjectRepository {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun sanitizeId(raw: String): String {
    val clean = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return clean.take(120).ifBlank { "id_${UUID.randomUUID().toString().take(8)}" }
  }

  override suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val snap = docRef.get().await()
      val cleanName = displayName.trim().take(80).ifBlank { "Gemi Developer" }
      val cleanEmail = email?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
      if (!snap.exists()) {
        val payload =
          mutableMapOf<String, Any>(
            "userId" to uid,
            "displayName" to cleanName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanEmail != null) payload["email"] = cleanEmail
        docRef.set(payload).await()
      } else {
        val updates =
          mutableMapOf<String, Any>(
            "displayName" to cleanName,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanEmail != null) updates["email"] = cleanEmail
        docRef.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override fun observeProjects(userId: String): Flow<List<ProjectEntity>> = flow {
    val path = "users/$userId/projects"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("projects")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            ProjectEntity::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun createProject(
    name: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
  ): Result<ProjectEntity> {
    val uid =
      try {
        requireUserId()
      } catch (e: Exception) {
        return Result.failure(e)
      }
    val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val cleanName = name.trim().take(80).ifBlank { "Workspace" }
    val dirSlug =
      sanitizeId("${cleanName.lowercase()}_${projectId.takeLast(6)}").take(80)
    val path = "users/$uid/projects/$projectId"
    return try {
      val payload =
        mapOf(
          "userId" to uid,
          "name" to cleanName,
          "stack" to stack.name,
          "preferredBridge" to bridge.name,
          "workspaceDirName" to dirSlug,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("users").document(uid).collection("projects").document(projectId).set(payload).await()
      Result.success(
        ProjectEntity(
          id = projectId,
          userId = uid,
          name = cleanName,
          stack = stack.name,
          preferredBridge = bridge.name,
          workspaceDirName = dirSlug,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun updateProject(
    projectId: String,
    name: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid/projects/$projectId"
    return try {
      db.collection("users")
        .document(uid)
        .collection("projects")
        .document(projectId)
        .update(
          mapOf(
            "name" to name.trim().take(80).ifBlank { "Workspace" },
            "stack" to stack.name,
            "preferredBridge" to bridge.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun deleteProject(projectId: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid/projects/$projectId"
    return try {
      db.collection("users").document(uid).collection("projects").document(projectId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  override fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectFileMeta>> = flow {
    val path = "users/$userId/projects/$projectId/files"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("projects")
        .document(projectId)
        .collection("files")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            ProjectFileMeta::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun upsertProjectFileMeta(
    projectId: String,
    relativePath: String,
    mimeType: String,
    sizeBytes: Long,
    previewSnippet: String,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val fileId = sanitizeId("f_${relativePath}")
    val path = "users/$uid/projects/$projectId/files/$fileId"
    return try {
      val docRef =
        db.collection("users")
          .document(uid)
          .collection("projects")
          .document(projectId)
          .collection("files")
          .document(fileId)
      val snap = docRef.get().await()
      val cleanPath = relativePath.trim().take(240)
      val cleanMime = mimeType.trim().take(100).ifBlank { "text/plain" }
      val cleanSize = sizeBytes.coerceIn(0L, 104_857_600L)
      val cleanSnippet = previewSnippet.take(2000)

      if (!snap.exists()) {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "projectId" to projectId,
              "relativePath" to cleanPath,
              "mimeType" to cleanMime,
              "sizeBytes" to cleanSize,
              "previewSnippet" to cleanSnippet,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .update(
            mapOf(
              "relativePath" to cleanPath,
              "mimeType" to cleanMime,
              "sizeBytes" to cleanSize,
              "previewSnippet" to cleanSnippet,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  override suspend fun deleteProjectFileMeta(projectId: String, relativePath: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val fileId = sanitizeId("f_${relativePath}")
    val path = "users/$uid/projects/$projectId/files/$fileId"
    return try {
      db.collection("users")
        .document(uid)
        .collection("projects")
        .document(projectId)
        .collection("files")
        .document(fileId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  override fun observeSessions(userId: String, projectId: String): Flow<List<ChatSession>> = flow {
    val path = "users/$userId/projects/$projectId/sessions"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("projects")
        .document(projectId)
        .collection("sessions")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            ChatSession::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun createSession(projectId: String, title: String): Result<ChatSession> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val cleanTitle = title.trim().take(120).ifBlank { "New Chat" }
    val path = "users/$uid/projects/$projectId/sessions/$sessionId"
    return try {
      db.collection("users")
        .document(uid)
        .collection("projects")
        .document(projectId)
        .collection("sessions")
        .document(sessionId)
        .set(
          mapOf(
            "userId" to uid,
            "projectId" to projectId,
            "title" to cleanTitle,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(ChatSession(id = sessionId, userId = uid, projectId = projectId, title = cleanTitle))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun updateSessionTitle(projectId: String, sessionId: String, title: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid/projects/$projectId/sessions/$sessionId"
    return try {
      db.collection("users")
        .document(uid)
        .collection("projects")
        .document(projectId)
        .collection("sessions")
        .document(sessionId)
        .update(
          mapOf(
            "title" to title.trim().take(120).ifBlank { "Chat" },
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override fun observeMessages(userId: String, projectId: String, sessionId: String): Flow<List<ChatMessage>> = flow {
    val path = "users/$userId/projects/$projectId/sessions/$sessionId/messages"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("projects")
        .document(projectId)
        .collection("sessions")
        .document(sessionId)
        .collection("messages")
        .orderBy("createdAt", Query.Direction.ASCENDING)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            ChatMessage::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  override suspend fun addMessage(
    projectId: String,
    sessionId: String,
    role: String,
    text: String,
    thinkEnabled: Boolean,
    searchEnabled: Boolean,
    attachmentSummary: String?,
  ): Result<String> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val messageId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val path = "users/$uid/projects/$projectId/sessions/$sessionId/messages/$messageId"
    return try {
      val payload =
        mutableMapOf<String, Any?>(
            "userId" to uid,
            "projectId" to projectId,
            "sessionId" to sessionId,
            "role" to if (role == "model") "model" else "user",
            "text" to text.take(20_000),
            "thinkEnabled" to thinkEnabled,
            "searchEnabled" to searchEnabled,
            "attachmentSummary" to attachmentSummary?.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }
      db.collection("users")
        .document(uid)
        .collection("projects")
        .document(projectId)
        .collection("sessions")
        .document(sessionId)
        .collection("messages")
        .document(messageId)
        .set(payload)
        .await()
      Result.success(messageId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }
}
