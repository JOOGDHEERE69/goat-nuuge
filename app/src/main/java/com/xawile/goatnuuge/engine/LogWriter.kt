package com.xawile.goatnuuge.engine

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * The activity log on the Log screen: one line per entry,
 * "<epoch ms>\t<level>\t<tag>\t<message>", in a private file kept for three
 * days. Files are only touched on one background thread, so the buy loop
 * never waits on storage. Logging never throws.
 *
 * Callers never pass the PIN: text read off a pop-up is scrubbed first
 * ([PinVault.scrub]).
 */
object LogWriter {
    private const val LOG_FILE = "activity_log.txt"
    private const val RETENTION_MS = 3 * 24 * 60 * 60_000L
    private const val PRUNE_EVERY_MS = 60 * 60_000L
    private const val MAX_BYTES = 4L * 1024 * 1024

    private val disk: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "GoatLogWriter").apply { isDaemon = true }
    }
    private var lastPrune = 0L

    data class Entry(val at: Long, val level: String, val tag: String, val message: String)

    fun info(context: Context, tag: String, message: String) = write(context, "info", tag, message)
    fun warn(context: Context, tag: String, message: String) = write(context, "warn", tag, message)
    fun error(context: Context, tag: String, message: String) = write(context, "error", tag, message)

    /** Every kept entry, newest first. */
    fun entries(context: Context): List<Entry> =
        try {
            disk.submit(Callable {
                val file = prepare(context)
                if (!file.exists()) return@Callable emptyList()
                file.readLines().asReversed().mapNotNull(::parse)
            }).get()
        } catch (e: Exception) {
            Log.e("GoatLogWriter", "Failed to read the log", e)
            emptyList()
        }

    /** The kept entries as plain text, oldest first: what Share sends. */
    fun exportText(context: Context, maxChars: Int = 900_000): String {
        val time = SimpleDateFormat("MMM d HH:mm:ss.SSS", Locale.US)
        val lines = ArrayDeque<String>()
        var chars = 0
        for (e in entries(context)) {
            val mark = when (e.level) {
                "warn" -> "WARN  "
                "error" -> "ERROR "
                else -> ""
            }
            val line = "${time.format(Date(e.at))}  $mark${e.tag} · ${e.message}"
            if (chars + line.length + 1 > maxChars) break
            chars += line.length + 1
            lines.addFirst(line)
        }
        return lines.joinToString("\n")
    }

    fun clear(context: Context) {
        try {
            disk.submit { logFile(context).delete() }.get()
        } catch (e: Exception) {
            Log.e("GoatLogWriter", "Failed to clear the log", e)
        }
    }

    private fun write(context: Context, level: String, tag: String, message: String) {
        val logcatTag = "GoatNuuge/$tag"
        when (level) {
            "warn" -> Log.w(logcatTag, message)
            "error" -> Log.e(logcatTag, message)
            else -> Log.i(logcatTag, message)
        }
        try {
            val clean = message.replace('\t', ' ').replace('\n', ' ')
            val line = "${System.currentTimeMillis()}\t$level\t$tag\t$clean\n"
            val app = context.applicationContext
            disk.execute {
                try {
                    prepare(app).appendText(line)
                } catch (e: Exception) {
                    Log.e("GoatLogWriter", "Failed to write a log entry", e)
                }
            }
        } catch (e: Exception) {
            Log.e("GoatLogWriter", "Failed to write a log entry", e)
        }
    }

    private fun parse(line: String): Entry? {
        val parts = line.split('\t', limit = 4)
        if (parts.size < 4) return null
        val at = parts[0].toLongOrNull() ?: return null
        return Entry(at, parts[1], parts[2], parts[3])
    }

    /** The log file after an hourly (or over-size) prune. Call on [disk] only. */
    private fun prepare(context: Context): File {
        val file = logFile(context)
        val now = System.currentTimeMillis()
        if (file.exists() && (now - lastPrune > PRUNE_EVERY_MS || file.length() > MAX_BYTES)) {
            prune(file, now)
            lastPrune = now
        }
        return file
    }

    private fun prune(file: File, now: Long) {
        val lines = file.readLines()
        var kept = lines.filter { line ->
            val at = line.substringBefore('\t').toLongOrNull() ?: return@filter false
            now - at <= RETENTION_MS
        }
        var bytes = kept.sumOf { it.length + 1L }
        var drop = 0
        while (bytes > MAX_BYTES * 3 / 4 && drop < kept.size) {
            bytes -= kept[drop].length + 1L
            drop++
        }
        kept = kept.drop(drop)
        if (kept.size == lines.size) return
        file.writeText(if (kept.isEmpty()) "" else kept.joinToString("\n", postfix = "\n"))
    }

    private fun logFile(context: Context) = File(context.filesDir, LOG_FILE)
}
