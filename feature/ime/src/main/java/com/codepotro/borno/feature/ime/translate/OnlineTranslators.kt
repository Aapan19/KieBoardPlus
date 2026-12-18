package com.codepotro.borno.feature.ime.translate

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

class TranslationException(message: String, val kind: Kind = Kind.OTHER) : Exception(message) {
    enum class Kind { BAD_KEY, NETWORK, QUOTA, OTHER }
}

/** Plain HTTPS calls to the online engines. Blocking: call from a background dispatcher. */
object OnlineTranslators {
    private const val TIMEOUT_MS = 15_000

    fun translate(engine: TranslatorEngine, key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String =
        when (engine) {
            TranslatorEngine.GOOGLE -> google(key, text, from, to)
            TranslatorEngine.GEMINI -> gemini(key, text, from, to)
            TranslatorEngine.CHATGPT -> chatWithFallback("https://api.openai.com/v1", "gpt-4o-mini", Regex("^gpt-[0-9.]+(-mini)?$"), key, text, from, to)
            TranslatorEngine.GROK -> chatWithFallback("https://api.x.ai/v1", "grok-3-mini", Regex("^grok-[0-9.]+(-mini)?(-fast)?$"), key, text, from, to)
            else -> throw TranslationException("Not an online engine")
        }

    /** A tiny real request, used by the "যাচাই করুন" button. Throws on failure. */
    fun verify(engine: TranslatorEngine, key: String) {
        val out = translate(engine, key, "Hello", TranslatorLanguage.ENGLISH, TranslatorLanguage.BANGLA)
        if (out.isBlank()) throw TranslationException("Empty reply")
    }

    fun prompt(text: String, from: TranslatorLanguage, to: TranslatorLanguage): String =
        "Translate the following text from ${from.englishName} to ${to.englishName}. " +
            "Reply with only the translation, nothing else. " +
            (if (to == TranslatorLanguage.BANGLA) "Use Bangladeshi standard Bangla (not West Bengal/Kolkata style). " else "") +
            "Text:\n" + text

    private fun google(key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        val body = JSONObject()
            .put("q", text).put("source", from.code).put("target", to.code).put("format", "text")
        val reply = post("https://translation.googleapis.com/language/translate/v2?key=" + URLEncoder.encode(key, "UTF-8"), body.toString(), emptyMap())
        val translated = JSONObject(reply).getJSONObject("data").getJSONArray("translations").getJSONObject(0).getString("translatedText")
        return unescapeHtml(translated)
    }

    private fun gemini(key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        val body = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt(text, from, to)))))
        )
        val reply = try {
            postGemini(geminiModel ?: "gemini-flash-latest", body.toString(), key)
        } catch (e: TranslationException) {
            // The model name may have been retired. Ask the API which Flash model exists now and retry once.
            if (!e.message.orEmpty().startsWith("HTTP 404")) throw e
            val model = pickGeminiModel(key) ?: throw e
            geminiModel = model
            postGemini(model, body.toString(), key)
        }
        return JSONObject(reply).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
    }

    @Volatile private var geminiModel: String? = null
    private val chatModels = HashMap<String, String>()

    private fun postGemini(model: String, json: String, key: String): String =
        post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent", json, mapOf("x-goog-api-key" to key))

    /** Picks a current stable Flash model that can generate text, e.g. "gemini-3.8-flash". */
    private fun pickGeminiModel(key: String): String? {
        val reply = get("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200", mapOf("x-goog-api-key" to key))
        val models = JSONObject(reply).optJSONArray("models") ?: return null
        val names = ArrayList<String>()
        for (i in 0 until models.length()) {
            val m = models.getJSONObject(i)
            val methods = m.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
            if ("generateContent" !in methods) continue
            names.add(m.getString("name").removePrefix("models/"))
        }
        val bad = listOf("lite", "image", "tts", "live", "audio", "exp", "preview", "thinking", "latest", "vision", "robotics", "computer")
        return names.filter { it.startsWith("gemini-") && "flash" in it && bad.none { b -> b in it } }
            .maxWithOrNull(compareBy({ versionOf(it) }, { it }))
    }

    internal fun versionOf(name: String): Double =
        Regex("gemini-([0-9]+(?:\\.[0-9]+)?)").find(name)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

    private fun chatWithFallback(base: String, defaultModel: String, pattern: Regex, key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        val model = synchronized(chatModels) { chatModels[base] } ?: defaultModel
        return try {
            chat("$base/chat/completions", model, key, text, from, to)
        } catch (e: TranslationException) {
            val msg = e.message.orEmpty()
            if (!(msg.startsWith("HTTP 404") || (msg.startsWith("HTTP 400") && msg.contains("model", true)))) throw e
            val ids = JSONObject(get("$base/models", mapOf("Authorization" to "Bearer $key"))).optJSONArray("data")
            val candidates = ArrayList<String>()
            if (ids != null) for (i in 0 until ids.length()) candidates.add(ids.getJSONObject(i).getString("id"))
            val picked = candidates.filter { pattern.matches(it) }.sortedDescending().firstOrNull() ?: throw e
            synchronized(chatModels) { chatModels[base] = picked }
            chat("$base/chat/completions", picked, key, text, from, to)
        }
    }

    private fun chat(url: String, model: String, key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        val body = JSONObject().put("model", model).put(
            "messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt(text, from, to)))
        )
        val reply = post(url, body.toString(), mapOf("Authorization" to "Bearer $key"))
        return JSONObject(reply).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }

    private fun get(url: String, headers: Map<String, String>): String = post(url, null, headers)

    private fun post(url: String, json: String?, headers: Map<String, String>): String {
        val conn = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = if (json == null) "GET" else "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = json != null
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
        } catch (e: Exception) {
            throw TranslationException("Network error: " + e.javaClass.simpleName + " " + (e.message ?: ""), TranslationException.Kind.NETWORK)
        }
        try {
            if (json != null) conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code in 200..299) return text
            throw TranslationException(
                "HTTP $code " + text.take(160).replace("\n", " "),
                when (code) {
                    400, 401, 403 -> TranslationException.Kind.BAD_KEY
                    429 -> TranslationException.Kind.QUOTA
                    else -> TranslationException.Kind.OTHER
                }
            )
        } catch (e: TranslationException) {
            throw e
        } catch (e: java.io.IOException) {
            throw TranslationException("Network error: " + e.javaClass.simpleName + " " + (e.message ?: ""), TranslationException.Kind.NETWORK)
        } finally {
            conn.disconnect()
        }
    }

    internal fun unescapeHtml(s: String): String =
        s.replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
}
