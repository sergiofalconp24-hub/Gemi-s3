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
    file(app).writeText(buffer.toString().take(MAX_CHARS))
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
