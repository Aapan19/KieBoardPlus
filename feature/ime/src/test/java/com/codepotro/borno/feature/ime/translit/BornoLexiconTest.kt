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
    fun curatedCommonAndAcademicWordsResolveToBangla() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("obhikorsho", "অভিকর্ষ")
        index.addBanglishMapping("chanchalyokor", "চাঞ্চল্যকর")
        index.addBanglishMapping("madhyakarshon", "মাধ্যাকর্ষণ")
        index.addBanglishMapping("swotosfurto", "স্বতঃস্ফূর্ত")
        index.addBanglishMapping("poriprekkhit", "পরিপ্রেক্ষিত")
        index.addBanglishMapping("bishleshon", "বিশ্লেষণ")

        assertEquals("অভিকর্ষ", index.primary("obhikorsho"))
        assertEquals("চাঞ্চল্যকর", index.primary("chanchalyokor"))
        assertEquals("মাধ্যাকর্ষণ", index.primary("madhyakarshon"))
        assertEquals("স্বতঃস্ফূর্ত", index.primary("swotosfurto"))
        assertEquals("পরিপ্রেক্ষিত", index.primary("poriprekkhit"))
        assertEquals("বিশ্লেষণ", index.primary("bishleshon"))
    }

    @Test
    fun tukitakiAndItsCommonVariantResolveToBangla() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("tukitaki", "টুকিটাকি")
        index.addBanglishMapping("tukitakee", "টুকিটাকি")

        assertEquals("টুকিটাকি", index.primary("tukitaki"))
        assertEquals(listOf("টুকিটাকি"), index.lookup("tukitaki"))
        assertEquals("টুকিটাকি", index.primary("tukitakee"))
    }

    @Test
    fun geographicNamesKeepTheirStandardBanglaFormsAheadOfGenericPhonetics() {
        val index = BornoLexiconIndex()
        index.addBanglishMapping("tangail", "টাঙ্গাইল")
        index.addBanglishMapping("chittagong", "চট্টগ্রাম")
        index.addBanglishMapping("coxsbazar", "কক্সবাজার")
        index.addBanglishMapping("dhaka", "ঢাকা")
        index.addBanglishMapping("bangkok", "ব্যাংকক")
        index.addBanglishMapping("japan", "জাপান")

        // Generic phonetic candidates are added after the geographic dictionary.
        index.addBanglishMapping("tangail", "তাঙ্গাইল")
        index.addBanglishMapping("chittagong", "চিটাগং")

        assertEquals("টাঙ্গাইল", index.primary("tangail"))
        assertEquals("চট্টগ্রাম", index.primary("chittagong"))
        assertEquals("কক্সবাজার", index.primary("coxsbazar"))
        assertEquals("ঢাকা", index.primary("dhaka"))
        assertEquals("ব্যাংকক", index.primary("bangkok"))
        assertEquals("জাপান", index.primary("japan"))
    }

    @Test
    fun mappingParserSkipsCommentsAndMalformedRows() {
        assertNull(BornoLexicon.parseMappingLine("# comment"))
        assertNull(BornoLexicon.parseMappingLine("malformed"))
        assertEquals("ma" to "মা", BornoLexicon.parseMappingLine("ma\tমা"))
    }
}
