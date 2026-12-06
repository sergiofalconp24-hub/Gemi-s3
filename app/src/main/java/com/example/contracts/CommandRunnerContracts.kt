package com.example.contracts

import com.example.model.ExecutionBridge
import kotlinx.coroutines.flow.Flow

data class ToolchainStatus(
  val tool: String,
  val available: Boolean,
  val version: String? = null,
  val bridgeUsed: ExecutionBridge = ExecutionBridge.INTERNAL_SANDBOX,
)

data class TerminalSessionState(
  val title: String,
  val command: String,
  val workingDir: String,
  val logs: List<String>,
  val isRunning: Boolean,
  val exitCode: Int?,
)


data class BridgeDiagnostics(
  val termuxInstalled: Boolean,
  val termuxPermissionGranted: Boolean,
  val termuxAllowExternalAppsOk: Boolean?,
  val shizukuInstalled: Boolean,
  val shizukuBinderAlive: Boolean,
  val shizukuPermissionGranted: Boolean,
  val rootAvailable: Boolean,
  val diagnosticSummary: String,
)

data class CommandRequest(
  val projectId: String,
  val workingDir: String,
  val command: String,
  val bridge: ExecutionBridge = ExecutionBridge.AUTO,
  val fastProfile: Boolean = true,
  val timeoutMs: Long = 45_000L,
  val envVars: Map<String, String> = emptyMap(),
)

sealed interface CommandOutputEvent {
  data class Started(val bridge: ExecutionBridge, val jobId: String) : CommandOutputEvent

  data class Stdout(val line: String) : CommandOutputEvent

  data class Stderr(val line: String) : CommandOutputEvent

  data class Completed(val exitCode: Int, val durationMs: Long) : CommandOutputEvent

  data class Failed(val reason: String, val diagnosticHint: String? = null) : CommandOutputEvent
}

interface CommandRunner {
  fun execute(request: CommandRequest): Flow<CommandOutputEvent>

  suspend fun cancel(jobId: String)

  suspend fun diagnoseBridges(): BridgeDiagnostics

  suspend fun inspectToolchains(bridge: ExecutionBridge): List<ToolchainStatus>
}
