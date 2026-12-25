package com.stride.location.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Lightweight persistent & ring-buffer logger for Stride diagnostics and log export.
 */
object StrideLogger {

    private const val MAX_LINES = 800
    private val lines = CopyOnWriteArrayList<String>()
    private var logFile: File? = null
    private val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun init(context: Context) {
        val file = File(context.filesDir, "stride_runtime.log")
        logFile = file
        if (file.exists()) {
            runCatching {
                val existing = file.readLines().takeLast(MAX_LINES)
                lines.clear()
                lines.addAll(existing)
            }
        }
        info("APP", "StrideLogger initialized (history=${lines.size} lines)")
    }

    fun info(tag: String, msg: String) = log("I", tag, msg)
    fun warn(tag: String, msg: String) = log("W", tag, msg)
    fun error(tag: String, msg: String, t: Throwable? = null) {
        val suffix = if (t != null) " | ${t.javaClass.simpleName}: ${t.message}" else ""
        log("E", tag, "$msg$suffix")
    }

    @Synchronized
    private fun log(level: String, tag: String, msg: String) {
        val ts = sdf.format(Date())
        val entry = "$ts [$level/$tag] $msg"
        lines.add(entry)
        while (lines.size > MAX_LINES) {
            lines.removeAt(0)
        }
        runCatching {
            val f = logFile ?: return
            if (f.length() > 512 * 1024) {
                f.writeText(lines.joinToString("\n") + "\n")
            } else {
                f.appendText(entry + "\n")
            }
        }
    }

    fun getRecentLogs(limit: Int = 120): String {
        val slice = if (lines.size > limit) lines.subList(lines.size - limit, lines.size) else lines
        return slice.joinToString("\n")
    }

    fun getAllLogs(): String {
        val header = buildString {
            appendLine("=== Stride Runtime Log ===")
            appendLine("Exported: ${sdf.format(Date())}")
            appendLine("Android SDK: ${android.os.Build.VERSION.SDK_INT} (${android.os.Build.MODEL})")
            appendLine("ABIs: ${android.os.Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("==========================")
        }
        return header + lines.joinToString("\n")
    }

    @Synchronized
    fun clear() {
        lines.clear()
        runCatching { logFile?.writeText("") }
        info("APP", "Logs cleared by user")
    }
}
