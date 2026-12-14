package com.codepotro.borno.feature.ime.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BornoLexiconTest {
    @Test
    fun banglishVariantsKeepAllTargetsInSourcePriorityOrder() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("mata", "মাটা")
        index.addBanglishMapping("mata", "মাতা")
        index.addBanglishMapping("mata", "মাটা")

        assertEquals(listOf("মাটা", "মাতা"), index.lookup("mata"))
        assertEquals("মাটা", index.primary("mata"))
    }

    @Test
    fun banglishLookupPreservesCaseSensitiveSpellings() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("maTi", "মাটি")
        index.addBanglishMapping("mati", "মাতি")

        assertEquals(listOf("মাটি"), index.lookup("maTi"))
        assertEquals(listOf("মাতি"), index.lookup("mati"))
        assertEquals(emptyList<String>(), index.lookup("MATI"))
    }

    @Test
    fun sentenceCapitalizationOnlyChangesTheFirstBanglishCharacter() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("mata", "মাটা")
        index.addBanglishMapping("maTi", "মাটি")

        assertEquals(listOf("মাটা"), index.lookup("Mata"))
        assertEquals(listOf("মাটি"), index.lookup("maTi"))
    }

    @Test
    fun englishPronunciationLookupIgnoresEnglishLetterCase() {
        val index = BornoLexiconIndex()
        index.addEnglishPronunciation("about", "অ্যাবাউট")

        assertEquals(listOf("অ্যাবাউট"), index.lookup("about"))
        assertEquals(listOf("অ্যাবাউট"), index.lookup("ABOUT"))
        assertEquals("অ্যাবাউট", index.primary("ABOUT"))
    }

    @Test
    fun banglishResultsArePrioritizedBeforeEnglishPronunciation() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("computer", "কম্পিউটার")
        index.addEnglishPronunciation("computer", "কম্পিউটার উচ্চারণ")

        assertEquals(listOf("কম্পিউটার", "কম্পিউটার উচ্চারণ"), index.lookup("computer"))
    }

    @Test
    fun shortEnglishWordsDoNotOverrideCorePhoneticKeys() {
        val index = BornoLexiconIndex()
        index.addEnglishPronunciation("a", "এ")

        assertNull(index.primary("a"))
        assertEquals(emptyList<String>(), index.lookup("a"))
        assertEquals("এ", index.englishPronunciation("a"))
    }

    @Test
    fun mappingParserSkipsCommentsAndMalformedRows() {
        assertNull(BornoLexicon.parseMappingLine("# comment"))
        assertNull(BornoLexicon.parseMappingLine("malformed"))
        assertEquals("ma" to "মা", BornoLexicon.parseMappingLine("ma\tমা"))
    }
}
