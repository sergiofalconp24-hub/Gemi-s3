package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.ExecutionBridge
import com.example.model.ProjectEntity
import com.example.model.ProjectFileMeta
import com.example.model.ProjectStack
import com.google.firebase.Timestamp
import java.io.File
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline-first implementation used when the build has no Firebase configuration, so the app opens
 * and stays usable instead of dying at the first `Firebase.auth` call.
 *
 * Everything lives in a single JSON document inside the app's private storage, mirroring the same
 * Firestore shape (projects → files, sessions → messages) so a later cloud login can migrate the
 * data without changing the UI.
 */
class LocalProjectRepository(context: Context) : GemiProjectRepository {

  private val file = File(context.applicationContext.filesDir, "local_store.json")
  private val state = MutableStateFlow(load())

  private data class Store(
    val projects: List<ProjectEntity> = emptyList(),
    val files: List<ProjectFileMeta> = emptyList(),
    val sessions: List<ChatSession> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
  )

  private fun now(): Timestamp = Timestamp(Date())

  private fun newId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

  override suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> =
    Result.success(Unit)

  override fun observeProjects(userId: String): Flow<List<ProjectEntity>> =
    state.map { store ->
      store.projects.filter { it.userId == userId || it.userId == LOCAL_USER_ID }
        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
    }

  override suspend fun createProject(
    name: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
  ): Result<ProjectEntity> = runCatching {
    val project =
      ProjectEntity(
        id = newId("proj"),
        userId = LOCAL_USER_ID,
        name = name.trim().ifBlank { "Proyecto" },
        stack = stack.name,
        preferredBridge = bridge.name,
        workspaceDirName = "ws_${UUID.randomUUID().toString().take(8)}",
        createdAt = now(),
        updatedAt = now(),
      )
    mutate { it.copy(projects = it.projects + project) }
    project
  }

  override suspend fun updateProject(
    projectId: String,
    name: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
  ): Result<Unit> = runCatching {
    mutate { store ->
      store.copy(
        projects =
          store.projects.map { project ->
            if (project.id != projectId) project
            else
              project.copy(
                name = name.trim().ifBlank { project.name },
                stack = stack.name,
                preferredBridge = bridge.name,
                updatedAt = now(),
              )
          }
      )
    }
    Unit
  }

  override suspend fun deleteProject(projectId: String): Result<Unit> = runCatching {
    mutate { store ->
      store.copy(
        projects = store.projects.filterNot { it.id == projectId },
        files = store.files.filterNot { it.projectId == projectId },
        sessions = store.sessions.filterNot { it.projectId == projectId },
        messages = store.messages.filterNot { it.projectId == projectId },
      )
    }
    Unit
  }

  override fun observeProjectFiles(userId: String, projectId: String): Flow<List<ProjectFileMeta>> =
    state.map { store ->
      store.files.filter { it.projectId == projectId }.sortedBy { it.relativePath }
    }

  override suspend fun upsertProjectFileMeta(
    projectId: String,
    relativePath: String,
    mimeType: String,
    sizeBytes: Long,
    previewSnippet: String,
  ): Result<Unit> = runCatching {
    mutate { store ->
      val existing = store.files.firstOrNull {
        it.projectId == projectId && it.relativePath == relativePath
      }
      val meta =
        ProjectFileMeta(
          id = existing?.id ?: newId("file"),
          userId = LOCAL_USER_ID,
          projectId = projectId,
          relativePath = relativePath,
          mimeType = mimeType,
          sizeBytes = sizeBytes,
          previewSnippet = previewSnippet.take(400),
          createdAt = existing?.createdAt ?: now(),
          updatedAt = now(),
        )
      store.copy(files = store.files.filterNot { it.id == meta.id } + meta)
    }
    Unit
  }

