package com.example.bridge

import android.util.Base64
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

data class GitHubResult(val ok: Boolean, val summary: String, val detail: String)

/**
 * Minimal GitHub REST client used by the assistant through explicit approval cards. Every call is
 * a plain HTTPS request with the user's own token: nothing is proxied through a third party.
 */
class GitHubClient(private val token: String?) {

  fun execute(
    op: String,
    repo: String,
    path: String? = null,
    query: String? = null,
    title: String? = null,
    body: String? = null,
    branch: String = "main",
  ): GitHubResult {
    val cleanRepo = repo.trim().trim('/')
    return try {
      when (op.lowercase()) {
        "read", "file_read", "contents" -> readFile(cleanRepo, path.orEmpty())
        "tree", "list", "files" -> tree(cleanRepo, path)
        "search", "search_code" -> searchCode(cleanRepo, query.orEmpty())
        "repos", "search_repos" -> searchRepos(query.orEmpty())
        "issues", "issue_list" -> listIssues(cleanRepo)
        "issue", "create_issue" -> createIssue(cleanRepo, title.orEmpty(), body.orEmpty())
        "comment" -> comment(cleanRepo, path.orEmpty(), body.orEmpty())
        "write", "file_write", "push" -> writeFile(cleanRepo, path.orEmpty(), body.orEmpty(), branch)
        "repo", "info" -> repoInfo(cleanRepo)
        else -> GitHubResult(false, "Unsupported GitHub operation: $op", "")
      }
    } catch (e: IOException) {
      GitHubResult(false, "Network error: ${e.message}", "")
    } catch (e: Exception) {
      GitHubResult(false, "GitHub error: ${e.message}", "")
    }
  }

  private fun repoInfo(repo: String): GitHubResult {
    val json = request("GET", "/repos/$repo") ?: return failure("Repository $repo not found")
    val name = json.optString("full_name")
    val stars = json.optInt("stargazers_count")
    val forks = json.optInt("forks_count")
    val issues = json.optInt("open_issues_count")
    val branch = json.optString("default_branch", "main")
    val lang = json.optString("language", "n/a")
    val desc = json.optString("description", "")
    return GitHubResult(
      true,
      "$name • $lang • ⭐ $stars • forks $forks • issues $issues",
      buildString {
        appendLine(desc)
        appendLine("Default branch: $branch")
        appendLine("Visibility: " + if (json.optBoolean("private")) "private" else "public")
        appendLine("URL: ${json.optString("html_url")}")
      }.trim(),
    )
  }

