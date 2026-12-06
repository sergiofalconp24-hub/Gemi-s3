package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceController(context: Context) {
  private val appContext = context.applicationContext
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var speechRecognizer: SpeechRecognizer? = null

  init {
    tts =
      TextToSpeech(appContext) { status ->
        ttsReady = (status == TextToSpeech.SUCCESS)
      }
  }

  fun speak(text: String, languageCode: String, muted: Boolean) {
    if (muted || !ttsReady || text.isBlank()) return
    val locale = if (languageCode == "es") Locale("es", "ES") else Locale.US
    tts?.language = locale
    tts?.speak(text.take(1200), TextToSpeech.QUEUE_FLUSH, null, "gemi_tts_${System.currentTimeMillis()}")
  }

  fun stopSpeaking() {
    tts?.stop()
  }

  fun startListening(
    languageCode: String,
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
      onError(
        if (languageCode == "es") "Reconocimiento de voz no disponible en este dispositivo."
        else "Speech recognition is not available on this device."
      )
      return
    }
    speechRecognizer?.destroy()
    val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
    speechRecognizer = recognizer

    recognizer.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
          onError("Speech recognition code $error")
        }

        override fun onResults(results: Bundle?) {
          val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val text = list?.firstOrNull().orEmpty()
          onFinal(text)
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val text = list?.firstOrNull().orEmpty()
          if (text.isNotBlank()) onPartial(text)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      }
    )

    val localeTag = if (languageCode == "es") "es-ES" else "en-US"
    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      }
    recognizer.startListening(intent)
  }

  fun stopListening() {
    try {
      speechRecognizer?.stopListening()
    } catch (_: Exception) {
    }
  }

  fun release() {
    try {
      speechRecognizer?.destroy()
    } catch (_: Exception) {
    }
    speechRecognizer = null
    try {
      tts?.stop()
      tts?.shutdown()
    } catch (_: Exception) {
    }
    tts = null
  }
}
