package com.linflame.xposedsmscode.ui.screen.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {

    private val body = """
        <!-- lang:zh-CN -->
        ## 4.4
        - 中文说明

        <!-- lang:zh-TW -->
        ## 4.4
        - 繁體說明

        <!-- lang:en -->
        ## 4.4
        - English notes
    """.trimIndent()

    @Test
    fun picksSimplifiedChinese() {
        val text = pickLocalizedSection(body, "zh-CN")
        assertTrue(text.contains("中文说明"))
    }

    @Test
    fun picksTraditionalChinese() {
        val text = pickLocalizedSection(body, "zh-TW")
        assertTrue(text.contains("繁體說明"))
    }

    @Test
    fun picksEnglish() {
        val text = pickLocalizedSection(body, "en")
        assertTrue(text.contains("English notes"))
    }

    @Test
    fun fallsBackToEnglishForUnknownLanguage() {
        val text = pickLocalizedSection(body, "fr")
        assertTrue(text.contains("English notes"))
    }

    @Test
    fun keepsBodyWhenNoMarkers() {
        val plain = "## 4.4\n- only one language"
        assertEquals(plain, pickLocalizedSection(plain, "zh-CN"))
    }

    @Test
    fun languageWithRegionMatchesLanguagePrefix() {
        // localizedReleaseNotes() 会先把 zh-HK 映射成 zh-TW；
        // 纯解析函数本身只做语言前缀匹配，因此这里落到第一段 zh-CN。
        val text = pickLocalizedSection(body, "zh-HK")
        assertTrue(text.contains("中文说明"))
    }
}
