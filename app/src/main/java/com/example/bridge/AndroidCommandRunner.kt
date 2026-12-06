package com.example.bridge

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.contracts.BridgeDiagnostics
import com.example.contracts.CommandOutputEvent
import com.example.contracts.CommandRequest
import com.example.contracts.CommandRunner
import com.example.contracts.ToolchainStatus
import com.example.model.ExecutionBridge
import com.example.permissions.PermissionInspector
import com.example.workspace.WorkspaceManager
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku

class AndroidCommandRunner(
  context: Context,
  private val workspaceManager: WorkspaceManager,
) : CommandRunner {
  private val appContext = context.applicationContext
  private val activeProcesses = ConcurrentHashMap<String, Process>()
  private val activeJobs = ConcurrentHashMap<String, Job>()

  override fun execute(request: CommandRequest): Flow<CommandOutputEvent> = channelFlow {
    val jobId = "job_${UUID.randomUUID().toString().take(8)}"
    val startedAt = System.currentTimeMillis()
    // Diagnostics touch Shizuku, root probes and the filesystem: any of them can throw on an
    // unusual ROM. A failure there must never take the whole app down.
    val diagnostics =
      try {
        diagnoseBridges()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        BridgeDiagnostics(
          termuxInstalled = false,
          termuxPermissionGranted = false,
          termuxAllowExternalAppsOk = null,
          shizukuInstalled = false,
          shizukuBinderAlive = false,
          shizukuPermissionGranted = false,
          rootAvailable = false,
          diagnosticSummary = "Bridge diagnostics failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
        )
      }
    val bridge = resolveBridge(request.bridge, diagnostics)

    send(CommandOutputEvent.Started(bridge = bridge, jobId = jobId))
    BuildForegroundService.start(appContext, "Running ${request.command.take(40)}")

    val runnerJob = coroutineContext[Job]
    if (runnerJob != null) {
      activeJobs[jobId] = runnerJob
    }

    try {
      when (bridge) {
        ExecutionBridge.TERMUX -> {
          executeViaTermux(request, jobId) { event -> send(event) }
        }
        ExecutionBridge.SHIZUKU -> {
          executeViaShizuku(request, jobId, startedAt) { event -> send(event) }
        }
        ExecutionBridge.ROOT -> {
          executeViaRoot(request, jobId, startedAt) { event -> send(event) }
        }
        ExecutionBridge.INTERNAL_SANDBOX,
        ExecutionBridge.AUTO -> {
          executeInternalSandbox(request, startedAt, diagnostics) { event -> send(event) }
        }
      }
    } catch (e: CancellationException) {
      activeProcesses.remove(jobId)?.destroyForcibly()
      TermuxResultRegistry.cancel(jobId)
      throw e
    } catch (e: Exception) {
      send(
        CommandOutputEvent.Failed(
          reason = e.localizedMessage ?: "Execution error",
          diagnosticHint = diagnostics.diagnosticSummary,
        )
      )
    } finally {
      activeProcesses.remove(jobId)
      activeJobs.remove(jobId)
      BuildForegroundService.stop(appContext)
    }
  }

  override suspend fun cancel(jobId: String) {
    activeProcesses.remove(jobId)?.let { proc ->
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        proc.destroyForcibly()
      } else {
        proc.destroy()
      }
    }
    TermuxResultRegistry.cancel(jobId)
    activeJobs.remove(jobId)?.cancel()
  }

  override suspend fun diagnoseBridges(): BridgeDiagnostics =
    withContext(Dispatchers.IO) {
      val snap = PermissionInspector.inspect(appContext, null)
      val rootOk = probeRootAvailable()
      val termuxPropsFile = File("/data/data/com.termux/files/home/.termux/termux.properties")
      val allowExternalOk =
        if (termuxPropsFile.canRead()) {
          termuxPropsFile.readText().contains("allow-external-apps=true")
        } else {
          null
        }

      val summary = buildString {
        if (!snap.termuxInstalled) {
          append("Termux not installed. ")
        } else if (!snap.termuxRunCommandGranted) {
          append("Grant Termux RUN_COMMAND permission in Drawer. ")
        } else if (allowExternalOk == false) {
          append("Set allow-external-apps=true in ~/.termux/termux.properties. ")
        }

        if (!snap.shizukuInstalled) {
          append("Shizuku not installed. ")
        } else if (!snap.shizukuBinderAlive) {
          append("Shizuku service not running. ")
        } else if (!snap.shizukuGranted) {
          append("Grant Shizuku permission in Drawer. ")
        }

        if (!rootOk) {
          append("Root (su) unavailable.")
        } else {
          append("Root (su) ready.")
        }
      }.trim()

      BridgeDiagnostics(
        termuxInstalled = snap.termuxInstalled,
        termuxPermissionGranted = snap.termuxRunCommandGranted,
        termuxAllowExternalAppsOk = allowExternalOk,
        shizukuInstalled = snap.shizukuInstalled,
        shizukuBinderAlive = snap.shizukuBinderAlive,
        shizukuPermissionGranted = snap.shizukuGranted,
        rootAvailable = rootOk,
        diagnosticSummary = summary,
      )
    }

  override suspend fun inspectToolchains(bridge: ExecutionBridge): List<ToolchainStatus> =
    withContext(Dispatchers.IO) {
      val tools =
        listOf(
          "python3",
          "node",
          "npm",
          "git",
          "rustc",
          "cargo",
          "go",
          "kotlinc",
          "g++",
          "clang++",
          "dotnet",
          "mcs",
        )
      val diagnostics = diagnoseBridges()
      val resolved = resolveBridge(bridge, diagnostics)
      if (resolved == ExecutionBridge.INTERNAL_SANDBOX) {
        return@withContext tools.map { tool ->
          ToolchainStatus(tool = tool, available = false, version = null, bridgeUsed = resolved)
        }
      }

      val probeCmd =
        tools.joinToString("; ") { t ->
          "if command -v $t >/dev/null 2>&1; then echo \"TOOL_OK:$t:$($t --version 2>&1 | head -n 1)\"; else echo \"TOOL_NO:$t\"; fi"
        }

      val outLines = mutableListOf<String>()
      execute(
        CommandRequest(
          projectId = "probe",
          workingDir = workspaceManager.getProjectDir("default_ws").absolutePath,
          command = probeCmd,
          bridge = resolved,
          fastProfile = true,
          timeoutMs = 15_000L,
        )
      )
        .collect { event ->
          if (event is CommandOutputEvent.Stdout) {
            outLines.add(event.line)
          }
        }

      tools.map { tool ->
        val match = outLines.firstOrNull { it.startsWith("TOOL_OK:$tool:") }
        if (match != null) {
          ToolchainStatus(
            tool = tool,
            available = true,
            version = match.removePrefix("TOOL_OK:$tool:").trim(),
            bridgeUsed = resolved,
          )
        } else {
          ToolchainStatus(tool = tool, available = false, version = null, bridgeUsed = resolved)
        }
      }
    }

  private fun resolveBridge(
    preferred: ExecutionBridge,
    diag: BridgeDiagnostics,
  ): ExecutionBridge {
    if (preferred != ExecutionBridge.AUTO) return preferred
    return when {
      diag.termuxInstalled && diag.termuxPermissionGranted -> ExecutionBridge.TERMUX
      diag.shizukuBinderAlive && diag.shizukuPermissionGranted -> ExecutionBridge.SHIZUKU
      diag.rootAvailable -> ExecutionBridge.ROOT
      else -> ExecutionBridge.INTERNAL_SANDBOX
    }
  }

  private fun buildFastCacheCommand(request: CommandRequest): String {
    val cacheRoot = workspaceManager.buildCacheRoot.absolutePath
    val envPrefix =
      if (request.fastProfile) {
        "export CARGO_TARGET_DIR='$cacheRoot/cargo_target' " +
          "GOCACHE='$cacheRoot/go_build' " +
          "GOMODCACHE='$cacheRoot/go_mod' " +
          "npm_config_cache='$cacheRoot/npm_cache' " +
          "CCACHE_DIR='$cacheRoot/ccache' && " +
          "mkdir -p \"\$CARGO_TARGET_DIR\" \"\$GOCACHE\" \"\$GOMODCACHE\" \"\$npm_config_cache\" \"\$CCACHE_DIR\" && "
      } else {
        ""
      }
    val customEnv =
      request.envVars.entries.joinToString(" ") { (k, v) ->
        "${k.replace(Regex("[^A-Za-z0-9_]"), "_")}='${v.replace("'", "'\\''")}'"
      }
    val customPrefix = if (customEnv.isNotBlank()) "export $customEnv && " else ""
    return "cd '${request.workingDir.replace("'", "'\\''")}' && $envPrefix$customPrefix${request.command}"
  }

  private suspend fun executeViaTermux(
    request: CommandRequest,
    jobId: String,
    emitEvent: suspend (CommandOutputEvent) -> Unit,
  ) {
    val snap = PermissionInspector.inspect(appContext, null)
    if (!snap.termuxInstalled || !snap.termuxRunCommandGranted) {
      emitEvent(
        CommandOutputEvent.Failed(
          reason = "Termux or RUN_COMMAND permission is missing.",
          diagnosticHint =
            "Install Termux and grant RUN_COMMAND permission in the drawer. Also ensure allow-external-apps=true is in ~/.termux/termux.properties.",
        )
      )
      return
    }

    val startTime = System.currentTimeMillis()
    val deferred = TermuxResultRegistry.register(jobId)
    val resultIntent =
      Intent(appContext, TermuxResultService::class.java).apply {
        putExtra(TermuxResultService.EXTRA_JOB_ID, jobId)
      }
    val flags =
      PendingIntent.FLAG_UPDATE_CURRENT or
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
    val pendingIntent = PendingIntent.getService(appContext, jobId.hashCode(), resultIntent, flags)

    val wrappedScript = buildFastCacheCommand(request)
    val intent =
      Intent("com.termux.RUN_COMMAND").apply {
        setClassName("com.termux", "com.termux.app.RunCommandService")
        putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
        putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-lc", wrappedScript))
        putExtra("com.termux.RUN_COMMAND_WORKDIR", request.workingDir)
        putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
        putExtra("com.termux.RUN_COMMAND_PENDING_INTENT", pendingIntent)
      }

    try {
      // Termux owns its own foreground notification, so a plain start is enough and avoids the
      // startForegroundService contract (which crashes when the target does not post a
      // notification within a few seconds).
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        try {
          appContext.startService(intent)
        } catch (_: IllegalStateException) {
          appContext.startForegroundService(intent)
        }
      } else {
        appContext.startService(intent)
      }
    } catch (e: Throwable) {
      TermuxResultRegistry.cancel(jobId)
      emitEvent(
        CommandOutputEvent.Failed(
          reason = "Failed to invoke Termux RunCommandService: ${e.message}",
          diagnosticHint =
            "Ensure allow-external-apps=true is added to ~/.termux/termux.properties and run termux-reload-settings.",
        )
      )
      return
    }

    val result =
      try {
        withTimeout(request.timeoutMs) { deferred.await() }
      } catch (e: Exception) {
        TermuxResultRegistry.cancel(jobId)
        emitEvent(
          CommandOutputEvent.Failed(
            reason = "Termux command timed out after ${request.timeoutMs}ms.",
            diagnosticHint =
              "Verify ~/.termux/termux.properties contains allow-external-apps=true.",
          )
        )
        return
      }

    result.stdout
      .lines()
      .filter { it.isNotEmpty() }
      .take(MAX_OUTPUT_LINES)
      .forEach { emitEvent(CommandOutputEvent.Stdout(it)) }
    result.stderr
      .lines()
      .filter { it.isNotEmpty() }
      .take(MAX_OUTPUT_LINES)
      .forEach { emitEvent(CommandOutputEvent.Stderr(it)) }
    if (!result.errorMessage.isNullOrBlank()) {
      emitEvent(CommandOutputEvent.Stderr(result.errorMessage))
    }
    emitEvent(
      CommandOutputEvent.Completed(
        exitCode = result.exitCode,
        durationMs = System.currentTimeMillis() - startTime,
      )
    )
  }

  private suspend fun executeViaShizuku(
    request: CommandRequest,
    jobId: String,
    startedAt: Long,
    emitEvent: suspend (CommandOutputEvent) -> Unit,
  ) {
    if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != 0) {
      emitEvent(
        CommandOutputEvent.Failed(
          reason = "Shizuku binder is not active or permission not granted.",
          diagnosticHint = "Open Shizuku app, start service via ADB/Wireless Debugging, and grant permission in Drawer.",
        )
      )
      return
    }

    val wrapped = buildFastCacheCommand(request)
    val process =
      withContext(Dispatchers.IO) {
        val shizukuClass = Class.forName("rikka.shizuku.Shizuku")
        val newProcessMethod =
          shizukuClass.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
          )
        newProcessMethod.isAccessible = true
        newProcessMethod.invoke(null, arrayOf("sh", "-c", wrapped), null, request.workingDir)
          as Process
      }
    streamProcess(process, jobId, request.timeoutMs, startedAt, emitEvent)
  }

  private suspend fun executeViaRoot(
    request: CommandRequest,
    jobId: String,
    startedAt: Long,
    emitEvent: suspend (CommandOutputEvent) -> Unit,
  ) {
    if (!probeRootAvailable()) {
      emitEvent(
        CommandOutputEvent.Failed(
          reason = "Root (su) access denied or binary not found.",
          diagnosticHint = "Grant superuser permission to Gemi s3 in Magisk/KernelSU or switch bridge.",
        )
      )
      return
    }
    val wrapped = buildFastCacheCommand(request)
    val process =
      withContext(Dispatchers.IO) {
        ProcessBuilder("su", "-c", wrapped).directory(File(request.workingDir)).start()
      }
    streamProcess(process, jobId, request.timeoutMs, startedAt, emitEvent)
  }

  private suspend fun executeInternalSandbox(
    request: CommandRequest,
    startedAt: Long,
    diag: BridgeDiagnostics,
    emitEvent: suspend (CommandOutputEvent) -> Unit,
  ) {
    val cmd = request.command.trim()
    when {
      cmd.startsWith("getprop") || cmd.contains("sysconfig") -> {
        emitEvent(CommandOutputEvent.Stdout(workspaceManager.readSystemConfigReport()))
        emitEvent(CommandOutputEvent.Completed(0, System.currentTimeMillis() - startedAt))
      }
      cmd.startsWith("ls") -> {
        val dir = File(request.workingDir)
        dir.listFiles()?.forEach { f ->
          emitEvent(CommandOutputEvent.Stdout("${if (f.isDirectory) "d" else "-"} ${f.length()} ${f.name}"))
        }
        emitEvent(CommandOutputEvent.Completed(0, System.currentTimeMillis() - startedAt))
      }
      else -> {
        emitEvent(
          CommandOutputEvent.Failed(
            reason = "No privileged shell bridge (Termux, Shizuku, or Root) is currently active for: $cmd",
            diagnosticHint =
              "${diag.diagnosticSummary} Web apps, PDF, and TXT run natively inside the built-in sandbox.",
          )
        )
      }
    }
  }

  private suspend fun streamProcess(
    process: Process,
    jobId: String,
    timeoutMs: Long,
    startedAt: Long,
    emitEvent: suspend (CommandOutputEvent) -> Unit,
  ) {
    activeProcesses[jobId] = process
    // Chatty scripts used to push hundreds of thousands of lines into Compose, which ends in an
    // OutOfMemoryError and an instant process kill. The streams stay drained, output is capped.
    val emitted = AtomicInteger(0)
    suspend fun emitCapped(event: CommandOutputEvent) {
      val count = emitted.incrementAndGet()
      when {
        count <= MAX_OUTPUT_LINES -> emitEvent(event)
        count == MAX_OUTPUT_LINES + 1 ->
          emitEvent(
            CommandOutputEvent.Stderr(
              "… output truncated after $MAX_OUTPUT_LINES lines. Redirect to a file if you need the full log."
            )
          )
      }
    }
    try {
      val exitCode =
        withTimeout(timeoutMs) {
          coroutineScope {
            val outDeferred =
              async(Dispatchers.IO) {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                  while (true) {
                    val line = reader.readLine() ?: break
                    emitCapped(CommandOutputEvent.Stdout(line))
                  }
                }
              }
            val errDeferred =
              async(Dispatchers.IO) {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                  while (true) {
                    val line = reader.readLine() ?: break
                    emitCapped(CommandOutputEvent.Stderr(line))
                  }
                }
              }
            val code = withContext(Dispatchers.IO) { process.waitFor() }
            outDeferred.await()
            errDeferred.await()
            code
          }
        }
      emitEvent(CommandOutputEvent.Completed(exitCode, System.currentTimeMillis() - startedAt))
    } catch (e: CancellationException) {
      process.destroyForcibly()
      throw e
    } catch (e: Exception) {
      process.destroyForcibly()
      emitEvent(
        CommandOutputEvent.Failed(
          reason = e.message ?: "Process timed out after ${timeoutMs}ms",
          diagnosticHint = "Long build exceeded timeout; try fast incremental profile.",
        )
      )
    }
  }

  private companion object {
    const val MAX_OUTPUT_LINES = 4_000
  }

  private fun probeRootAvailable(): Boolean {
    return try {
      val proc = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
      val output = proc.inputStream.bufferedReader().readText()
      val code = proc.waitFor()
      code == 0 && output.contains("uid=0")
    } catch (_: Exception) {
      false
    }
  }
}