  override suspend fun deleteProjectFileMeta(
    projectId: String,
    relativePath: String,
  ): Result<Unit> = runCatching {
    mutate { store ->
      store.copy(
        files = store.files.filterNot {
          it.projectId == projectId && it.relativePath == relativePath
        }
      )
    }
    Unit
  }

  override fun observeSessions(userId: String, projectId: String): Flow<List<ChatSession>> =
    state.map { store ->
      store.sessions.filter { it.projectId == projectId }
        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
    }

  override suspend fun createSession(projectId: String, title: String): Result<ChatSession> =
    runCatching {
      val session =
        ChatSession(
          id = newId("sess"),
          userId = LOCAL_USER_ID,
          projectId = projectId,
          title = title.trim().take(120).ifBlank { "Nuevo chat" },
          createdAt = now(),
          updatedAt = now(),
        )
      mutate { it.copy(sessions = it.sessions + session) }
      session
    }

  override suspend fun updateSessionTitle(
    projectId: String,
    sessionId: String,
    title: String,
  ): Result<Unit> = runCatching {
    mutate { store ->
      store.copy(
        sessions =
          store.sessions.map { session ->
            if (session.id != sessionId) session
            else session.copy(title = title.trim().take(120), updatedAt = now())
          }
      )
    }
    Unit
  }

  override fun observeMessages(
    userId: String,
    projectId: String,
    sessionId: String,
  ): Flow<List<ChatMessage>> = state.map { store ->
    store.messages.filter { it.sessionId == sessionId }.sortedBy { it.createdAt?.seconds ?: 0L }
  }

  override suspend fun addMessage(
    projectId: String,
    sessionId: String,
    role: String,
    text: String,
    thinkEnabled: Boolean,
    searchEnabled: Boolean,
    attachmentSummary: String?,
  ): Result<String> = runCatching {
    val message =
      ChatMessage(
        id = newId("msg"),
        userId = LOCAL_USER_ID,
        projectId = projectId,
        sessionId = sessionId,
        role = if (role == "model") "model" else "user",
        text = text.take(20_000),
        thinkEnabled = thinkEnabled,
        searchEnabled = searchEnabled,
        attachmentSummary = attachmentSummary,
        createdAt = now(),
      )
    mutate { store ->
      store.copy(
        messages = store.messages + message,
        sessions =
          store.sessions.map { session ->
            if (session.id == sessionId) session.copy(updatedAt = now()) else session
          },
      )
    }
    message.id
  }

  private fun mutate(block: (Store) -> Store) {
    val next = block(state.value)
    state.value = next
    persist(next)
  }

  private fun persist(store: Store) {
    runCatching {
      val root = JSONObject()
      root.put("projects", JSONArray(store.projects.map(::projectToJson)))
      root.put("files", JSONArray(store.files.map(::fileToJson)))
      root.put("sessions", JSONArray(store.sessions.map(::sessionToJson)))
      root.put("messages", JSONArray(store.messages.map(::messageToJson)))
      file.writeText(root.toString())
    }
      .onFailure { Log.w(TAG, "no se pudo guardar el almacenamiento local", it) }
  }

  private fun load(): Store = runCatching {
      if (!file.exists()) return Store()
      val root = JSONObject(file.readText())
      Store(
        projects = root.optJSONArray("projects").objects().map(::projectFromJson),
        files = root.optJSONArray("files").objects().map(::fileFromJson),
        sessions = root.optJSONArray("sessions").objects().map(::sessionFromJson),
        messages = root.optJSONArray("messages").objects().map(::messageFromJson),
      )
    }
    .getOrElse { Store() }

