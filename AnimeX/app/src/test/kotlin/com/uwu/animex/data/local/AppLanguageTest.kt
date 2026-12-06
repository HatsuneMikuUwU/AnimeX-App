package com.uwu.animex.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun parsesLanguageTagsAndLegacyIndonesianCode() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("   "))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("EN_gb"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("id"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("id-ID"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("in"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("in_ID"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("ja-JP"))
    }

    @Test
    fun parsesEnumNamesSafely() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromName(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromName("unknown"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromName("SYSTEM"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromName("ENGLISH"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromName("indonesian"))
    }
}
