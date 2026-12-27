package com.music.bitchord.desktop

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DesktopTrackLogTest {
    @Test
    fun oversizedLogMovesToBackupAndSmallLogStays() {
        val dir = Files.createTempDirectory("bitchord-log-test")
        try {
            val log = dir.resolve("desktop.log")
            Files.writeString(log, "small")
            DesktopTrackLog.rotateIfNeeded(log, maxBytes = 100)
            assertEquals("small", Files.readString(log))
            assertFalse(Files.exists(dir.resolve("desktop.log.1")))

            Files.write(dir.resolve("desktop.log.1"), ByteArray(0))
            Files.writeString(log, "x".repeat(200))
            DesktopTrackLog.rotateIfNeeded(log, maxBytes = 100)
            assertFalse(Files.exists(log), "oversized log was not rotated out of the way")
            assertEquals(200L, Files.size(dir.resolve("desktop.log.1")))
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
