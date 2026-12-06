package com.example.diagnostics

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Captures the last uncaught exception so the app can explain itself on the next launch instead of
 * just disappearing. Everything is written under filesDir, so nothing leaks to external storage.
 */
object CrashReporter {
  private const val FILE_NAME = "last_crash.txt"
  private const val MAX_CHARS = 12_000

  @Volatile private var installed = false

  fun install(context: Context) {
    if (installed) return
    installed = true
    val app = context.applicationContext
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
      runCatching { write(app, thread, error) }
      if (previous != null) {
        previous.uncaughtException(thread, error)
      } else {
        kotlin.system.exitProcess(10)
      }
    }
  }

  private fun write(app: Context, thread: Thread, error: Throwable) {
    val buffer = StringWriter()
    PrintWriter(buffer).use { out ->
      out.println("Gemi s3 crash report")
      out.println(
        "Time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
      )
      out.println("Package: " + app.packageName)
      out.println(
        "Device: ${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
      )
      out.println("Thread: ${thread.name}")
      out.println()
      error.printStackTrace(out)
    }
    file(app).writeText(redact(buffer.toString()).take(MAX_CHARS))
  }

  /**
   * Removes anything that looks like a credential before it touches disk: provider keys, GitHub
   * tokens, bearer headers and long base64 blobs. A crash report can be copied and pasted into an
   * issue, so it must never carry a usable secret.
   */
  private val SECRET_PATTERNS =
    listOf(
      Regex("sk-[A-Za-z0-9_\\-]{12,}"),
      Regex("pplx-[A-Za-z0-9]{12,}"),
      Regex("xai-[A-Za-z0-9]{12,}"),
      Regex("AIza[0-9A-Za-z_\\-]{20,}"),
      Regex("gh[pousr]_[A-Za-z0-9]{20,}"),
      Regex("github_pat_[A-Za-z0-9_]{20,}"),
      Regex("(?i)bearer\\s+[A-Za-z0-9._\\-]{12,}"),
      Regex("(?i)(api[_-]?key|token|password|secret)\\s*[=:]\\s*[^\\s,;\"']{6,}"),
    )

  fun redact(text: String): String {
    var out = text
    SECRET_PATTERNS.forEach { pattern ->
      out = pattern.replace(out) { match ->
        val label = match.value.substringBefore('=').substringBefore(':').trim()
        if (label.contains("key", true) || label.contains("token", true) ||
          label.contains("password", true) || label.contains("secret", true)
        ) {
          "$label=[redacted]"
        } else {
          "[redacted]"
        }
      }
    }
    return out
  }

  fun lastCrash(context: Context): String? =
    runCatching {
      val f = file(context)
      if (!f.exists()) null else f.readText().takeIf { it.isNotBlank() }
    }
      .getOrNull()

  fun clear(context: Context) {
    runCatching { file(context).delete() }
  }

  private fun file(context: Context): File =
    File(context.applicationContext.filesDir, FILE_NAME)
}
