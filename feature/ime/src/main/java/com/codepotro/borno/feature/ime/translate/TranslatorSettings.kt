package com.codepotro.borno.feature.ime.translate

import android.content.Context
import android.content.SharedPreferences

/**
 * Stores the translator choices and API keys on the phone only (private app storage).
 * Keys are never logged and never leave the phone except in the request to the engine the person chose.
 */
class TranslatorSettings private constructor(private val prefs: SharedPreferences) {

    var engine: TranslatorEngine
        get() = TranslatorEngine.fromId(prefs.getString(KEY_ENGINE, null))
        set(value) = prefs.edit().putString(KEY_ENGINE, value.id).apply()

    var source: TranslatorLanguage
        get() = TranslatorLanguage.fromCode(prefs.getString(KEY_SOURCE, null), TranslatorLanguage.BANGLA)
        set(value) = prefs.edit().putString(KEY_SOURCE, value.code).apply()

    var target: TranslatorLanguage
        get() = TranslatorLanguage.fromCode(prefs.getString(KEY_TARGET, null), TranslatorLanguage.ENGLISH)
        set(value) = prefs.edit().putString(KEY_TARGET, value.code).apply()

    fun apiKey(engine: TranslatorEngine): String = prefs.getString(KEY_PREFIX + engine.id, "").orEmpty()

    fun setApiKey(engine: TranslatorEngine, key: String) {
        prefs.edit().putString(KEY_PREFIX + engine.id, key.trim()).remove(VERIFIED_PREFIX + engine.id).apply()
    }

    fun hasKey(engine: TranslatorEngine): Boolean = apiKey(engine).isNotBlank()

    fun isVerified(engine: TranslatorEngine): Boolean = prefs.getBoolean(VERIFIED_PREFIX + engine.id, false)

    fun setVerified(engine: TranslatorEngine, verified: Boolean) {
        prefs.edit().putBoolean(VERIFIED_PREFIX + engine.id, verified).apply()
    }

    /** True when at least one online engine has a key, which Automatic mode needs. */
    fun anyKeyPresent(): Boolean = TranslatorEngine.onlineEngines.any { hasKey(it) }

    companion object {
        private const val KEY_ENGINE = "engine"
        private const val KEY_SOURCE = "source"
        private const val KEY_TARGET = "target"
        private const val KEY_PREFIX = "key_"
        private const val VERIFIED_PREFIX = "verified_"

        @Volatile private var instance: TranslatorSettings? = null

        fun get(context: Context): TranslatorSettings = instance ?: synchronized(this) {
            instance ?: TranslatorSettings(
                context.applicationContext.getSharedPreferences("kiebord_translator", Context.MODE_PRIVATE)
            ).also { instance = it }
        }
    }
}
