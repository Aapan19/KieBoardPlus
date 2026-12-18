package com.codepotro.borno.feature.ime.translate

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Result of one translation request. [engineUsed] tells the UI which engine really answered. */
data class TranslationResult(val text: String, val engineUsed: TranslatorEngine, val fellBack: Boolean = false)

object TranslationManager {

    private fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Picks the engine from settings. Automatic tries the online engines that have a key (when online),
     * and falls back to ML Kit when offline, when no key exists, or when an online call fails.
     */
    suspend fun translate(context: Context, text: String, from: TranslatorLanguage, to: TranslatorLanguage): TranslationResult {
        val settings = TranslatorSettings.get(context)
        val chosen = settings.engine
        return withContext(Dispatchers.IO) {
            when (chosen) {
                TranslatorEngine.ML_KIT -> TranslationResult(MlKitTranslator.translate(text, from, to), TranslatorEngine.ML_KIT)
                TranslatorEngine.AUTOMATIC -> {
                    var online: TranslationResult? = null
                    if (isOnline(context)) {
                        for (engine in TranslatorEngine.onlineEngines) {
                            if (!settings.hasKey(engine)) continue
                            online = runCatching { viaEngine(settings, engine, text, from, to) }.getOrNull()
                            if (online != null) break
                        }
                    }
                    online ?: TranslationResult(MlKitTranslator.translate(text, from, to), TranslatorEngine.ML_KIT, fellBack = true)
                }
                else -> {
                    if (chosen != TranslatorEngine.MYMEMORY && !settings.hasKey(chosen)) throw TranslationException("No API key", TranslationException.Kind.BAD_KEY)
                    viaEngine(settings, chosen, text, from, to)
                }
            }
        }
    }

    /** Tries every key the person added for this engine, one after another, until one works. */
    private fun viaEngine(settings: TranslatorSettings, engine: TranslatorEngine, text: String, from: TranslatorLanguage, to: TranslatorLanguage): TranslationResult {
        var last: TranslationException? = null
        // MyMemory needs no key; its single saved value is only an optional email.
        val keys = if (engine == TranslatorEngine.MYMEMORY) listOf(settings.apiKeys(engine).firstOrNull().orEmpty()) else settings.apiKeys(engine)
        for (key in keys) {
            try {
                val out = OnlineTranslators.translate(engine, key, text, from, to, settings.model(engine), settings.style)
                return TranslationResult(out, engine)
            } catch (e: TranslationException) {
                last = e
                if (e.kind == TranslationException.Kind.NETWORK) break
            }
        }
        throw last ?: TranslationException("No API key", TranslationException.Kind.BAD_KEY)
    }

    suspend fun verifyKey(engine: TranslatorEngine, key: String, model: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { OnlineTranslators.verify(engine, key, model) }
    }

    suspend fun fetchModels(engine: TranslatorEngine, key: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching { OnlineTranslators.listModels(engine, key) }
    }
}
