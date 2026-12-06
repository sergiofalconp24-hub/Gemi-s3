package com.example.ai

import com.example.model.FileActionType
import com.example.model.FileProposal
import java.util.UUID
import org.json.JSONObject

data class ParsedAiResponse(
  val cleanText: String,
  val proposals: List<FileProposal>,
)

object ProposalParser {
  private val ACTION_BLOCK_REGEX =
    Regex("<gemi_action>\\s*(\\{.*?\\})\\s*</gemi_action>", setOf(RegexOption.DOT_MATCHES_ALL))

  fun parse(rawText: String, projectId: String): ParsedAiResponse {
    val proposals = mutableListOf<FileProposal>()
    val matches = ACTION_BLOCK_REGEX.findAll(rawText).toList()

    for (match in matches) {
      val jsonBody = match.groupValues.getOrNull(1) ?: continue
      val fields = parseJsonFields(jsonBody) ?: continue
      val actionRaw = (fields["action"] ?: "CREATE").uppercase()
      val actionType =
        when (actionRaw) {
          "CREATE" -> FileActionType.CREATE
          "EDIT" -> FileActionType.EDIT
          "DELETE" -> FileActionType.DELETE
          "EXPORT_PDF" -> FileActionType.EXPORT_PDF
          "RUN_COMMAND", "RUN" -> FileActionType.RUN_COMMAND
          "GITHUB", "GH", "GITHUB_API" -> FileActionType.GITHUB
          else -> FileActionType.CREATE
        }
      val githubOp = fields["op"]
      val relativePath =
        if (actionType == FileActionType.GITHUB) {
          (fields["repo"] ?: fields["path"] ?: "").trim()
        } else {
          (fields["path"] ?: "output.txt").trim().ifBlank { "output.txt" }
        }
      val content = fields["content"]
      val command = fields["command"]
      proposals.add(
        FileProposal(
          proposalId = "prop_${UUID.randomUUID().toString().take(8)}",
          projectId = projectId,
          actionType = actionType,
          relativePath = relativePath,
          proposedContent = content,
          commandToRun = command,
          githubOp = githubOp,
          githubPath = fields["path"],
          githubQuery = fields["query"],
          githubTitle = fields["title"],
        )
      )
    }

    val cleaned = ACTION_BLOCK_REGEX.replace(rawText, "").trim()
    return ParsedAiResponse(
      cleanText = if (cleaned.isNotBlank()) cleaned else rawText.trim(),
      proposals = proposals,
    )
  }

  private fun parseJsonFields(jsonBody: String): Map<String, String>? {
    try {
      val obj = JSONObject(jsonBody)
      if (obj.length() > 0 || jsonBody.contains("\"action\"")) {
        val map = mutableMapOf<String, String>()
        for (key in listOf("action", "path", "content", "command", "op", "repo", "query", "title", "body")) {
          if (obj.has(key) && !obj.isNull(key)) {
            map[key] = obj.optString(key)
          }
        }
        if (map.isNotEmpty()) return map
      }
    } catch (_: Throwable) {
      // Fallback for JVM unit tests where android.jar JSONObject is stubbed
    }
    return parseFlatJsonFallback(jsonBody)
  }

  private fun parseFlatJsonFallback(json: String): Map<String, String>? {
    val result = mutableMapOf<String, String>()
    var i = 0
    val n = json.length

    fun skipWs() {
      while (i < n && json[i].isWhitespace()) i++
    }

    fun readString(): String? {
      if (i >= n || json[i] != '"') return null
      i++
      val sb = StringBuilder()
      while (i < n) {
        val c = json[i++]
        when (c) {
          '"' -> return sb.toString()
          '\\' -> {
            if (i >= n) return null
            when (val esc = json[i++]) {
              '"' -> sb.append('"')
              '\\' -> sb.append('\\')
              '/' -> sb.append('/')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'u' -> {
                if (i + 4 <= n) {
                  sb.append(json.substring(i, i + 4).toInt(16).toChar())
                  i += 4
                }
              }
              else -> sb.append(esc)
            }
          }
          else -> sb.append(c)
        }
      }
      return null
    }

    skipWs()
    if (i >= n || json[i] != '{') return null
    i++
    while (i < n) {
      skipWs()
      if (i < n && json[i] == '}') break
      val key = readString() ?: break
      skipWs()
      if (i >= n || json[i] != ':') break
      i++
      skipWs()
      if (i < n && json[i] == '"') {
        val value = readString() ?: break
        result[key] = value
      } else {
        while (i < n && json[i] != ',' && json[i] != '}') i++
      }
      skipWs()
      if (i < n && json[i] == ',') i++
    }
    return if (result.isEmpty()) null else result
  }
}