  private fun tree(repo: String, path: String?): GitHubResult {
    val suffix = if (path.isNullOrBlank() || path == "/") "" else "/${path.trim('/')}"
    val array = requestArray("GET", "/repos/$repo/contents$suffix")
      ?: return failure("Cannot list $repo$suffix")
    val lines = buildList {
      for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val type = item.optString("type")
        val marker = if (type == "dir") "d" else "-"
        add("$marker ${item.optString("name")} (${item.optInt("size")} B)")
      }
    }
    return GitHubResult(true, "${lines.size} entries in $repo$suffix", lines.joinToString("\n"))
  }

  private fun readFile(repo: String, path: String): GitHubResult {
    if (path.isBlank()) return failure("Missing path")
    val json = request("GET", "/repos/$repo/contents/${path.trim('/')}")
      ?: return failure("Cannot read $path")
    val encoded = json.optString("content")
    val decoded =
      try {
        String(Base64.decode(encoded.replace("\n", ""), Base64.DEFAULT))
      } catch (_: Exception) {
        ""
      }
    val trimmed = if (decoded.length > 6_000) decoded.take(6_000) + "\n… (truncated)" else decoded
    return GitHubResult(true, "$path • ${json.optInt("size")} B", trimmed)
  }

  private fun searchCode(repo: String, query: String): GitHubResult {
    val q = URLEncoder.encode("$query repo:$repo", "UTF-8")
    val json = request("GET", "/search/code?q=$q&per_page=10") ?: return failure("Search failed")
    val items = json.optJSONArray("items") ?: JSONArray()
    val lines = buildList {
      for (i in 0 until items.length()) {
        val item = items.optJSONObject(i) ?: continue
        add(item.optString("path"))
      }
    }
    return GitHubResult(
      true,
      "${json.optInt("total_count")} matches for \"$query\"",
      if (lines.isEmpty()) "No matches." else lines.joinToString("\n"),
    )
  }

  private fun searchRepos(query: String): GitHubResult {
    val q = URLEncoder.encode(query, "UTF-8")
    val json = request("GET", "/search/repositories?q=$q&per_page=8") ?: return failure("Search failed")
    val items = json.optJSONArray("items") ?: JSONArray()
    val lines = buildList {
      for (i in 0 until items.length()) {
        val item = items.optJSONObject(i) ?: continue
        add("${item.optString("full_name")} • ⭐ ${item.optInt("stargazers_count")} • ${item.optString("description", "")}")
      }
    }
    return GitHubResult(true, "Repositories for \"$query\"", lines.joinToString("\n"))
  }

  private fun listIssues(repo: String): GitHubResult {
    val array = requestArray("GET", "/repos/$repo/issues?state=open&per_page=15")
      ?: return failure("Cannot list issues for $repo")
    val lines = buildList {
      for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val pr = item.optJSONObject("pull_request") != null
        add("#${item.optInt("number")} ${if (pr) "[PR] " else ""}${item.optString("title")} • ${item.optString("user")}")
      }
    }
    return GitHubResult(true, "${lines.size} open items", if (lines.isEmpty()) "Nothing open." else lines.joinToString("\n"))
  }

  private fun createIssue(repo: String, title: String, body: String): GitHubResult {
    if (title.isBlank()) return failure("Missing issue title")
    val payload = JSONObject().put("title", title).put("body", body)
    val json = request("POST", "/repos/$repo/issues", payload.toString())
      ?: return failure("Cannot create issue")
    return GitHubResult(true, "Issue #${json.optInt("number")} created", json.optString("html_url"))
  }

  private fun comment(repo: String, numberOrPath: String, body: String): GitHubResult {
    val number = numberOrPath.filter { it.isDigit() }
    if (number.isBlank()) return failure("Missing issue/PR number")
    val payload = JSONObject().put("body", body)
    val json = request("POST", "/repos/$repo/issues/$number/comments", payload.toString())
      ?: return failure("Cannot comment")
    return GitHubResult(true, "Comment posted on #$number", json.optString("html_url"))
  }

  private fun writeFile(repo: String, path: String, content: String, branch: String): GitHubResult {
    if (path.isBlank()) return failure("Missing path")
    val encodedPath = path.trim('/').split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    val existing = request("GET", "/repos/$repo/contents/$encodedPath?ref=$branch")
    val sha = existing?.optString("sha").orEmpty()
    val payload =
      JSONObject()
        .put("message", "chore: update $path via Gemi s3")
        .put("content", Base64.encodeToString(content.toByteArray(), Base64.NO_WRAP))
        .put("branch", branch)
    if (sha.isNotBlank()) payload.put("sha", sha)
    val json = request("PUT", "/repos/$repo/contents/$encodedPath", payload.toString())
      ?: return failure("Cannot write $path (check token scopes and branch)")
    return GitHubResult(
      true,
      "${if (sha.isBlank()) "Created" else "Updated"} $path on $branch",
      json.optJSONObject("commit")?.optString("html_url").orEmpty(),
    )
  }

  private fun request(method: String, endpoint: String, body: String? = null): JSONObject? {
    val raw = call(method, endpoint, body) ?: return null
    return runCatching { JSONObject(raw) }.getOrNull()
  }

  private fun requestArray(method: String, endpoint: String): JSONArray? {
    val raw = call(method, endpoint, null) ?: return null
    return runCatching { JSONArray(raw) }.getOrNull()
  }

  private fun call(method: String, endpoint: String, body: String?): String? {
    val url = URL("https://api.github.com$endpoint")
    val connection = (url.openConnection() as HttpURLConnection).apply {
      requestMethod = method
      connectTimeout = 15_000
      readTimeout = 20_000
      setRequestProperty("Accept", "application/vnd.github+json")
      setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
      setRequestProperty("User-Agent", "Gemi-s3-App")
      if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
      if (body != null) {
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
      }
    }
    try {
      if (body != null) connection.outputStream.use { it.write(body.toByteArray()) }
      val code = connection.responseCode
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (code !in 200..299) throw IOException("HTTP $code: ${text.take(160)}")
      return text
    } finally {
      connection.disconnect()
    }
  }

  private fun failure(message: String) = GitHubResult(false, message, "")
}
