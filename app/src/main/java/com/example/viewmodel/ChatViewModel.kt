package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiProvider
import com.example.ai.AiStreamEvent
import com.example.bridge.GitHubClient
import com.example.ai.GeminiAiRepository
import com.example.ai.OpenAiCompatibleRepository
import com.example.ai.ProposalParser
import com.example.contracts.BridgeDiagnostics
import com.example.contracts.CommandOutputEvent
import com.example.contracts.CommandRequest
import com.example.contracts.CommandRunner
import com.example.contracts.TerminalSessionState
import com.example.contracts.ToolchainStatus
import com.example.data.AppPreferencesRepository
import com.example.data.FirebaseAvailability
import com.example.data.GemiProjectRepository
import com.example.data.UserPreferences
import com.example.i18n.AppI18n
import com.example.model.ApprovalStatus
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.ChatUiMessage
import com.example.model.ExecutionBridge
import com.example.model.FileActionType
import com.example.model.FileProposal
import com.example.model.ProjectEntity
import com.example.model.ProjectFileMeta
import com.example.model.ProjectStack
import com.example.permissions.PermissionStatusSnapshot
import com.example.voice.VoiceController
import com.example.workspace.WorkspaceFileItem
import com.example.workspace.WorkspaceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatViewModel(
  private val currentUserId: String,
  private val projectRepo: GemiProjectRepository,
  private val aiRepo: GeminiAiRepository,
  private val prefsRepo: AppPreferencesRepository,
  val workspaceManager: WorkspaceManager,
  private val commandRunner: CommandRunner,
  private val voiceController: VoiceController,
  private val inspectPermissionsFn: (BridgeDiagnostics?) -> PermissionStatusSnapshot,
) : ViewModel() {

  /** Used for every non-Firebase provider (free keyless, OpenAI, DeepSeek, Grok, Perplexity, Ollama). */
  private val openAiRepo = OpenAiCompatibleRepository()

  val preferences: StateFlow<UserPreferences> =
    prefsRepo.preferences.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = UserPreferences(),
    )

  private val _activeProjectId = MutableStateFlow<String?>(null)
  val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

  private val _activeSessionId = MutableStateFlow<String?>(null)
  val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

  private val _thinkEnabled = MutableStateFlow(false)
  val thinkEnabled: StateFlow<Boolean> = _thinkEnabled.asStateFlow()

  private val _searchEnabled = MutableStateFlow(false)
  val searchEnabled: StateFlow<Boolean> = _searchEnabled.asStateFlow()

  private val _isRecordingVoice = MutableStateFlow(false)
  val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

  private val _composerText = MutableStateFlow("")
  val composerText: StateFlow<String> = _composerText.asStateFlow()

  private val _pendingAttachment = MutableStateFlow<PendingImageAttachment?>(null)
  val pendingAttachment: StateFlow<PendingImageAttachment?> = _pendingAttachment.asStateFlow()

  private val _streamingMessage = MutableStateFlow<ChatUiMessage?>(null)
  private val _proposalOverrides = MutableStateFlow<Map<String, FileProposal>>(emptyMap())
  private val _commandLogsByMsg = MutableStateFlow<Map<String, List<String>>>(emptyMap())

  private val _thinkingTrace = MutableStateFlow("")
  val thinkingTrace: StateFlow<String> = _thinkingTrace.asStateFlow()

  private val _isGenerating = MutableStateFlow(false)
  val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

  private val _runningJobId = MutableStateFlow<String?>(null)
  val runningJobId: StateFlow<String?> = _runningJobId.asStateFlow()

  private val _activeTerminalSession = MutableStateFlow<TerminalSessionState?>(null)
  val activeTerminalSession: StateFlow<TerminalSessionState?> = _activeTerminalSession.asStateFlow()

  private val _bridgeDiagnostics = MutableStateFlow<BridgeDiagnostics?>(null)
  val bridgeDiagnostics: StateFlow<BridgeDiagnostics?> = _bridgeDiagnostics.asStateFlow()

  private val _toolchains = MutableStateFlow<List<ToolchainStatus>>(emptyList())
  val toolchains: StateFlow<List<ToolchainStatus>> = _toolchains.asStateFlow()

  private val _permissionSnapshot =
    MutableStateFlow(inspectPermissionsFn(null))
  val permissionSnapshot: StateFlow<PermissionStatusSnapshot> = _permissionSnapshot.asStateFlow()

  private val _localFiles = MutableStateFlow<List<WorkspaceFileItem>>(emptyList())
  val localFiles: StateFlow<List<WorkspaceFileItem>> = _localFiles.asStateFlow()

  private val _errorBanner = MutableStateFlow<String?>(null)
  val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

  private var generationJob: Job? = null
  private var executionJob: Job? = null

  val projects: StateFlow<List<ProjectEntity>> =
    projectRepo
      .observeProjects(currentUserId)
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        _errorBanner.value = (firestoreError ?: error).localizedMessage
        emit(emptyList())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val activeProject: StateFlow<ProjectEntity?> =
    combine(projects, _activeProjectId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null,
      )

  val sessions: StateFlow<List<ChatSession>> =
    activeProject
      .flatMapLatest { proj ->
        if (proj == null) flowOf(emptyList())
        else
          projectRepo.observeSessions(currentUserId, proj.id).catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
          }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val projectFileMetas: StateFlow<List<ProjectFileMeta>> =
    activeProject
      .flatMapLatest { proj ->
        if (proj == null) flowOf(emptyList())
        else
          projectRepo.observeProjectFiles(currentUserId, proj.id).catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
          }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  private val persistedMessages: StateFlow<List<ChatMessage>> =
    combine(activeProject, _activeSessionId) { proj, sessId -> proj?.id to sessId }
      .flatMapLatest { (projId, sessId) ->
        if (projId.isNullOrBlank() || sessId.isNullOrBlank()) flowOf(emptyList())
        else
          projectRepo.observeMessages(currentUserId, projId, sessId).catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
          }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList(),
      )

  val messages: StateFlow<List<ChatUiMessage>> =
    combine(
      persistedMessages,
      _streamingMessage,
      _proposalOverrides,
      _commandLogsByMsg,
      activeProject,
    ) { persisted, streaming, overrides, logsMap, proj ->
      val projectId = proj?.id ?: "default"
      val base =
        persisted.map { msg ->
          val parsed =
            if (msg.role == "model") ProposalParser.parse(msg.text, projectId)
            else null
          val proposals =
            parsed?.proposals?.mapIndexed { idx, p ->
              val key = "${msg.id}_$idx"
              overrides[key] ?: p.copy(proposalId = key)
            } ?: emptyList()

          ChatUiMessage(
            id = msg.id,
            role = msg.role,
            displayText = parsed?.cleanText ?: msg.text,
            thinkEnabled = msg.thinkEnabled,
            searchEnabled = msg.searchEnabled,
            attachmentSummary = msg.attachmentSummary,
            proposals = proposals,
            commandLogs = logsMap[msg.id] ?: emptyList(),
            isStreaming = false,
          )
        }
      if (streaming != null) base + streaming else base
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000L),
      initialValue = emptyList(),
    )

  init {
    viewModelScope.launch {
      val user = FirebaseAvailability.currentUserOrNull()
      projectRepo.ensureUserProfile(
        displayName = user?.displayName ?: "Gemi Developer",
        email = user?.email,
      )
    }
    viewModelScope.launch {
      projects.collect { list ->
        if (list.isNotEmpty() && _activeProjectId.value == null) {
          _activeProjectId.value = list.first().id
        }
      }
    }
    viewModelScope.launch {
      activeProject.collect { proj ->
        if (proj != null) {
          _localFiles.value = workspaceManager.listFiles(proj.workspaceDirName)
        }
      }
    }
    refreshPermissionsAndBridges()
  }

  fun refreshPermissionsAndBridges() {
    viewModelScope.launch {
      val diag = commandRunner.diagnoseBridges()
      _bridgeDiagnostics.value = diag
      _permissionSnapshot.value = inspectPermissionsFn(diag)
      val activeBridge = ExecutionBridge.fromRaw(activeProject.value?.preferredBridge)
      _toolchains.value = commandRunner.inspectToolchains(activeBridge)
    }
  }

  fun updateComposerText(text: String) {
    _composerText.value = text
  }

  fun toggleThinkMode() {
    _thinkEnabled.value = !_thinkEnabled.value
  }

  fun toggleSearchMode() {
    _searchEnabled.value = !_searchEnabled.value
  }

  fun toggleMute() {
    viewModelScope.launch {
      val next = !preferences.value.ttsMuted
      prefsRepo.setTtsMuted(next)
      if (next) voiceController.stopSpeaking()
    }
  }

  fun setDarkMode(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setDarkMode(enabled) }
  }

  fun setGlassEffectEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setGlassEffectEnabled(enabled) }
  }

  fun setLanguage(code: String) {
    viewModelScope.launch { prefsRepo.setLanguageCode(code) }
  }

  fun selectAiModel(model: String) {
    viewModelScope.launch { prefsRepo.setSelectedAiModel(model) }
  }

  fun setExternalTreeUri(uri: String?) {
    viewModelScope.launch { prefsRepo.setExternalWorkspaceTreeUri(uri) }
  }

  fun attachImage(bitmap: Bitmap, label: String) {
    val scaled = scaleBitmapSafely(bitmap)
    _pendingAttachment.value = PendingImageAttachment(scaled, label)
  }

  fun clearAttachment() {
    _pendingAttachment.value = null
  }

  fun startVoiceCapture() {
    if (_isRecordingVoice.value) return
    _isRecordingVoice.value = true
    val lang = preferences.value.languageCode
    voiceController.startListening(
      languageCode = lang,
      onPartial = { text -> _composerText.value = text },
      onFinal = { finalText ->
        _isRecordingVoice.value = false
        if (finalText.isNotBlank()) {
          _composerText.value = finalText
        }
      },
      onError = { _ -> _isRecordingVoice.value = false },
    )
  }

  fun stopVoiceCapture() {
    _isRecordingVoice.value = false
    voiceController.stopListening()
  }

  fun startNewChat() {
    generationJob?.cancel()
    _streamingMessage.value = null
    _isGenerating.value = false
    _activeSessionId.value = null
  }

  fun selectSession(sessionId: String) {
    generationJob?.cancel()
    _streamingMessage.value = null
    _isGenerating.value = false
    _activeSessionId.value = sessionId
  }

  fun selectProject(projectId: String) {
    generationJob?.cancel()
    _streamingMessage.value = null
    _isGenerating.value = false
    _activeProjectId.value = projectId
    _activeSessionId.value = null
  }

  fun createProject(name: String, stack: ProjectStack, bridge: ExecutionBridge, folderUri: String? = null) {
    viewModelScope.launch {
      val res = projectRepo.createProject(name, stack, bridge)
      res.onSuccess { created ->
        if (!folderUri.isNullOrBlank()) {
          setExternalTreeUri(folderUri)
        }
        _activeProjectId.value = created.id
        _activeSessionId.value = null
        workspaceManager.getProjectDir(created.workspaceDirName)
        _localFiles.value = workspaceManager.listFiles(created.workspaceDirName)
      }
      res.onFailure { _errorBanner.value = it.localizedMessage }
    }
  }

  fun deleteProject(projectId: String) {
    viewModelScope.launch {
      val res = projectRepo.deleteProject(projectId)
      res.onSuccess {
        if (_activeProjectId.value == projectId) {
          _activeProjectId.value = null
          _activeSessionId.value = null
        }
      }
      res.onFailure { _errorBanner.value = it.localizedMessage }
    }
  }

  fun sendMessage(overrideText: String? = null) {
    val prompt = (overrideText ?: _composerText.value).trim()
    val attachment = _pendingAttachment.value
    if (prompt.isBlank() && attachment == null) return
    if (_isGenerating.value) return

    val effectivePrompt =
      prompt.ifBlank {
        if (preferences.value.languageCode == "es") "Analiza esta imagen." else "Analyze this image."
      }
    _composerText.value = ""
    _pendingAttachment.value = null
    _errorBanner.value = null
    _isGenerating.value = true

    generationJob =
      viewModelScope.launch {
        try {
          // 1. Ensure an active project exists
          var proj = activeProject.value
          if (proj == null) {
            val created =
              projectRepo.createProject("Gemi Workspace", ProjectStack.GENERAL, ExecutionBridge.AUTO)
            proj = created.getOrNull()
            if (proj != null) {
              _activeProjectId.value = proj.id
            } else {
              _errorBanner.value = created.exceptionOrNull()?.localizedMessage ?: "Project init failed"
              _isGenerating.value = false
              return@launch
            }
          }

          // 2. Ensure an active session exists
          var sessId = _activeSessionId.value
          if (sessId.isNullOrBlank()) {
            val createdSess = projectRepo.createSession(proj.id, effectivePrompt.take(48))
            sessId = createdSess.getOrNull()?.id
            if (sessId != null) {
              _activeSessionId.value = sessId
            } else {
              _errorBanner.value =
                createdSess.exceptionOrNull()?.localizedMessage ?: "Session init failed"
              _isGenerating.value = false
              return@launch
            }
          }

          val think = _thinkEnabled.value
          val search = _searchEnabled.value
          val attachLabel = attachment?.label

          // Persist user turn
          val userMsgRes =
            projectRepo.addMessage(
              projectId = proj.id,
              sessionId = sessId,
              role = "user",
              text = effectivePrompt,
              thinkEnabled = think,
              searchEnabled = search,
              attachmentSummary = attachLabel,
            )
          if (userMsgRes.isFailure) {
            _errorBanner.value = userMsgRes.exceptionOrNull()?.localizedMessage
          }

          val historyPairs =
            persistedMessages.value.map { it.role to it.text }

          _thinkingTrace.value = ""
          val streamingId = "stream_${UUID.randomUUID().toString().take(8)}"
          _streamingMessage.value =
            ChatUiMessage(
              id = streamingId,
              role = "model",
              displayText = "",
              thinkEnabled = think,
              searchEnabled = search,
              isStreaming = true,
            )

          val lang = preferences.value.languageCode
          val strings = AppI18n.forCode(lang)
          val filesList = workspaceManager.listFiles(proj.workspaceDirName).map { it.relativePath }

          val prefsNow = preferences.value
          val provider = AiProvider.fromId(prefsNow.aiProviderId)
          // Gemini runs on Firebase; every other backend speaks the OpenAI chat-completions dialect.
          val turnStream =
            if (provider.usesFirebase) {
              aiRepo.streamChatTurn(
                history = historyPairs,
                userPrompt = effectivePrompt,
                attachedBitmap = attachment?.bitmap,
                languageCode = lang,
                projectName = proj.name,
                stack = ProjectStack.fromRaw(proj.stack),
                bridge = ExecutionBridge.fromRaw(proj.preferredBridge),
                workspaceFiles = filesList,
                thinkEnabled = think,
                searchEnabled = search,
                quotaExhaustedFallbackMsg = strings.quotaExhaustedMsg,
                modelId = prefsNow.selectedAiModel,
                githubRepo = prefsNow.githubDefaultRepo,
                githubReady = !prefsNow.githubToken.isNullOrBlank(),
              )
            } else {
              openAiRepo.streamChatTurn(
                history = historyPairs,
                userPrompt = effectivePrompt,
                attachedBitmap = attachment?.bitmap,
                languageCode = lang,
                projectName = proj.name,
                stack = ProjectStack.fromRaw(proj.stack),
                bridge = ExecutionBridge.fromRaw(proj.preferredBridge),
                workspaceFiles = filesList,
                thinkEnabled = think,
                searchEnabled = search,
                quotaExhaustedFallbackMsg = strings.quotaExhaustedMsg,
                modelId = prefsNow.aiModelOverride ?: provider.defaultModel,
                provider = provider,
                apiKey = prefsNow.aiApiKey,
                baseUrlOverride = prefsNow.aiBaseUrlOverride,
                githubRepo = prefsNow.githubDefaultRepo,
                githubReady = !prefsNow.githubToken.isNullOrBlank(),
              )
            }

          turnStream
            .collect { event ->
              when (event) {
                is AiStreamEvent.Thought -> {
                  _thinkingTrace.value = event.accumulated
                }
                is AiStreamEvent.Delta -> {
                  val parsed = ProposalParser.parse(event.accumulatedText, proj.id)
                  _streamingMessage.value =
                    ChatUiMessage(
                      id = streamingId,
                      role = "model",
                      displayText = parsed.cleanText,
                      thinkEnabled = think,
                      searchEnabled = search,
                      isStreaming = true,
                    )
                }
                is AiStreamEvent.Done -> {
                  _streamingMessage.value = null
                  _isGenerating.value = false
                  projectRepo.addMessage(
                    projectId = proj.id,
                    sessionId = sessId,
                    role = "model",
                    text = event.finalText,
                    thinkEnabled = think,
                    searchEnabled = search,
                  )
                  val parsed = ProposalParser.parse(event.finalText, proj.id)
                  voiceController.speak(
                    text = parsed.cleanText,
                    languageCode = lang,
                    muted = preferences.value.ttsMuted,
                  )
                }
                is AiStreamEvent.Error -> {
                  _streamingMessage.value = null
                  _isGenerating.value = false
                  _errorBanner.value = event.message
                }
              }
            }
        } catch (e: CancellationException) {
          _streamingMessage.value = null
          _isGenerating.value = false
          throw e
        } catch (e: Exception) {
          _streamingMessage.value = null
          _isGenerating.value = false
          _errorBanner.value = e.localizedMessage ?: "Unexpected chat error"
        }
      }
  }

  fun approveProposal(messageId: String, proposal: FileProposal) {
    val proj = activeProject.value ?: return
    viewModelScope.launch {
      try {
        when (proposal.actionType) {
          FileActionType.CREATE,
          FileActionType.EDIT -> {
            val content = proposal.proposedContent.orEmpty()
            val item = workspaceManager.writeFile(proj.workspaceDirName, proposal.relativePath, content)
            projectRepo.upsertProjectFileMeta(
              projectId = proj.id,
              relativePath = item.relativePath,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              previewSnippet = content.take(1000),
            )
            _localFiles.value = workspaceManager.listFiles(proj.workspaceDirName)
            updateProposalState(
              proposal.copy(
                status = ApprovalStatus.APPROVED,
                resultMessage = "Saved ${item.relativePath} (${item.sizeBytes} B)",
                exportedFilePath = item.absolutePath,
              )
            )
          }
          FileActionType.DELETE -> {
            val deleted = workspaceManager.deleteFile(proj.workspaceDirName, proposal.relativePath)
            projectRepo.deleteProjectFileMeta(proj.id, proposal.relativePath)
            _localFiles.value = workspaceManager.listFiles(proj.workspaceDirName)
            updateProposalState(
              proposal.copy(
                status = if (deleted) ApprovalStatus.APPROVED else ApprovalStatus.FAILED,
                resultMessage = if (deleted) "Deleted ${proposal.relativePath}" else "File not found",
              )
            )
          }
          FileActionType.EXPORT_PDF -> {
            val item =
              workspaceManager.exportPdf(
                proj.workspaceDirName,
                proposal.relativePath,
                proposal.proposedContent.orEmpty(),
              )
            projectRepo.upsertProjectFileMeta(
              projectId = proj.id,
              relativePath = item.relativePath,
              mimeType = item.mimeType,
              sizeBytes = item.sizeBytes,
              previewSnippet = proposal.proposedContent.orEmpty().take(500),
            )
            _localFiles.value = workspaceManager.listFiles(proj.workspaceDirName)
            updateProposalState(
              proposal.copy(
                status = ApprovalStatus.APPROVED,
                resultMessage = "PDF generated (${item.sizeBytes} B)",
                exportedFilePath = item.absolutePath,
              )
            )
          }
          FileActionType.GITHUB -> {
            val prefs = preferences.value
            val repo =
              proposal.relativePath.ifBlank { prefs.githubDefaultRepo.orEmpty() }
            if (prefs.githubToken.isNullOrBlank()) {
              updateProposalState(
                proposal.copy(
                  status = ApprovalStatus.FAILED,
                  resultMessage =
                    "No GitHub token configured. Add a personal access token in Settings > GitHub.",
                )
              )
              return@launch
            }
            updateProposalState(proposal.copy(status = ApprovalStatus.APPROVED, resultMessage = "Contacting GitHub…"))
            val result =
              withContext(Dispatchers.IO) {
                GitHubClient(prefs.githubToken).execute(
                  op = proposal.githubOp ?: "repo",
                  repo = repo,
                  path = proposal.githubPath,
                  query = proposal.githubQuery,
                  title = proposal.githubTitle,
                  body = proposal.proposedContent,
                )
              }
            updateProposalState(
              proposal.copy(
                status = if (result.ok) ApprovalStatus.APPROVED else ApprovalStatus.FAILED,
                resultMessage =
                  buildString {
                    append(result.summary)
                    if (result.detail.isNotBlank()) {
                      append("\n\n")
                      append(result.detail)
                    }
                  },
              )
            )
          }
          FileActionType.RUN_COMMAND -> {
            val cmd = proposal.commandToRun ?: return@launch
            updateProposalState(proposal.copy(status = ApprovalStatus.APPROVED))
            runCommandInTerminal(
              title = proposal.relativePath,
              workingDir = workspaceManager.getProjectDir(proj.workspaceDirName).absolutePath,
              command = cmd,
              bridge = ExecutionBridge.fromRaw(proj.preferredBridge),
            )
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        updateProposalState(
          proposal.copy(
            status = ApprovalStatus.FAILED,
            resultMessage = e.localizedMessage ?: "Action failed",
          )
        )
      }
    }
  }

  fun rejectProposal(proposal: FileProposal) {
    updateProposalState(proposal.copy(status = ApprovalStatus.REJECTED))
  }

  private fun updateProposalState(updated: FileProposal) {
    _proposalOverrides.value = _proposalOverrides.value + (updated.proposalId to updated)
  }

  fun saveAiProvider(provider: AiProvider, model: String, apiKey: String, baseUrl: String) {
    viewModelScope.launch {
      prefsRepo.setAiProvider(provider.id, model, apiKey, baseUrl)
    }
  }

  fun saveGitHubSettings(token: String, repo: String) {
    viewModelScope.launch {
      prefsRepo.setGitHubToken(token)
      prefsRepo.setGitHubDefaultRepo(repo)
    }
  }

  fun closeTerminal() {
    executionJob?.cancel()
    _activeTerminalSession.value = null
    _runningJobId.value = null
  }

  fun cancelActiveTerminal() {
    executionJob?.cancel()
    val current = _activeTerminalSession.value
    if (current != null) {
      _activeTerminalSession.value = current.appendLog("[Cancelled by user]").copy(isRunning = false)
    }
    _runningJobId.value = null
  }

  private fun TerminalSessionState.appendLog(line: String): TerminalSessionState {
    val next = logs + line
    return copy(
      logs =
        if (next.size > MAX_TERMINAL_LOG_LINES) {
          listOf("[… ${next.size - MAX_TERMINAL_LOG_LINES} earlier lines hidden]") +
            next.takeLast(MAX_TERMINAL_LOG_LINES)
        } else {
          next
        }
    )
  }

  fun runCommandInTerminal(title: String, workingDir: String, command: String, bridge: ExecutionBridge) {
    executionJob?.cancel()
    _activeTerminalSession.value = TerminalSessionState(
      title = title,
      command = command,
      workingDir = workingDir,
      logs = listOf("$ $command [$bridge]"),
      isRunning = true,
      exitCode = null,
    )
    executionJob = viewModelScope.launch {
      val req = CommandRequest(
        projectId = activeProject.value?.id ?: "default",
        workingDir = workingDir,
        command = command,
        bridge = bridge,
        fastProfile = true,
        timeoutMs = 60_000L,
      )
      try {
        commandRunner.execute(req).collect { ev ->
          val session = _activeTerminalSession.value ?: return@collect
          val line = when (ev) {
            is CommandOutputEvent.Started -> {
              _runningJobId.value = ev.jobId
              "[Started on ${ev.bridge.name}]"
            }
            is CommandOutputEvent.Stdout -> ev.line
            is CommandOutputEvent.Stderr -> "[err] ${ev.line}"
            is CommandOutputEvent.Completed -> {
              _runningJobId.value = null
              _activeTerminalSession.value = session.copy(isRunning = false, exitCode = ev.exitCode)
              refreshPermissionsAndBridges()
              "[exit ${ev.exitCode} • ${ev.durationMs}ms]"
            }
            is CommandOutputEvent.Failed -> {
              _runningJobId.value = null
              _activeTerminalSession.value = session.copy(isRunning = false, exitCode = -1)
              buildString {
                append("[failed] ${ev.reason}")
                if (!ev.diagnosticHint.isNullOrBlank()) append("\n${ev.diagnosticHint}")
              }
            }
          }
          _activeTerminalSession.value = session.appendLog(line)
        }
      } catch (e: Exception) {
        val session = _activeTerminalSession.value
        if (session != null) {
          _activeTerminalSession.value =
            session.appendLog("[error: ${e.localizedMessage}]").copy(isRunning = false, exitCode = -1)
        }
        _runningJobId.value = null
      }
    }
  }

  fun runSetupScript() {
    val proj = activeProject.value ?: return
    viewModelScope.launch {
      val script = workspaceManager.ensureProvisioningScript(proj.workspaceDirName)
      _localFiles.value = workspaceManager.listFiles(proj.workspaceDirName)
      runCommandInTerminal(
        title = "Setup Script",
        workingDir = workspaceManager.getProjectDir(proj.workspaceDirName).absolutePath,
        command = "bash '${script.absolutePath}'",
        bridge = ExecutionBridge.fromRaw(proj.preferredBridge),
      )
    }
  }


  fun executeCommandIntoMessage(
    messageId: String,
    project: ProjectEntity,
    command: String,
  ) {
    executionJob?.cancel()
    executionJob =
      viewModelScope.launch {
        val req =
          CommandRequest(
            projectId = project.id,
            workingDir = workspaceManager.getProjectDir(project.workspaceDirName).absolutePath,
            command = command,
            bridge = ExecutionBridge.fromRaw(project.preferredBridge),
            fastProfile = true,
            timeoutMs = 45_000L,
          )
        commandRunner.execute(req).collect { ev ->
          val line =
            when (ev) {
              is CommandOutputEvent.Started -> {
                _runningJobId.value = ev.jobId
                "$ $command [${ev.bridge.name}]"
              }
              is CommandOutputEvent.Stdout -> ev.line
              is CommandOutputEvent.Stderr -> "[err] ${ev.line}"
              is CommandOutputEvent.Completed -> {
                _runningJobId.value = null
                "[exit ${ev.exitCode} • ${ev.durationMs}ms]"
              }
              is CommandOutputEvent.Failed -> {
                _runningJobId.value = null
                buildString {
                  append("[failed] ${ev.reason}")
                  if (!ev.diagnosticHint.isNullOrBlank()) append("\n${ev.diagnosticHint}")
                }
              }
            }
          val current = _commandLogsByMsg.value[messageId].orEmpty()
          _commandLogsByMsg.value = _commandLogsByMsg.value + (messageId to (current + line))
        }
      }
  }

  fun cancelRunningCommand() {
    val jobId = _runningJobId.value ?: return
    viewModelScope.launch {
      commandRunner.cancel(jobId)
      _runningJobId.value = null
    }
  }

  fun dismissError() {
    _errorBanner.value = null
  }

  override fun onCleared() {
    super.onCleared()
    voiceController.release()
  }

  private fun scaleBitmapSafely(bitmap: Bitmap): Bitmap {
    val maxDim = 1280
    val w = bitmap.width
    val h = bitmap.height
    if (w <= maxDim && h <= maxDim) return bitmap
    val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
    return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt(), (h * ratio).toInt(), true)
  }
}

private const val MAX_TERMINAL_LOG_LINES = 2_000

data class PendingImageAttachment(
  val bitmap: Bitmap,
  val label: String,
)
