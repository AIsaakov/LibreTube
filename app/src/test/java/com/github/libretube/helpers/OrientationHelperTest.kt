package com.github.libretube.helpers

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationHelperTest {
    @Test
    fun uprightWithinToleranceOfPortrait() {
        listOf(0, 15, 30, 330, 345, 359).forEach {
            assertTrue("$it°", OrientationHelper.isUpright(it))
        }
    }

    @Test
    fun uprightWithinToleranceOfUpsideDownPortrait() {
        listOf(150, 180, 210).forEach {
            assertTrue("$it°", OrientationHelper.isUpright(it))
        }
    }

    @Test
    fun notUprightWhenTiltedTowardsLandscape() {
        listOf(31, 45, 90, 135, 149, 211, 270, 329).forEach {
            assertFalse("$it°", OrientationHelper.isUpright(it))
        }
    }

    @Test
    fun notUprightWhenLyingFlat() {
        // OrientationEventListener.ORIENTATION_UNKNOWN
        assertFalse(OrientationHelper.isUpright(-1))
    }
}
