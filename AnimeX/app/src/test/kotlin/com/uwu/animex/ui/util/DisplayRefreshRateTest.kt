package com.uwu.animex.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayRefreshRateTest {
    private val sampleModes =
        listOf(
            DisplayModeInfo(modeId = 1, width = 1080, height = 2400, refreshRate = 60.0f),
            DisplayModeInfo(modeId = 2, width = 1080, height = 2400, refreshRate = 90.0f),
            DisplayModeInfo(modeId = 3, width = 1080, height = 2400, refreshRate = 120.00001f),
            DisplayModeInfo(modeId = 4, width = 1440, height = 3200, refreshRate = 144.0f),
        )

    @Test
    fun extractSupportedRates_filtersByActiveResolutionAndSorts() {
        val rates = DisplayRefreshRate.extractSupportedRates(sampleModes, activeWidth = 1080, activeHeight = 2400)
        assertEquals(listOf(60, 90, 120), rates)
    }

    @Test
    fun pickMode_matchesHighestModeNotExceedingTarget() {
        val exact = DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 90)
        assertEquals(2, exact?.modeId)

        val capped = DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 100)
        assertEquals(2, capped?.modeId)

        val closest = DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 144)
        assertEquals(3, closest?.modeId)
    }

    @Test
    fun pickMode_returnsNullForAutoOrEmpty() {
        assertNull(DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 0))
        assertNull(DisplayRefreshRate.pickMode(emptyList(), 1080, 2400, 60))
    }

    @Test
    fun shouldOverrideRefreshRate_matchesAppRefreshTypeRules() {
        assertTrue(
            DisplayRefreshRate.shouldOverrideRefreshRate(RefreshRateType.ALWAYS, portrait = false, fullscreen = false),
        )
        assertFalse(
            DisplayRefreshRate.shouldOverrideRefreshRate(RefreshRateType.PORTRAIT, portrait = false, fullscreen = true),
        )
        assertTrue(
            DisplayRefreshRate.shouldOverrideRefreshRate(RefreshRateType.PORTRAIT, portrait = true, fullscreen = false),
        )
        assertFalse(
            DisplayRefreshRate.shouldOverrideRefreshRate(
                RefreshRateType.FULLSCREEN,
                portrait = true,
                fullscreen = false,
            ),
        )
        assertTrue(
            DisplayRefreshRate.shouldOverrideRefreshRate(
                RefreshRateType.FULLSCREEN,
                portrait = false,
                fullscreen = true,
            ),
        )
        assertFalse(
            DisplayRefreshRate.shouldOverrideRefreshRate(
                RefreshRateType.PORTRAIT_FULLSCREEN,
                portrait = false,
                fullscreen = false,
            ),
        )
        assertTrue(
            DisplayRefreshRate.shouldOverrideRefreshRate(
                RefreshRateType.PORTRAIT_FULLSCREEN,
                portrait = true,
                fullscreen = false,
            ),
        )
        assertTrue(
            DisplayRefreshRate.shouldOverrideRefreshRate(
                RefreshRateType.PORTRAIT_FULLSCREEN,
                portrait = false,
                fullscreen = true,
            ),
        )
    }
}
