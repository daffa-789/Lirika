package com.music.bitchord.desktop

import kotlin.test.Test
import kotlin.test.assertTrue

/** Bitmap eviction now lives inside Coil's MemoryCache; only the shared budget policy belongs here. */
class DesktopArtworkCacheTest {
    @Test
    fun theBudgetStaysBetweenItsFloorAndCeiling() {
        val budget = artworkMemoryBudgetBytes()
        assertTrue(budget in (16L * 1024 * 1024)..(32L * 1024 * 1024), "budget out of bounds: $budget")
    }
}