  private fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optJSONObject(it) }
  }

  private fun ts(json: JSONObject, key: String): Timestamp? =
    if (json.has(key) && !json.isNull(key)) Timestamp(Date(json.optLong(key))) else null

  private fun projectToJson(p: ProjectEntity) =
    JSONObject()
      .put("id", p.id)
      .put("userId", p.userId)
      .put("name", p.name)
      .put("stack", p.stack)
      .put("preferredBridge", p.preferredBridge)
      .put("workspaceDirName", p.workspaceDirName)
      .put("createdAt", p.createdAt?.seconds ?: 0L)
      .put("updatedAt", p.updatedAt?.seconds ?: 0L)

  private fun projectFromJson(j: JSONObject) =
    ProjectEntity(
      id = j.optString("id"),
      userId = j.optString("userId", LOCAL_USER_ID),
      name = j.optString("name"),
      stack = j.optString("stack", ProjectStack.GENERAL.name),
      preferredBridge = j.optString("preferredBridge", ExecutionBridge.AUTO.name),
      workspaceDirName = j.optString("workspaceDirName"),
      createdAt = ts(j, "createdAt"),
      updatedAt = ts(j, "updatedAt"),
    )

  private fun fileToJson(f: ProjectFileMeta) =
    JSONObject()
      .put("id", f.id)
      .put("userId", f.userId)
      .put("projectId", f.projectId)
      .put("relativePath", f.relativePath)
      .put("mimeType", f.mimeType)
      .put("sizeBytes", f.sizeBytes)
      .put("previewSnippet", f.previewSnippet)
      .put("createdAt", f.createdAt?.seconds ?: 0L)
      .put("updatedAt", f.updatedAt?.seconds ?: 0L)

  private fun fileFromJson(j: JSONObject) =
    ProjectFileMeta(
      id = j.optString("id"),
      userId = j.optString("userId", LOCAL_USER_ID),
      projectId = j.optString("projectId"),
      relativePath = j.optString("relativePath"),
      mimeType = j.optString("mimeType", "text/plain"),
      sizeBytes = j.optLong("sizeBytes"),
      previewSnippet = j.optString("previewSnippet"),
      createdAt = ts(j, "createdAt"),
      updatedAt = ts(j, "updatedAt"),
    )

  private fun sessionToJson(s: ChatSession) =
    JSONObject()
      .put("id", s.id)
      .put("userId", s.userId)
      .put("projectId", s.projectId)
      .put("title", s.title)
      .put("createdAt", s.createdAt?.seconds ?: 0L)
      .put("updatedAt", s.updatedAt?.seconds ?: 0L)

  private fun sessionFromJson(j: JSONObject) =
    ChatSession(
      id = j.optString("id"),
      userId = j.optString("userId", LOCAL_USER_ID),
      projectId = j.optString("projectId"),
      title = j.optString("title"),
      createdAt = ts(j, "createdAt"),
      updatedAt = ts(j, "updatedAt"),
    )

  private fun messageToJson(m: ChatMessage) =
    JSONObject()
      .put("id", m.id)
      .put("userId", m.userId)
      .put("projectId", m.projectId)
      .put("sessionId", m.sessionId)
      .put("role", m.role)
      .put("text", m.text)
      .put("thinkEnabled", m.thinkEnabled)
      .put("searchEnabled", m.searchEnabled)
      .put("attachmentSummary", m.attachmentSummary ?: JSONObject.NULL)
      .put("createdAt", m.createdAt?.seconds ?: 0L)

  private fun messageFromJson(j: JSONObject) =
    ChatMessage(
      id = j.optString("id"),
      userId = j.optString("userId", LOCAL_USER_ID),
      projectId = j.optString("projectId"),
      sessionId = j.optString("sessionId"),
      role = j.optString("role", "user"),
      text = j.optString("text"),
      thinkEnabled = j.optBoolean("thinkEnabled"),
      searchEnabled = j.optBoolean("searchEnabled"),
      attachmentSummary = if (j.isNull("attachmentSummary")) null else j.optString("attachmentSummary"),
      createdAt = ts(j, "createdAt"),
    )

  companion object {
    private const val TAG = "LocalRepo"

    /** Identifier used for every row created offline; the cloud uses the Firebase Auth UID. */
    const val LOCAL_USER_ID = "local-user"
  }
}
