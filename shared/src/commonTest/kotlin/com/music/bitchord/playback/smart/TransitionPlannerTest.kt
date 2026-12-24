package com.music.bitchord.playback.smart

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TransitionPlannerTest {
    @Test
    fun standardFadeEndsAtTrackEndAndStartsWhenPlayheadReachesIt() {
        val early = planTransition(currentTime = 100.0, duration = 200.0, fadeSeconds = 5.0)
        assertFalse(early.blocked)
        assertFalse(early.shouldStart)
        assertEquals(TransitionStyle.EQUAL_POWER, early.transitionStyle)
        assertEquals(195.0, early.transitionStart)
        assertEquals(200.0, early.transitionEnd)

        val due = planTransition(currentTime = 195.0, duration = 200.0, fadeSeconds = 5.0)
        assertTrue(due.shouldStart)
        assertEquals("standard", due.reason)
    }

    @Test
    fun fadeIsClampedToRailsAndZeroDurationIsBlocked() {
        val clamped = planTransition(currentTime = 0.0, duration = 200.0, fadeSeconds = 30.0)
        assertEquals(12.0, clamped.fadeSeconds)

        val zero = planTransition(currentTime = 0.0, duration = 0.0, fadeSeconds = 5.0)
        assertTrue(zero.blocked)
        assertEquals("no-duration", zero.reason)
    }
}
