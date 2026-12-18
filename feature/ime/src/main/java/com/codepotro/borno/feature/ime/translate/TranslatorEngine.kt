package com.codepotro.borno.feature.ime.translate

/** Which engine translates. ML Kit is the default. */
enum class TranslatorEngine(val id: String, val label: String, val needsKey: Boolean) {
    AUTOMATIC("auto", "Automatic", false),
    ML_KIT("mlkit", "ML Kit (Offline)", false),
    GOOGLE("google", "Google Translate API", true),
    GEMINI("gemini", "Gemini", true),
    CHATGPT("chatgpt", "ChatGPT", true),
    GROK("grok", "Grok", true);

    companion object {
        fun fromId(id: String?): TranslatorEngine = values().firstOrNull { it.id == id } ?: ML_KIT
        val onlineEngines: List<TranslatorEngine> = listOf(GEMINI, GOOGLE, CHATGPT, GROK)
    }
}

/** Where the person can get an API key for an engine. */
data class ApiKeyInfo(val engine: TranslatorEngine, val title: String, val keyPageUrl: String, val note: String)

val API_KEY_INFOS: List<ApiKeyInfo> = listOf(
    ApiKeyInfo(TranslatorEngine.GEMINI, "Gemini", "https://aistudio.google.com/apikey", "A free key is available from Google AI Studio."),
    ApiKeyInfo(TranslatorEngine.GOOGLE, "Google Translate API", "https://console.cloud.google.com/apis/library/translate.googleapis.com", "Google Cloud billing may need to be enabled."),
    ApiKeyInfo(TranslatorEngine.CHATGPT, "ChatGPT (OpenAI)", "https://platform.openai.com/api-keys", "A ChatGPT subscription and API billing are separate."),
    ApiKeyInfo(TranslatorEngine.GROK, "Grok (xAI)", "https://console.x.ai", "Get a key from the xAI console.")
)
