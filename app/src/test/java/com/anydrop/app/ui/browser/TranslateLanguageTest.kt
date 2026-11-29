package com.anydrop.app.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class TranslateLanguageTest {

    @Test
    fun `the phone's language is named the way Google's translator knows it`() {
        assertEquals("ar", PageTweaks.translateLanguage(Locale("ar", "SA")))
        assertEquals("en", PageTweaks.translateLanguage(Locale.US))
        assertEquals("zh-CN", PageTweaks.translateLanguage(Locale.SIMPLIFIED_CHINESE))
        assertEquals("zh-TW", PageTweaks.translateLanguage(Locale.TRADITIONAL_CHINESE))
        assertEquals("zh-TW", PageTweaks.translateLanguage(Locale.forLanguageTag("zh-Hant-HK")))
        assertEquals("id", PageTweaks.translateLanguage(Locale.forLanguageTag("id")))
        assertEquals("tl", PageTweaks.translateLanguage(Locale.forLanguageTag("fil-PH")))
        assertEquals("no", PageTweaks.translateLanguage(Locale.forLanguageTag("nb-NO")))
    }

    @Test
    fun `the page script asks for that language and hides the translator's own bar`() {
        val js = PageTweaks.translateJs("ar")
        assertTrue("document.cookie = 'googtrans=/auto/ar; path=/';" in js)
        assertTrue("&hl=ar'" in js)
        assertTrue("iframe.skiptranslate" in js && "body{top:0!important}" in js)
    }
}
