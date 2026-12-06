package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ExecutionBridge
import com.example.model.ProjectStack
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

sealed interface AiStreamEvent {
  data class Delta(val accumulatedText: String) : AiStreamEvent

  /** Live reasoning summary streamed by the model when think mode is on. */
  data class Thought(val accumulated: String) : AiStreamEvent

  data class Done(val finalText: String, val usedFallback: Boolean) : AiStreamEvent

  data class Error(val message: String, val isQuotaExhausted: Boolean = false) : AiStreamEvent
}

class GeminiAiRepository {
  private fun systemPromptContent(
    languageCode: String,
    projectName: String,
    stack: ProjectStack,
    bridge: ExecutionBridge,
    workspaceFiles: List<String>,
    searchEnabled: Boolean,
    thinkEnabled: Boolean = false,
    githubRepo: String? = null,
    githubReady: Boolean = false,
  ): Content =
    content {
      text(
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
      )
    }

  private fun buildModel(
    modelName: String,
    thinkingLevel: ThinkingLevel,
    sysInstruction: Content,
    includeThoughts: Boolean = false,
  ): GenerativeModel {
    return Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          thinkingConfig =
            thinkingConfig {
              this.thinkingLevel = thinkingLevel
              this.includeThoughts = includeThoughts
            }
        },
      systemInstruction = sysInstruction,
    )
  }

  private val defaultPrimaryLow by lazy {
    // Kept lazy so Firebase.ai initializes only on active inference
    buildModel(
      PRIMARY_MODEL,
      ThinkingLevel.LOW,
      content { text("You are Gemi s3, a helpful developer assistant.") },
    )
  }

  private val defaultFallback by lazy {
    buildModel(
      FALLBACK_MODEL,
      ThinkingLevel.MINIMAL,
      content { text("You are Gemi s3, a helpful developer assistant.") },
    )
  }

  private fun isTransientFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
        TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private fun isQuotaFailure(e: Exception): Boolean {
    if (e is QuotaExceededException) return true
    val msg = e.message.orEmpty().lowercase()
    return "429" in msg || "quota" in msg || "resource_exhausted" in msg || "rate limit" in msg
  }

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
    modelId: String = PRIMARY_MODEL,
    githubRepo: String? = null,
    githubReady: Boolean = false,
  ): Flow<AiStreamEvent> = channelFlow {
    val sysInstruction =
      systemPromptContent(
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

    // Ensure lazy defaults are touched safely on inference
    defaultPrimaryLow
    defaultFallback

    val chosenModelId =
      when (modelId) {
        "gemini-3.5-flash-lite", "gemini-3.8-flash" -> modelId
        else -> PRIMARY_MODEL
      }
    val primaryThinking =
      when (chosenModelId) {
        "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
        else -> if (thinkEnabled) ThinkingLevel.MEDIUM else ThinkingLevel.LOW
      }
    val primaryModel =
      buildModel(chosenModelId, primaryThinking, sysInstruction, includeThoughts = thinkEnabled)
    val fallbackModel =
      buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sysInstruction, includeThoughts = thinkEnabled)

    val sdkHistory =
      history.takeLast(20).map { (role, msgText) ->
        content(if (role == "model") "model" else "user") { text(msgText) }
      }

    val userTurnContent =
      content("user") {
        if (attachedBitmap != null) {
          image(attachedBitmap)
        }
        text(userPrompt)
      }

    suspend fun streamWithModel(model: GenerativeModel): String {
      val chat = model.startChat(history = sdkHistory)
      val acc = StringBuilder()
      val thoughts = StringBuilder()
      chat.sendMessageStream(userTurnContent).collect { chunk ->
        if (thinkEnabled) {
          val thought = chunk.thoughtSummary
          if (!thought.isNullOrBlank()) {
            thoughts.append(thought)
            send(AiStreamEvent.Thought(thoughts.toString()))
          }
        }
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          acc.append(delta)
          send(AiStreamEvent.Delta(acc.toString()))
        }
      }
      return acc.toString()
    }

    var usedFallback = false
    try {
      var primaryText: String? = null
      var lastTransient: Exception? = null

      // Primary attempt with brief exponential backoff on transient 429/503 within 25s
      try {
        primaryText =
          withTimeout(PRIMARY_TIMEOUT_MS) {
            var attempt = 0
            var result: String? = null
            while (attempt < 2 && result == null) {
              try {
                result = streamWithModel(primaryModel)
              } catch (e: CancellationException) {
                throw e
              } catch (e: Exception) {
                if (!isTransientFailure(e) || attempt >= 1) throw e
                lastTransient = e
                val jitter = Random.nextLong(250L, 650L)
                delay(900L + jitter)
              }
              attempt++
            }
            result.orEmpty()
          }
      } catch (e: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        lastTransient = e
        Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (!isTransientFailure(e)) {
          throw e
        }
        lastTransient = e
        Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
      }

      val finalText =
        if (!primaryText.isNullOrBlank()) {
          primaryText
        } else {
          usedFallback = true
          withTimeout(FALLBACK_TIMEOUT_MS) {
            streamWithModel(fallbackModel)
          }
        }

      if (finalText.isBlank()) {
        send(
          AiStreamEvent.Error(
            message = lastTransient?.localizedMessage ?: "Model returned an empty response.",
            isQuotaExhausted = lastTransient?.let { isQuotaFailure(it) } ?: false,
          )
        )
      } else {
        send(AiStreamEvent.Done(finalText = finalText, usedFallback = usedFallback))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Gemini generation timed out after fallback", e)
      send(AiStreamEvent.Error("Generation timed out. Please try again."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini generation failed", e)
      val quotaHit = isQuotaFailure(e)
      val msg =
        if (quotaHit) quotaExhaustedFallbackMsg
        else (e.localizedMessage ?: "Gemini request failed.")
      send(AiStreamEvent.Error(message = msg, isQuotaExhausted = quotaHit))
    }
  }
}
