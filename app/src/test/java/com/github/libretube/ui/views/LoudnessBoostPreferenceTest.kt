package com.github.libretube.ui.views

import com.github.libretube.ui.views.LoudnessBoostPreference.Companion.NO_LIMIT_POSITION
import com.github.libretube.ui.views.LoudnessBoostPreference.Companion.toPosition
import com.github.libretube.ui.views.LoudnessBoostPreference.Companion.toStoredValue
import org.junit.Assert.assertEquals
import org.junit.Test

class LoudnessBoostPreferenceTest {
    @Test
    fun `places a stored number of dB at that position`() {
        assertEquals(0, toPosition("0"))
        assertEquals(10, toPosition("10"))
        assertEquals(10, toPosition("10.0"))
    }

    @Test
    fun `places an empty or unreadable value at no limit`() {
        assertEquals(NO_LIMIT_POSITION, toPosition(""))
        assertEquals(NO_LIMIT_POSITION, toPosition("loud"))
    }

    @Test
    fun `keeps values outside the slider on it`() {
        assertEquals(20, toPosition("35"))
        assertEquals(0, toPosition("-3"))
    }

    @Test
    fun `stores no limit as an empty value and other positions as dB`() {
        assertEquals("", toStoredValue(NO_LIMIT_POSITION))
        assertEquals("0", toStoredValue(0))
        assertEquals("15", toStoredValue(15))
    }

    @Test
    fun `reads back every position it stores`() {
        for (position in 0..NO_LIMIT_POSITION) {
            assertEquals(position, toPosition(toStoredValue(position)))
        }
    }
}
