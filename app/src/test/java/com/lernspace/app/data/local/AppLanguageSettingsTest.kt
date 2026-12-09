package com.lernspace.app.data.local

import com.lernspace.app.core.i18n.l10nText
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageSettingsTest {

    @Test
    fun appLanguageProvidesEnglishAndIndonesian() {
        val entries = AppLanguage.entries
        assertEquals(2, entries.size)
        assertEquals("en", AppLanguage.ENGLISH.code)
        assertEquals("id", AppLanguage.INDONESIAN.code)
        assertEquals("English", AppLanguage.ENGLISH.nativeTitle)
        assertEquals("Bahasa Indonesia", AppLanguage.INDONESIAN.nativeTitle)
    }

    @Test
    fun l10nTextSelectsExpectedTranslation() {
        assertEquals("Settings", l10nText(AppLanguage.ENGLISH, "Settings", "Pengaturan"))
        assertEquals("Pengaturan", l10nText(AppLanguage.INDONESIAN, "Settings", "Pengaturan"))
    }
}
