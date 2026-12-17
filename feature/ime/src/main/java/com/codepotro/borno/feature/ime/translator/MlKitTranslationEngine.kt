package com.codepotro.borno.feature.ime.translator

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions

/**
 * Languages exposed by KieBoard+'s in-keyboard translator.
 *
 * Tags are BCP-47 language tags. ML Kit resolves these tags to its own
 * supported language identifiers, avoiding hard-coded SDK constants.
 */
data class TranslationLanguage(
    val tag: String,
    val displayName: String
)

object TranslationLanguageCatalog {
    val supported: List<TranslationLanguage> = listOf(
        TranslationLanguage("bn", "বাংলা"),
        TranslationLanguage("en", "English"),
        TranslationLanguage("hi", "हिन्दी"),
        TranslationLanguage("ur", "اردو"),
        TranslationLanguage("ar", "العربية"),
        TranslationLanguage("es", "Español"),
        TranslationLanguage("fr", "Français"),
        TranslationLanguage("zh", "中文"),
        TranslationLanguage("fa", "فارسی"),
        TranslationLanguage("tr", "Türkçe"),
        TranslationLanguage("ms", "Bahasa Melayu"),
        TranslationLanguage("de", "Deutsch"),
        TranslationLanguage("fi", "Suomi"),
        TranslationLanguage("ru", "Русский"),
        TranslationLanguage("it", "Italiano"),
        TranslationLanguage("pl", "Polski")
    )

    fun find(tag: String): TranslationLanguage? =
        supported.firstOrNull { it.tag == tag }

    fun toMlKitLanguageCode(tag: String): String? =
        TranslateLanguage.fromLanguageTag(tag)
}

/**
 * On-device translation engine backed by Google ML Kit.
 *
 * Models are downloaded on demand. The caller can explicitly download or
 * remove models from the language-management screen.
 */
class MlKitTranslationEngine {

    private val modelManager: RemoteModelManager
        get() = RemoteModelManager.getInstance()

    fun translate(
        text: String,
        sourceLanguageTag: String,
        targetLanguageTag: String,
        wifiOnlyModelDownload: Boolean = true
    ): Task<String> {
        require(text.isNotBlank()) { "Text to translate must not be blank." }

        val sourceCode = requireNotNull(
            TranslationLanguageCatalog.toMlKitLanguageCode(sourceLanguageTag)
        ) { "Unsupported ML Kit source language: $sourceLanguageTag" }

        val targetCode = requireNotNull(
            TranslationLanguageCatalog.toMlKitLanguageCode(targetLanguageTag)
        ) { "Unsupported ML Kit target language: $targetLanguageTag" }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceCode)
            .setTargetLanguage(targetCode)
            .build()

        val translator: Translator = Translation.getClient(options)
        val conditions = downloadConditions(wifiOnlyModelDownload)

        return translator.downloadModelIfNeeded(conditions)
            .onSuccessTask { translator.translate(text) }
            .addOnCompleteListener { translator.close() }
    }

    fun downloadLanguageModel(
        languageTag: String,
        wifiOnly: Boolean = true
    ): Task<Void> {
        val languageCode = requireNotNull(
            TranslationLanguageCatalog.toMlKitLanguageCode(languageTag)
        ) { "Unsupported ML Kit language: $languageTag" }

        val model = TranslateRemoteModel.Builder(languageCode).build()
        return modelManager.download(model, downloadConditions(wifiOnly))
    }

    fun deleteLanguageModel(languageTag: String): Task<Void> {
        val languageCode = requireNotNull(
            TranslationLanguageCatalog.toMlKitLanguageCode(languageTag)
        ) { "Unsupported ML Kit language: $languageTag" }

        val model = TranslateRemoteModel.Builder(languageCode).build()
        return modelManager.deleteDownloadedModel(model)
    }

    fun getDownloadedLanguageModels(): Task<Set<TranslateRemoteModel>> =
        modelManager.getDownloadedModels(TranslateRemoteModel::class.java)

    private fun downloadConditions(wifiOnly: Boolean): DownloadConditions =
        DownloadConditions.Builder().apply {
            if (wifiOnly) requireWifi()
        }.build()
}
