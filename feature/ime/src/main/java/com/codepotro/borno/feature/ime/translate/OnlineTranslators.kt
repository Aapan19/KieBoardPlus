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
            TranslatorEngine.CHATGPT -> chat("https://api.openai.com/v1/chat/completions", "gpt-4o-mini", key, text, from, to)
            TranslatorEngine.GROK -> chat("https://api.x.ai/v1/chat/completions", "grok-3-mini", key, text, from, to)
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
        val reply = post(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent",
            body.toString(), mapOf("x-goog-api-key" to key)
        )
        return JSONObject(reply).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text").trim()
    }

    private fun chat(url: String, model: String, key: String, text: String, from: TranslatorLanguage, to: TranslatorLanguage): String {
        val body = JSONObject().put("model", model).put(
            "messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt(text, from, to)))
        )
        val reply = post(url, body.toString(), mapOf("Authorization" to "Bearer $key"))
        return JSONObject(reply).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }

    private fun post(url: String, json: String, headers: Map<String, String>): String {
        val conn = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
        } catch (e: Exception) {
            throw TranslationException("Network error: " + e.javaClass.simpleName + " " + (e.message ?: ""), TranslationException.Kind.NETWORK)
        }
        try {
            conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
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
