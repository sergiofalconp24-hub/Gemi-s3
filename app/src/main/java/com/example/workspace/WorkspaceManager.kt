package com.example.workspace

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

data class WorkspaceFileItem(
  val relativePath: String,
  val sizeBytes: Long,
  val mimeType: String,
  val absolutePath: String,
)

class WorkspaceManager(context: Context) {
  private val appContext = context.applicationContext
  private val workspacesRoot = File(appContext.filesDir, "workspaces").apply { mkdirs() }
  private val exportsRoot = File(appContext.filesDir, "exports").apply { mkdirs() }
  val buildCacheRoot = File(appContext.filesDir, "build_cache").apply { mkdirs() }

  fun getProjectDir(workspaceDirName: String): File {
    val safeName = workspaceDirName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "default_ws" }
    return File(workspacesRoot, safeName).apply { mkdirs() }
  }

  private fun resolveSafeFile(workspaceDirName: String, relativePath: String): File {
    val projectDir = getProjectDir(workspaceDirName)
    val sanitizedRel = relativePath.trim().removePrefix("/").ifBlank { "untitled.txt" }
    val target = File(projectDir, sanitizedRel)
    val baseCanonical = projectDir.canonicalPath
    val targetCanonical = target.canonicalPath
    require(targetCanonical == baseCanonical || targetCanonical.startsWith("$baseCanonical${File.separator}")) {
      "Path escapes isolated workspace: $relativePath"
    }
    return target
  }

  fun readFileSnippet(workspaceDirName: String, relativePath: String, maxChars: Int = 1200): String? {
    val target = resolveSafeFile(workspaceDirName, relativePath)
    if (!target.exists() || !target.isFile) return null
    return target.readText(Charsets.UTF_8).take(maxChars)
  }

  fun writeFile(workspaceDirName: String, relativePath: String, content: String): WorkspaceFileItem {
    val target = resolveSafeFile(workspaceDirName, relativePath)
    target.parentFile?.mkdirs()
    target.writeText(content, Charsets.UTF_8)
    return WorkspaceFileItem(
      relativePath = relativePath.trim().removePrefix("/"),
      sizeBytes = target.length(),
      mimeType = guessMimeType(relativePath),
      absolutePath = target.absolutePath,
    )
  }

  fun deleteFile(workspaceDirName: String, relativePath: String): Boolean {
    val target = resolveSafeFile(workspaceDirName, relativePath)
    return if (target.exists()) target.delete() else false
  }

  fun listFiles(workspaceDirName: String): List<WorkspaceFileItem> {
    val root = getProjectDir(workspaceDirName)
    if (!root.exists()) return emptyList()
    val results = mutableListOf<WorkspaceFileItem>()
    root.walkTopDown().filter { it.isFile }.forEach { file ->
      val rel = file.relativeTo(root).path.replace(File.separatorChar, '/')
      results.add(
        WorkspaceFileItem(
          relativePath = rel,
          sizeBytes = file.length(),
          mimeType = guessMimeType(rel),
          absolutePath = file.absolutePath,
        )
      )
    }
    return results.sortedBy { it.relativePath }
  }

  fun exportPdf(workspaceDirName: String, relativePath: String, bodyText: String): WorkspaceFileItem {
    val pdfName =
      relativePath.trim().removePrefix("/").let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }
    val target = resolveSafeFile(workspaceDirName, pdfName)
    target.parentFile?.mkdirs()

    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 44f
    val maxWidth = pageWidth - margin * 2

    val titlePaint =
      Paint().apply {
        color = Color.BLACK
        textSize = 15f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        isAntiAlias = true
      }
    val bodyPaint =
      Paint().apply {
        color = Color.DKGRAY
        textSize = 11f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        isAntiAlias = true
      }

    val wrappedLines = wrapLines(bodyText, bodyPaint, maxWidth)
    var lineIndex = 0
    var pageNumber = 1

    while (lineIndex < wrappedLines.size || pageNumber == 1) {
      val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
      val page = document.startPage(pageInfo)
      val canvas = page.canvas
      var y = margin + 16f

      if (pageNumber == 1) {
        canvas.drawText("Gemi s3 — ${File(pdfName).name}", margin, y, titlePaint)
        y += 26f
      }

      while (lineIndex < wrappedLines.size && y < pageHeight - margin) {
        canvas.drawText(wrappedLines[lineIndex], margin, y, bodyPaint)
        y += 16f
        lineIndex++
      }

      document.finishPage(page)
      pageNumber++
      if (lineIndex >= wrappedLines.size) break
    }

    FileOutputStream(target).use { out -> document.writeTo(out) }
    document.close()

    return WorkspaceFileItem(
      relativePath = pdfName,
      sizeBytes = target.length(),
      mimeType = "application/pdf",
      absolutePath = target.absolutePath,
    )
  }

  private fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
    val output = mutableListOf<String>()
    val paragraphs = text.ifBlank { " " }.split('\n')
    for (paragraph in paragraphs) {
      if (paragraph.isEmpty()) {
        output.add("")
        continue
      }
      var remaining = paragraph
      while (remaining.isNotEmpty()) {
        val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
        output.add(remaining.substring(0, count))
        remaining = remaining.substring(count)
      }
    }
    return output
  }

  fun ensureProvisioningScript(workspaceDirName: String): File {
    val scriptFile = resolveSafeFile(workspaceDirName, "gemi_env_setup.sh")
    val cacheBase = buildCacheRoot.absolutePath
    val script =
      """
      #!/usr/bin/env bash
      set -e
      echo "=== Gemi s3 Isolated Toolchain & Fast Cache Setup ==="
      export CARGO_TARGET_DIR="$cacheBase/cargo_target"
      export GOCACHE="$cacheBase/go_build"
      export GOMODCACHE="$cacheBase/go_mod"
      export npm_config_cache="$cacheBase/npm_cache"
      export CCACHE_DIR="$cacheBase/ccache"
      mkdir -p "${'$'}CARGO_TARGET_DIR" "${'$'}GOCACHE" "${'$'}GOMODCACHE" "${'$'}npm_config_cache" "${'$'}CCACHE_DIR"

      if command -v pkg >/dev/null 2>&1; then
        echo "[Termux detected] Installing missing default toolchains..."
        pkg update -y || true
        pkg install -y python nodejs git rust golang kotlin clang ccache mono || true
        mkdir -p ~/.termux
        if ! grep -q "allow-external-apps=true" ~/.termux/termux.properties 2>/dev/null; then
          echo "allow-external-apps=true" >> ~/.termux/termux.properties
          termux-reload-settings || true
        fi
      fi

      for tool in python3 node npm git rustc cargo go kotlinc g++ clang++ dotnet mcs; do
        if command -v "${'$'}tool" >/dev/null 2>&1; then
          ver=${'$'}("${'$'}tool" --version 2>&1 | head -n 1 || echo "installed")
          echo "[OK] ${'$'}tool -> ${'$'}ver"
        else
          echo "[MISSING] ${'$'}tool"
        fi
      done
      """.trimIndent()
    scriptFile.writeText(script, Charsets.UTF_8)
    scriptFile.setExecutable(true)
    return scriptFile
  }

  fun readSystemConfigReport(): String {
    val sb = StringBuilder()
    sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
    sb.appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
    val animScale =
      try {
        Settings.Global.getFloat(appContext.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
      } catch (_: Exception) {
        1f
      }
    sb.appendLine("Animator Scale: $animScale")
    val buildProp = File("/system/build.prop")
    if (buildProp.canRead()) {
      sb.appendLine("/system/build.prop: readable (${buildProp.length()} bytes)")
    } else {
      sb.appendLine("/system/build.prop: blocked by Android SELinux (use Shizuku or Root bridge for privileged sysfs/prop reads)")
    }
    return sb.toString().trim()
  }

  fun getShareIntent(absolutePath: String, mimeType: String): Intent {
    val file = File(absolutePath)
    val uri: Uri =
      FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    return Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  fun getViewIntent(absolutePath: String, mimeType: String): Intent {
    val file = File(absolutePath)
    val uri: Uri =
      FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    return Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, mimeType)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  fun guessMimeType(path: String): String {
    val lower = path.lowercase()
    return when {
      lower.endsWith(".html") || lower.endsWith(".htm") -> "text/html"
      lower.endsWith(".css") -> "text/css"
      lower.endsWith(".js") || lower.endsWith(".mjs") -> "application/javascript"
      lower.endsWith(".json") -> "application/json"
      lower.endsWith(".pdf") -> "application/pdf"
      lower.endsWith(".py") -> "text/x-python"
      lower.endsWith(".kt") || lower.endsWith(".kts") -> "text/x-kotlin"
      lower.endsWith(".rs") -> "text/rust"
      lower.endsWith(".go") -> "text/x-go"
      lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".h") -> "text/x-c++src"
      lower.endsWith(".cs") -> "text/x-csharp"
      lower.endsWith(".sh") -> "application/x-sh"
      lower.endsWith(".md") -> "text/markdown"
      else -> "text/plain"
    }
  }
}
