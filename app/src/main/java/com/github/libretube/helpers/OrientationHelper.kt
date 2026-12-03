package com.github.libretube.helpers

object OrientationHelper {
    private const val UPRIGHT_TOLERANCE_DEGREES = 30

    /**
     * Whether the device is held upright, in portrait or upside-down portrait, given its tilt as
     * reported by [android.view.OrientationEventListener.onOrientationChanged].
     *
     * A device lying flat reports [android.view.OrientationEventListener.ORIENTATION_UNKNOWN]
     * (a negative value), which doesn't count as upright.
     */
    fun isUpright(degrees: Int): Boolean {
        if (degrees < 0) return false

        val fromPortrait = degrees % 180
        return fromPortrait <= UPRIGHT_TOLERANCE_DEGREES ||
            fromPortrait >= 180 - UPRIGHT_TOLERANCE_DEGREES
    }
}
