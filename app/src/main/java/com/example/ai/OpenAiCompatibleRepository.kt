package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ExecutionBridge
import com.example.model.ProjectStack
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "OpenAiCompat"
private const val CONNECT_TIMEOUT_MS = 20_000
private const val READ_TIMEOUT_MS = 90_000

/**
 * Streams a chat turn from any OpenAI-compatible `/chat/completions` endpoint.
 *
 * Covers the free keyless gateway, OpenAI, DeepSeek, xAI Grok, Perplexity, OpenRouter and a local
 * Ollama instance with a single implementation, so adding a provider later is just an enum entry.
 * Reasoning text (`reasoning_content` / `reasoning`) is forwarded as [AiStreamEvent.Thought] to feed
 * the existing thinking panel, and Perplexity citations are appended to the final answer.
 */
class OpenAiCompatibleRepository {

  fun streamChatTurn(
    history: List<Pair<String, String>>,
    userPrompt: String,
    attachedBitmap: Bitmap?,
    languageCode: String,
    projectName: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
    workspaceFiles: List<String>,
    thinkEnabled: Boolean,
    searchEnabled: Boolean,
    quotaExhaustedFallbackMsg: String,
    modelId: String,
    provider: AiProvider,
    apiKey: String?,
    baseUrlOverride: String? = null,
    githubRepo: String? = null,
    githubReady: Boolean = false,
  ): Flow<AiStreamEvent> = channelFlow {
    val systemText =
      GemiPrompts.systemText(
        languageCode = languageCode,
        projectName = projectName,
        stack = stack,
        bridge = bridge,
        workspaceFiles = workspaceFiles,
        searchEnabled = searchEnabled,
        thinkEnabled = thinkEnabled,
        githubRepo = githubRepo,
        githubReady = githubReady,
      )

    val endpoint = buildEndpoint(provider, baseUrlOverride)
    val body = buildRequestBody(systemText, history, userPrompt, modelId, provider, thinkEnabled)

    try {
      val (status, stream, errorStream) =
        withContext(Dispatchers.IO) { openConnection(endpoint, provider, apiKey, body) }

      if (status !in 200..299) {
        val raw = withContext(Dispatchers.IO) { readAll(errorStream) }
        val friendly = friendlyError(status, raw, provider)
        send(AiStreamEvent.Error(friendly, isQuotaExhausted = status == 429))
        return@channelFlow
      }

      var acc = ""
      val thoughts = StringBuilder()
      val citations = LinkedHashSet<String>()
      val reply = StringBuilder()

      withContext(Dispatchers.IO) {
        stream?.use { reader ->
          while (true) {
            ensureActive()
            val line = reader.readLine() ?: break
            if (line.isBlank() || !line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload == "[DONE]") break
            val parsed = runCatching { JSONObject(payload) }.getOrNull() ?: continue

            collectCitations(parsed, citations)

            val choice = parsed.optJSONArray("choices")?.optJSONObject(0) ?: continue
            val delta = choice.optJSONObject("delta") ?: choice.optJSONObject("message")

            val reasoning =
              delta?.optString("reasoning_content").orEmpty().ifBlank { delta?.optString("reasoning").orEmpty() }
            if (reasoning.isNotBlank()) {
              thoughts.append(reasoning)
              send(AiStreamEvent.Thought(thoughts.toString()))
            }

            val content = delta?.optString("content").orEmpty()
            if (content.isNotEmpty()) {
              reply.append(content)
              acc = reply.toString()
              send(AiStreamEvent.Delta(acc))
            }
          }
        }
      }

      var finalText = reply.toString()
      if (finalText.isBlank()) {
        // Some gateways answer without streaming deltas; fall back to a non-stream retry.
        finalText = retryWithoutStream(endpoint, provider, apiKey, buildRequestBody(systemText, history, userPrompt, modelId, provider, false))
        if (finalText.isNotBlank()) send(AiStreamEvent.Delta(finalText))
      }
      if (citations.isNotEmpty()) {
        finalText = finalText.trimEnd() + "\n\n" + citations.joinToString("\n") { "- $it" }
        send(AiStreamEvent.Delta(finalText))
      }
      if (thoughts.isNotEmpty()) send(AiStreamEvent.Thought(thoughts.toString()))
      send(AiStreamEvent.Done(finalText, usedFallback = false))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "stream failed on ${provider.id}", e)
      send(AiStreamEvent.Error(humanError(e, provider)))
    }
  }.flowOn(Dispatchers.IO)

  private fun collectCitations(obj: JSONObject, into: MutableSet<String>) {
    val array =
      obj.optJSONArray("citations")
        ?: obj.optJSONArray("search_results")
        ?: obj.optJSONArray("choices")?.optJSONObject(0)?.optJSONArray("citations")
    if (array == null) return
    for (i in 0 until array.length()) {
      val item = array.opt(i)
      when (item) {
        is String -> if (item.startsWith("http")) into.add(item)
        is JSONObject -> {
          val url = item.optString("url").ifBlank { item.optString("link") }
          if (url.startsWith("http")) into.add(url)
        }
      }
    }
  }

  private fun buildEndpoint(provider: AiProvider, override: String?): String {
    val raw = override?.trim().orEmpty().ifBlank { provider.baseUrl }
    val clean = raw.trimEnd('/')
    return if (clean.endsWith("/chat/completions")) clean else "$clean/chat/completions"
  }

  private fun buildRequestBody(
    systemText: String,
    history: List<Pair<String, String>>,
    userPrompt: String,
    modelId: String,
    provider: AiProvider,
    stream: Boolean,
  ): String {
    val messages = JSONArray()
    messages.put(JSONObject().put("role", "system").put("content", systemText))
    history.takeLast(18).forEach { (role, text) ->
      val mapped = if (role == "model" || role == "assistant") "assistant" else "user"
      messages.put(JSONObject().put("role", mapped).put("content", text))
    }
    messages.put(JSONObject().put("role", "user").put("content", userPrompt))

    val body =
      JSONObject()
        .put("model", modelId.ifBlank { provider.defaultModel })
        .put("messages", messages)
        .put("stream", stream)
    if (provider == AiProvider.perplexity) {
      body.put("temperature", 0.2)
    } else {
      body.put("temperature", 0.7)
    }
    return body.toString()
  }

  private fun openConnection(
    endpoint: String,
    provider: AiProvider,
    apiKey: String?,
    body: String,
  ): Triple<Int, BufferedReader?, java.io.InputStream?> {
    val conn = URL(endpoint).openConnection() as HttpURLConnection
    conn.requestMethod = "POST"
    conn.connectTimeout = CONNECT_TIMEOUT_MS
    conn.readTimeout = READ_TIMEOUT_MS
    conn.doOutput = true
    conn.setRequestProperty("Content-Type", "application/json")
    conn.setRequestProperty("Accept", "text/event-stream")
    conn.setRequestProperty("User-Agent", "Gemi-s3-App")
    val key = apiKey?.trim().orEmpty()
    if (key.isNotEmpty()) {
      conn.setRequestProperty("Authorization", "Bearer $key")
      conn.setRequestProperty("X-API-Key", key)
    }
    if (provider == AiProvider.openrouter) {
      conn.setRequestProperty("HTTP-Referer", "https://github.com/sergiofalconp24-hub/Gemi-s3")
      conn.setRequestProperty("X-Title", "Gemi s3")
    }
    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    val status = conn.responseCode
    val stream = if (status in 200..299) conn.inputStream else null
    val error = if (status in 200..299) null else conn.errorStream
    return Triple(
      status,
      stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)) },
      error,
    )
  }

  private fun readAll(input: java.io.InputStream?): String {
    if (input == null) return ""
    return runCatching { input.bufferedReader().use { it.readText() } }.getOrDefault("")
  }

  private fun retryWithoutStream(
    endpoint: String,
    provider: AiProvider,
    apiKey: String?,
    body: String,
  ): String {
    val conn = URL(endpoint).openConnection() as HttpURLConnection
    conn.requestMethod = "POST"
    conn.connectTimeout = CONNECT_TIMEOUT_MS
    conn.readTimeout = READ_TIMEOUT_MS
    conn.doOutput = true
    conn.setRequestProperty("Content-Type", "application/json")
    conn.setRequestProperty("User-Agent", "Gemi-s3-App")
    val key = apiKey?.trim().orEmpty()
    if (key.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $key")
    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    if (conn.responseCode !in 200..299) return ""
    val raw = conn.inputStream.bufferedReader().use { it.readText() }
    val json = runCatching { JSONObject(raw) }.getOrNull() ?: return ""
    return json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
      ?.optString("content")
      .orEmpty()
  }

  private fun friendlyError(status: Int, raw: String, provider: AiProvider): String {
    val detail = extractMessage(raw)
    return when {
      status == 401 || status == 403 ->
        "La clave de ${provider.label} no es válida o no tiene permisos. Revísala en Ajustes > Proveedor de IA."
      status == 404 -> "El modelo o la URL de ${provider.label} no existe. Comprueba el modelo y la URL base."
      status == 429 -> "Límite de peticiones alcanzado en ${provider.label}. Espera un momento o cambia de proveedor."
      status >= 500 -> "El servidor de ${provider.label} falló ($status). Puedes reintentar o usar otro proveedor."
      detail.isNotBlank() -> "$detail"
      else -> "Error $status al conectar con ${provider.label}."
    }
  }

  private fun extractMessage(raw: String): String =
    runCatching {
        val json = JSONObject(raw)
        val err = json.optJSONObject("error")
        err?.optString("message").orEmpty().ifBlank { json.optString("message") }
      }
      .getOrDefault("")

  private fun humanError(e: Exception, provider: AiProvider): String =
    when (e) {
      is UnknownHostException -> "Sin conexión a internet para alcanzar ${provider.label}."
      is SSLException -> "No se pudo establecer una conexión segura con ${provider.label}."
      is java.net.SocketTimeoutException -> "${provider.label} tardó demasiado en responder."
      else -> "No se pudo consultar ${provider.label}: ${e.message ?: e::class.java.simpleName}"
    }
}
