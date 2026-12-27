package com.music.bitchord.desktop

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.WString
import com.sun.jna.win32.StdCallLibrary

/**
 * Gives Windows one stable identity for this process.
 *
 * Core Audio titles an audio session from the process's AppUserModelID when it has one. Without
 * it the JVM launcher's own identity wins, which is why Lirika appears as "Java(TM) Platform SE
 * binary" in the volume mixer even though the sample stream is entirely ours. The ID has to be
 * set before the first audio client is created, so [install] runs first in `main`.
 */
internal object DesktopAppIdentity {

    private const val APP_ID = "Lirika.Music.Player"

    fun install() {
        if (!DesktopPlatform.isWindows) return
        runCatching {
            val shell = Native.load("shell32", Shell32::class.java)
            val result = shell.SetCurrentProcessExplicitAppUserModelID(WString(APP_ID))
            if (result < 0) {
                DesktopTrackLog.log(
                    "app identity: SetCurrentProcessExplicitAppUserModelID failed " +
                        "(0x${java.lang.Integer.toHexString(result)})",
                )
            }
        }.onFailure { failure ->
            DesktopTrackLog.log("app identity unavailable: ${failure.message}")
        }
    }

    private interface Shell32 : StdCallLibrary {
        fun SetCurrentProcessExplicitAppUserModelID(appId: WString): Int
    }
}
