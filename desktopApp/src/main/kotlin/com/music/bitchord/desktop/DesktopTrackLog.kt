package com.music.bitchord.desktop

import java.io.BufferedWriter
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** The few lines a resolve has to say about itself. */
internal object DesktopTrackLog {

    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
    private const val MAX_LOG_BYTES = 1_000_000L

    /** `$XDG_STATE_HOME/bitchord/desktop.log`, or the usual default under $HOME. */
    private val file: Path? by lazy {
        runCatching {
            val state = System.getenv("XDG_STATE_HOME")?.takeIf { it.isNotBlank() }
                ?: "${System.getProperty("user.home")}/.local/state"
            val directory = Path.of(state, "bitchord")
            Files.createDirectories(directory)
            directory.resolve("desktop.log")
        }.getOrNull()
    }

    // Bounded queue so a slow or stuck disk can never block the audio or UI thread.
    private val queue = ArrayBlockingQueue<String>(512)
    private val started = AtomicBoolean(false)

    fun log(line: String) {
        val target = file ?: return
        val stamped = "${LocalTime.now().format(clock)}  $line"
        println("Lirika: $stamped")
        if (queue.offer(stamped) && started.compareAndSet(false, true)) {
            thread(name = "lirika-log-writer", isDaemon = true) { runWriter(target) }
        }
    }

    private fun runWriter(target: Path) {
        runCatching { rotateIfNeeded(target, MAX_LOG_BYTES) }
        var writer: BufferedWriter? = null
        while (true) {
            val line = queue.take()
            try {
                if (writer == null) {
                    writer = Files.newBufferedWriter(
                        target,
                        Charsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND,
                    )
                }
                writer.write(line)
                writer.newLine()
                writer.flush()
            } catch (_: Exception) {
                runCatching { writer?.close() }
                writer = null
            }
        }
    }

    /** Keeps one previous log beside the current one, so the file never grows across sessions. */
    internal fun rotateIfNeeded(file: Path, maxBytes: Long) {
        if (Files.isRegularFile(file) && Files.size(file) > maxBytes) {
            val backup = file.resolveSibling(file.fileName.toString() + ".1")
            Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
