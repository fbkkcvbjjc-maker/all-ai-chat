package com.allai.chat

data class Agent(
    val id: String,
    val name: String,
    val kind: String,      // "openai" | "anthropic" | "gemini"
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val system: String = "",
    val enabled: Boolean = true
)

data class Preset(
    val name: String,
    val kind: String,
    val baseUrl: String,
    val model: String,
    val hint: String
)

object Presets {
    val all = listOf(
        Preset("ChatGPT", "openai", "https://api.openai.com/v1", "gpt-4o-mini", "مفتاح من platform.openai.com"),
        Preset("Claude", "anthropic", "https://api.anthropic.com", "claude-3-5-sonnet-latest", "مفتاح من console.anthropic.com"),
        Preset("Gemini", "gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.0-flash", "مفتاح من aistudio.google.com"),
        Preset("Grok (xAI)", "openai", "https://api.x.ai/v1", "grok-2-latest", "مفتاح من console.x.ai"),
        Preset("DeepSeek", "openai", "https://api.deepseek.com/v1", "deepseek-chat", "مفتاح من platform.deepseek.com"),
        Preset("OpenRouter", "openai", "https://openrouter.ai/api/v1", "openrouter/auto", "مفتاح من openrouter.ai"),
        Preset("Groq", "openai", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile", "مفتاح من console.groq.com"),
        Preset("Mistral", "openai", "https://api.mistral.ai/v1", "mistral-large-latest", "مفتاح من console.mistral.ai"),
        Preset("Ollama (محلي)", "openai", "http://10.0.2.2:11434/v1", "llama3.2", "بدون مفتاح — سيبها فاضية")
    )
}
