package com.codepotro.borno.feature.ime.translator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TranslationLanguageCatalogTest {

    @Test
    fun exposesAllSixteenRequestedLanguages() {
        assertEquals(16, TranslationLanguageCatalog.supported.size)
    }

    @Test
    fun everyLanguageHasAUniqueTagAndNonBlankName() {
        val languages = TranslationLanguageCatalog.supported

        assertEquals(languages.size, languages.map { it.tag }.toSet().size)
        languages.forEach { language ->
            assertNotNull(language.tag)
            assertEquals(true, language.tag.isNotBlank())
            assertEquals(true, language.displayName.isNotBlank())
        }
    }

    @Test
    fun includesBanglaEnglishHindiAndUrdu() {
        val tags = TranslationLanguageCatalog.supported.map { it.tag }.toSet()

        assertEquals(true, "bn" in tags)
        assertEquals(true, "en" in tags)
        assertEquals(true, "hi" in tags)
        assertEquals(true, "ur" in tags)
    }
}
