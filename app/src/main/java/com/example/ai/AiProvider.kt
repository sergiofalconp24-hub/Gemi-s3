package com.example.ai

/**
 * Every model backend the app can talk to.
 *
 * [geminiFirebase] is the default: it runs on Firebase AI Logic, so it needs no user API key.
 * [freeKeyless] points at a public OpenAI-compatible gateway that answers anonymous requests,
 * which is what makes the app usable right after install with zero configuration and zero cost.
 * The remaining entries are opt-in: the user pastes their own key in Settings and the request
 * goes straight from the device to that vendor.
 */
enum class AiProvider(
  val id: String,
  val label: String,
  val baseUrl: String,
  val defaultModel: String,
  val needsKey: Boolean,
  val free: Boolean,
  val hint: String,
) {
  geminiFirebase(
    id = "gemini",
    label = "Gemini (Firebase)",
    baseUrl = "",
    defaultModel = "gemini-4-hydrogen",
    needsKey = false,
    free = true,
    hint = "Incluido. Sin clave, sin límites de configuración.",
  ),
  freeKeyless(
    id = "free",
    label = "Gratis sin clave",
    baseUrl = "https://text.pollinations.ai/openai",
    defaultModel = "openai-fast",
    needsKey = false,
    free = true,
    hint = "Funciona al instalar. No pide cuenta ni API key.",
  ),
  openai(
    id = "openai",
    label = "OpenAI (ChatGPT)",
    baseUrl = "https://api.openai.com/v1",
    defaultModel = "gpt-4o-mini",
    needsKey = true,
    free = false,
    hint = "Necesita una API key de platform.openai.com.",
  ),
  deepseek(
    id = "deepseek",
    label = "DeepSeek",
    baseUrl = "https://api.deepseek.com/v1",
    defaultModel = "deepseek-chat",
    needsKey = true,
    free = false,
    hint = "API key de platform.deepseek.com. Muestra su razonamiento.",
  ),
  grok(
    id = "grok",
    label = "Grok (xAI)",
    baseUrl = "https://api.x.ai/v1",
    defaultModel = "grok-4",
    needsKey = true,
    free = false,
    hint = "API key de console.x.ai.",
  ),
  perplexity(
    id = "perplexity",
    label = "Perplexity (búsqueda)",
    baseUrl = "https://api.perplexity.ai",
    defaultModel = "sonar-pro",
    needsKey = true,
    free = false,
    hint = "API key de perplexity.ai. Responde con fuentes web actuales.",
  ),
  openrouter(
    id = "openrouter",
    label = "OpenRouter",
    baseUrl = "https://openrouter.ai/api/v1",
    defaultModel = "deepseek/deepseek-chat",
    needsKey = true,
    free = false,
    hint = "Una key para cientos de modelos, incluidos los :free.",
  ),
  ollama(
    id = "ollama",
    label = "Ollama (local)",
    baseUrl = "http://127.0.0.1:11434/v1",
    defaultModel = "llama3.1",
    needsKey = false,
    free = true,
    hint = "Modelo en tu propio equipo o servidor. Sin clave.",
  ),
  ;

  val usesFirebase: Boolean get() = this == geminiFirebase

  /** True when the provider returns a separate reasoning stream we can show in the thinking panel. */
  val exposesReasoning: Boolean
    get() = this == freeKeyless || this == deepseek || this == openrouter || this == ollama

  companion object {
    fun fromId(raw: String?): AiProvider =
      entries.firstOrNull { it.id == raw } ?: geminiFirebase

    /** Providers shown in the picker, in the order a new user should read them. */
    fun picker(): List<AiProvider> = entries
  }
}
