package com.uwu.animex.data.local

import com.uwu.animex.R
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    private val enStrings =
        mapOf(
            R.string.str_status_ongoing to "Ongoing",
            R.string.str_status_finished to "Finished",
            R.string.str_status_upcoming to "Upcoming",
            R.string.str_monday to "MONDAY",
            R.string.str_saturday to "SATURDAY",
            R.string.str_random to "Random",
            R.string.str_schedule_new_badge to "new !!",
            R.string.str_unit_day_short to "d",
            R.string.str_unit_hour_short to "h",
            R.string.str_unit_min_short to "m",
            R.string.str_unit_sec_short to "s",
            R.string.str_type_movie to "Movie",
            R.string.str_type_series to "Series",
            R.string.str_type_special to "Special",
            R.string.str_season_spring to "Spring",
            R.string.str_season to "Season",
            R.string.str_unit_hr_word to "hr",
            R.string.str_unit_min_word to "min",
        )

    private val idStrings =
        mapOf(
            R.string.str_status_ongoing to "Sedang tayang",
            R.string.str_status_finished to "Tamat",
            R.string.str_status_upcoming to "Belum tayang",
            R.string.str_monday to "SENIN",
            R.string.str_saturday to "SABTU",
            R.string.str_random to "Acak",
            R.string.str_schedule_new_badge to "baru !!",
            R.string.str_unit_day_short to "h",
            R.string.str_unit_hour_short to "j",
            R.string.str_unit_min_short to "m",
            R.string.str_unit_sec_short to "d",
            R.string.str_type_movie to "Film",
            R.string.str_type_series to "Serial",
            R.string.str_type_special to "Spesial",
            R.string.str_season_spring to "Semi",
            R.string.str_season to "Musim",
            R.string.str_unit_hr_word to "jam",
            R.string.str_unit_min_word to "menit",
        )

    private fun resolveEn(id: Int): String = enStrings[id].orEmpty()

    private fun resolveId(id: Int): String = idStrings[id].orEmpty()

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

    @Test
    fun mapsAiringStatusesAndFallsBackCleanly() {
        assertEquals("Ongoing", AppStrings.airingStatus("ONGOING", ::resolveEn))
        assertEquals("Sedang tayang", AppStrings.airingStatus("ONGOING", ::resolveId))
        assertEquals("Finished", AppStrings.airingStatus("FINISHED", ::resolveEn))
        assertEquals("Tamat", AppStrings.airingStatus("FINISHED", ::resolveId))
        assertEquals("Upcoming", AppStrings.airingStatus("WAITING", ::resolveEn))
        assertEquals("Belum tayang", AppStrings.airingStatus("WAITING", ::resolveId))
        assertEquals("CustomStatus", AppStrings.airingStatus("CustomStatus", ::resolveEn))
    }

    @Test
    fun mapsScheduleDaysAndCountdownTimes() {
        assertEquals("Monday", AppStrings.dayName("SENIN", ::resolveEn))
        assertEquals("Senin", AppStrings.dayName("SENIN", ::resolveId))
        assertEquals("Random", AppStrings.dayName("RANDOM", ::resolveEn))
        assertEquals("Acak", AppStrings.dayName("RANDOM", ::resolveId))

        assertEquals("16h 4m", AppStrings.scheduleTime("16j 4m", ::resolveEn))
        assertEquals("16j 4m", AppStrings.scheduleTime("16j 4m", ::resolveId))
        assertEquals("2d 5h", AppStrings.scheduleTime("2h 5j", ::resolveEn))
        assertEquals("new !!", AppStrings.scheduleTime("new !!", ::resolveEn))
        assertEquals("baru !!", AppStrings.scheduleTime("new !!", ::resolveId))
    }

    @Test
    fun mapsAnimeTypesSeasonsAndDurations() {
        assertEquals("Movie", AppStrings.animeType("MOVIE", ::resolveEn))
        assertEquals("Film", AppStrings.animeType("MOVIE", ::resolveId))
        assertEquals("Serial", AppStrings.animeType("SERIES", ::resolveId))
        assertEquals("Spesial", AppStrings.animeType("SPECIAL", ::resolveId))
        assertEquals("Live Action", AppStrings.animeType("LIVE ACTION", ::resolveId))
        assertEquals("OVA", AppStrings.animeType("OVA", ::resolveId))

        assertEquals("Semi 2026", AppStrings.animeSeason("Spring 2026", ::resolveId))
        assertEquals("Musim 2", AppStrings.animeSeason("Season 2", ::resolveId))
        assertEquals("Season 2", AppStrings.animeSeason("Season 2", ::resolveEn))

        assertEquals("1 jam 50 menit", AppStrings.animeDuration("1 hr 50 min", ::resolveId))
        assertEquals("24 min", AppStrings.animeDuration("24 menit", ::resolveEn))
    }
}
