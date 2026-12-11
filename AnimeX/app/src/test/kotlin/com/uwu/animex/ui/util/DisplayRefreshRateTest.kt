package com.uwu.animex.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun pickMode_matchesSameResolutionAndClosestRefreshRate() {
        val exact = DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 90)
        assertEquals(2, exact?.modeId)

        val closest = DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 144)
        assertEquals(3, closest?.modeId)
    }

    @Test
    fun pickMode_returnsNullForAutoOrEmpty() {
        assertNull(DisplayRefreshRate.pickMode(sampleModes, 1080, 2400, 0))
        assertNull(DisplayRefreshRate.pickMode(emptyList(), 1080, 2400, 60))
    }
}
