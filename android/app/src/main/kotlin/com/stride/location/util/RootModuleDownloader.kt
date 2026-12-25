package com.stride.location.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fetches and downloads system-matched Zygisk Next and LSPosed release modules
 * directly into public Download/Stride/ so users can flash them in KernelSU / Magisk / APatch.
 */
object RootModuleDownloader {

    private const val ZYGISK_NEXT_API = "https://api.github.com/repos/Dr-TSNG/ZygiskNext/releases/latest"
    private const val LSPOSED_API = "https://api.github.com/repos/LSPosed/LSPosed/releases/latest"

    private val ROOT_MANAGER_PACKAGES = listOf(
        "me.weishu.kernelsu" to "KernelSU",
        "com.rifsxd.ksunext" to "KernelSU Next",
        "com.sukisu.ultra" to "SukiSU Ultra",
        "me.bmax.apatch" to "APatch",
        "com.topjohnwu.magisk" to "Magisk"
    )

    data class ModuleReleaseInfo(
        val id: String,
        val title: String,
        val tagName: String,
        val fileName: String,
        val downloadUrl: String,
        val sizeBytes: Long,
        val matchReason: String,
        val releaseNotes: String
    ) {
        fun toMap(): Map<String, Any> = mapOf(
            "id" to id,
            "title" to title,
            "tagName" to tagName,
            "fileName" to fileName,
            "downloadUrl" to downloadUrl,
            "sizeBytes" to sizeBytes,
            "matchReason" to matchReason,
            "releaseNotes" to releaseNotes
        )
    }

    fun detectRootManager(context: Context): Pair<String, String>? {
        val pm = context.packageManager
        for ((pkg, label) in ROOT_MANAGER_PACKAGES) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) return pkg to label
        }
        return null
    }

    fun openRootManager(context: Context): Boolean {
        val detected = detectRootManager(context) ?: return false
        val intent = context.packageManager.getLaunchIntentForPackage(detected.first) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun getEnvironmentSummary(context: Context): Map<String, Any> {
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val mgr = detectRootManager(context)
        return mapOf(
            "androidRelease" to Build.VERSION.RELEASE,
            "sdkInt" to Build.VERSION.SDK_INT,
            "abi" to abi,
            "rootManagerPkg" to (mgr?.first ?: ""),
            "rootManagerName" to (mgr?.second ?: "未检测到管理器")
        )
    }

    fun fetchMatchedModules(context: Context): List<Map<String, Any>> {
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val androidVer = Build.VERSION.RELEASE
        val sdkInt = Build.VERSION.SDK_INT
        val mgrName = detectRootManager(context)?.second ?: "KernelSU/Magisk"

        StrideLogger.info("MODULE", "Fetching matched Zygisk Next & LSPosed for Android $androidVer (API $sdkInt, $abi, $mgrName)")

        val results = mutableListOf<Map<String, Any>>()
        results.add(
            fetchSingleRelease(
                id = "zygisk_next",
                title = "Zygisk Next",
                apiUrl = ZYGISK_NEXT_API,
                abi = abi,
                matchReason = "已自动匹配 Android $androidVer (API $sdkInt) · $abi · $mgrName"
            ).toMap()
        )
        results.add(
            fetchSingleRelease(
                id = "lsposed",
                title = "LSPosed (Zygisk)",
                apiUrl = LSPOSED_API,
                abi = abi,
                matchReason = "已自动匹配 Android $androidVer (API $sdkInt) · Zygisk 架构 · $abi"
            ).toMap()
        )
        return results
    }

    private fun fetchSingleRelease(
        id: String,
        title: String,
        apiUrl: String,
        abi: String,
        matchReason: String
    ): ModuleReleaseInfo {
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Stride-Android")
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()

        if (code !in 200..299) {
            throw IllegalStateException("$title 获取版本失败 (HTTP $code)")
        }

        val json = Gson().fromJson(body, JsonObject::class.java)
        val tagName = json.get("tag_name")?.asString ?: "latest"
        val notes = json.get("body")?.asString ?: ""
        val assets = json.getAsJsonArray("assets")

        val zipAssets = mutableListOf<Triple<String, String, Long>>()
        assets?.forEach { elem ->
            val obj = elem.asJsonObject
            val name = obj.get("name")?.asString ?: ""
            val url = obj.get("browser_download_url")?.asString ?: ""
            val size = obj.get("size")?.asLong ?: 0L
            if (name.endsWith(".zip", ignoreCase = true) && url.isNotBlank()) {
                zipAssets.add(Triple(name, url, size))
            }
        }

        val abiLower = abi.lowercase()
        val isX86 = abiLower.contains("x86")

        // Prefer release zip, avoid debug/riru, match ABI if ABI-split zips exist
        val releaseZips = zipAssets.filter { (n, _, _) ->
            val l = n.lowercase()
            !l.contains("debug") && !l.contains("riru")
        }.ifEmpty { zipAssets }

        val abiSpecific = releaseZips.firstOrNull { (n, _, _) ->
            val l = n.lowercase()
            if (isX86) l.contains("x86_64") || l.contains("x86")
            else l.contains("arm64") || l.contains("aarch64")
        }

        val zygiskRelease = releaseZips.firstOrNull { (n, _, _) ->
            val l = n.lowercase()
            l.contains("zygisk") && l.contains("release")
        } ?: releaseZips.firstOrNull { (n, _, _) ->
            n.lowercase().contains("release")
        } ?: releaseZips.firstOrNull()

        val chosen = abiSpecific ?: zygiskRelease
            ?: throw IllegalStateException("$title 未找到可用的刷入包 (.zip)")

        StrideLogger.info("MODULE", "Matched $title $tagName -> ${chosen.first}")
        return ModuleReleaseInfo(
            id = id,
            title = title,
            tagName = tagName,
            fileName = chosen.first,
            downloadUrl = chosen.second,
            sizeBytes = chosen.third,
            matchReason = matchReason,
            releaseNotes = notes
        )
    }

    /**
     * Downloads a module ZIP into public Download/Stride/<fileName> and returns the display path.
     */
    fun downloadModuleZip(
        context: Context,
        fileName: String,
        downloadUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ): String {
        StrideLogger.info("MODULE", "Downloading $fileName from $downloadUrl")
        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Stride-Android")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IllegalStateException("下载失败 (HTTP $code)")
        }

        val total = conn.contentLengthLong
        var downloaded = 0L
        var lastPct = -1
        var lastEmit = 0L

        val (outputStream, displayPath) = openPublicDownloadStream(context, fileName)
        try {
            conn.inputStream.use { input ->
                outputStream.use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val pct = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                        if (pct != lastPct || now - lastEmit >= 250L) {
                            lastPct = pct
                            lastEmit = now
                            onProgress(downloaded, total, pct)
                        }
                    }
                }
            }
        } finally {
            conn.disconnect()
        }

        onProgress(downloaded, total, 100)
        StrideLogger.info("MODULE", "Saved module to $displayPath (${downloaded / 1024} KB)")
        return displayPath
    }

    private fun openPublicDownloadStream(context: Context, fileName: String): Pair<OutputStream, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Stride")
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                val stream = resolver.openOutputStream(uri)
                if (stream != null) {
                    return stream to "Download/Stride/$fileName"
                }
            }
        }
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Stride"
        )
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, fileName)
        return FileOutputStream(file) to file.absolutePath
    }
}
