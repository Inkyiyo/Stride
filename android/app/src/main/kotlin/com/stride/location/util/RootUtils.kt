package com.stride.location.util

import java.io.File

/**
 * Utilities for detecting Root (su) and LSPosed / Xposed module status.
 */
object RootUtils {

    /**
     * Hooked by [com.stride.location.xposed.StrideXposedHook] to return true when
     * Stride's Xposed/LSPosed module is active in the current process.
     */
    @JvmStatic
    fun isXposedModuleActive(): Boolean {
        return false
    }

    fun hasSuBinary(): Boolean {
        val paths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/local/su",
            "/data/local/bin/su",
            "/data/local/xbin/su"
        )
        return paths.any { File(it).exists() }
    }

    fun checkRootAccess(): Boolean {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            exitCode == 0 && output.contains("uid=0")
        } catch (_: Throwable) {
            false
        } finally {
            process?.destroy()
        }
    }

    fun execRootCommand(command: String): Pair<Boolean, String> {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            val stdout = process.inputStream.bufferedReader().use { it.readText() }
            val stderr = process.errorStream.bufferedReader().use { it.readText() }
            val code = process.waitFor()
            (code == 0) to (stdout.ifBlank { stderr }).trim()
        } catch (t: Throwable) {
            false to (t.message ?: "Root command failed")
        } finally {
            process?.destroy()
        }
    }
}
