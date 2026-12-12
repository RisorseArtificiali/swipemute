package com.risorseartificiali.swipemute

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/** Event lines kept in memory for the screen and appended to a file that survives restarts. */
object EventLog {
    private const val KEEP = 300
    private const val MAX_BYTES = 512 * 1024

    /** The cache folder the share sheet reads from, named in res/xml/export_paths.xml. */
    const val EXPORT_DIR = "export"
    // One name, so each export replaces the last instead of filling the cache.
    private const val EXPORT_NAME = "swipemute-events.txt"

    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines

    // One writer thread keeps file I/O off the receiver and preserves the line order.
    private val writer = Executors.newSingleThreadExecutor()

    private fun file(context: Context) = File(context.filesDir, "events.log")

    internal fun rotated(log: File) = File(log.path + ".1")

    // Right after a rotation the current file is short: the rotated one holds the rest.
    private fun parts(log: File) = listOf(rotated(log), log).filter { it.length() > 0 }

    private var loaded = false

    /**
     * Fills the in-memory list from the file after the process restarts. [append] calls it too: a process started
     * by a broadcast may write before any screen or service has loaded, and must not hide the older lines.
     */
    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        _lines.value = parts(file(context)).flatMap { it.readLines() }.takeLast(KEEP)
    }

    /**
     * Copies the whole log, rotated file first, into one file under the cache's export folder and hands it to [done]
     * on the writer thread, after every line already appended: null when there is no log yet, a failure when the copy
     * failed. Written aside and renamed, so an app still reading the previous export never sees a half-written file.
     */
    fun export(context: Context, done: (Result<File?>) -> Unit) = writer.execute {
        done(runCatching { join(file(context), File(context.cacheDir, EXPORT_DIR)) })
    }

    /** Joins [log] and its rotated part, rotated first, into [dir]; null when both are missing or empty. */
    internal fun join(log: File, dir: File): File? {
        val parts = parts(log)
        if (parts.isEmpty()) return null
        dir.mkdirs()
        val partial = dir.resolve("$EXPORT_NAME.part")
        try {
            partial.outputStream().use { sink -> parts.forEach { part -> part.inputStream().use { it.copyTo(sink) } } }
            return dir.resolve(EXPORT_NAME).also { if (!partial.renameTo(it)) throw IOException("rename failed") }
        } finally {
            partial.delete()
        }
    }

    // The listening service and the mute thread both append: the memory list and the file keep one order.
    @Synchronized
    fun append(context: Context, line: String) {
        load(context)
        _lines.update { (it + line).takeLast(KEEP) }
        val f = file(context)
        writer.execute {
            // A failed write costs one line on disk, never the listener.
            runCatching {
                if (f.length() > MAX_BYTES) f.renameTo(rotated(f))
                f.appendText(line + "\n")
            }
        }
    }
}
