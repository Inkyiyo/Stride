package com.stride.location.util

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Dual-source auto-selecting updater supporting both GitHub and GitLab Releases.
 * Races both APIs concurrently according to current network reachability/latency,
 * enforces strict ABI matching (arm64-v8a vs emulator x86_64), downloads in-app with
 * live progress, and triggers Android's package installer via FileProvider.
 */
object GithubUpdater {

    const val REPO_URL = "https://github.com/Inkyiyo/Stride"
    const val GITLAB_REPO_URL = "https://gitlab.com/inkyiyo/stride"

    private const val GITHUB_LATEST_API = "https://api.github.com/repos/Inkyiyo/Stride/releases/latest"
    private const val GITLAB_RELEASES_API = "https://gitlab.com/api/v4/projects/inkyiyo%2Fstride/releases?per_page=1"

    data class UpdateInfo(
        val currentVersion: String,
        val latestTag: String,
        val hasUpdate: Boolean,
        val releaseNotes: String,
        val releaseUrl: String,
        val assetName: String,
        val downloadUrl: String,
        val assetSizeBytes: Long,
        val deviceAbi: String,
        val source: String
    ) {
        fun toMap(): Map<String, Any> = mapOf(
            "currentVersion" to currentVersion,
            "latestTag" to latestTag,
            "hasUpdate" to hasUpdate,
            "releaseNotes" to releaseNotes,
            "releaseUrl" to releaseUrl,
            "assetName" to assetName,
            "downloadUrl" to downloadUrl,
            "assetSizeBytes" to assetSizeBytes,
            "deviceAbi" to deviceAbi,
            "source" to source
        )
    }

    private data class CandidateAsset(
        val name: String,
        val url: String,
        val sizeBytes: Long
    )

    /**
     * Concurrently probes GitHub and GitLab Releases and automatically picks the fastest
     * reachable source that provides a valid release (preferring one with an ABI-matched APK).
     */
    fun checkLatestRelease(currentVersion: String): UpdateInfo {
        StrideLogger.info("UPDATE", "Racing GitHub & GitLab update sources (current=$currentVersion)")
        val pool = Executors.newFixedThreadPool(2)
        val ecs = ExecutorCompletionService<UpdateInfo>(pool)

        ecs.submit(Callable { fetchFromGitHub(currentVersion) })
        ecs.submit(Callable { fetchFromGitLab(currentVersion) })

        val errors = mutableListOf<String>()
        var fallbackCandidate: UpdateInfo? = null

        try {
            for (i in 0 until 2) {
                val future = ecs.poll(12, TimeUnit.SECONDS) ?: break
                try {
                    val info = future.get()
                    if (info.downloadUrl.isNotBlank()) {
                        StrideLogger.info(
                            "UPDATE",
                            "Selected fastest source=${info.source} tag=${info.latestTag} hasUpdate=${info.hasUpdate} asset=${info.assetName}"
                        )
                        return info
                    } else if (fallbackCandidate == null) {
                        fallbackCandidate = info
                    }
                } catch (e: Exception) {
                    val cause = e.cause ?: e
                    errors.add(cause.message ?: cause.javaClass.simpleName)
                    StrideLogger.warn("UPDATE", "Mirror probe failed: ${cause.message}")
                }
            }
        } finally {
            pool.shutdownNow()
        }

        if (fallbackCandidate != null) {
            return fallbackCandidate
        }
        throw IllegalStateException("GitHub 与 GitLab 均无法连接: ${errors.joinToString(" | ")}")
    }

    private fun fetchFromGitHub(currentVersion: String): UpdateInfo {
        val body = httpGet(GITHUB_LATEST_API, "Stride-Android/$currentVersion", "application/vnd.github+json")
        val json = Gson().fromJson(body, JsonObject::class.java)
        val tagName = json.get("tag_name")?.asString ?: throw IllegalStateException("GitHub empty tag")
        val releaseNotes = json.get("body")?.asString ?: ""
        val htmlUrl = json.get("html_url")?.asString ?: REPO_URL
        val assetsArr = json.getAsJsonArray("assets")

        val candidates = mutableListOf<CandidateAsset>()
        assetsArr?.forEach { elem ->
            val obj = elem.asJsonObject
            val name = obj.get("name")?.asString ?: ""
            val url = obj.get("browser_download_url")?.asString ?: ""
            val size = obj.get("size")?.asLong ?: 0L
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                candidates.add(CandidateAsset(name, url, size))
            }
        }
        return buildUpdateInfo(currentVersion, tagName, releaseNotes, htmlUrl, candidates, "GitHub")
    }

    private fun fetchFromGitLab(currentVersion: String): UpdateInfo {
        val body = httpGet(GITLAB_RELEASES_API, "Stride-Android/$currentVersion", "application/json")
        val arr = Gson().fromJson(body, JsonArray::class.java)
        if (arr == null || arr.size() == 0) {
            throw IllegalStateException("GitLab 暂无发布版本")
        }
        val obj = arr[0].asJsonObject
        val tagName = obj.get("tag_name")?.asString ?: throw IllegalStateException("GitLab empty tag")
        val releaseNotes = obj.get("description")?.asString ?: ""
        val htmlUrl = obj.getAsJsonObject("_links")?.get("self")?.asString ?: "$GITLAB_REPO_URL/-/releases/$tagName"

        val candidates = mutableListOf<CandidateAsset>()
        val links = obj.getAsJsonObject("assets")?.getAsJsonArray("links")
        links?.forEach { elem ->
            val linkObj = elem.asJsonObject
            val name = linkObj.get("name")?.asString ?: ""
            val url = linkObj.get("direct_asset_url")?.asString
                ?: linkObj.get("url")?.asString
                ?: ""
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                candidates.add(CandidateAsset(name, url, 0L))
            }
        }
        return buildUpdateInfo(currentVersion, tagName, releaseNotes, htmlUrl, candidates, "GitLab")
    }

    private fun buildUpdateInfo(
        currentVersion: String,
        tagName: String,
        releaseNotes: String,
        releaseUrl: String,
        candidates: List<CandidateAsset>,
        source: String
    ): UpdateInfo {
        val supportedAbis = Build.SUPPORTED_ABIS.toList()
        val preferX64 = supportedAbis.firstOrNull()?.contains("x86") == true
        val primaryAbi = supportedAbis.firstOrNull() ?: "arm64-v8a"

        // Strict ABI matching: arm64 only downloads arm64, x86_64 only downloads emulator/x86_64
        val matched = if (preferX64) {
            candidates.firstOrNull {
                val n = it.name.lowercase()
                n.contains("x86_64") || n.contains("emulator")
            }
        } else {
            candidates.firstOrNull {
                val n = it.name.lowercase()
                n.contains("arm64") && !n.contains("x86") && !n.contains("emulator")
            }
        }

        val hasUpdate = compareSemver(tagName.removePrefix("v"), currentVersion.removePrefix("v")) > 0
        return UpdateInfo(
            currentVersion = currentVersion,
            latestTag = tagName,
            hasUpdate = hasUpdate,
            releaseNotes = releaseNotes,
            releaseUrl = releaseUrl,
            assetName = matched?.name ?: "",
            downloadUrl = matched?.url ?: "",
            assetSizeBytes = matched?.sizeBytes ?: 0L,
            deviceAbi = primaryAbi,
            source = source
        )
    }

    private fun httpGet(urlStr: String, userAgent: String, accept: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 8_000
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", userAgent)
        }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code")
        }
        return body
    }

    fun downloadAndInstall(
        context: Context,
        downloadUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long, percent: Int) -> Unit
    ) {
        StrideLogger.info("UPDATE", "Downloading APK from $downloadUrl")
        val targetFile = File(context.cacheDir, "stride_update.apk")
        if (targetFile.exists()) targetFile.delete()

        val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "Stride-Android")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IllegalStateException("Download failed HTTP $code")
        }

        val total = conn.contentLengthLong
        var downloaded = 0L
        var lastPct = -1
        var lastEmitMs = 0L

        conn.inputStream.use { input ->
            FileOutputStream(targetFile).use { output ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    downloaded += read
                    val now = System.currentTimeMillis()
                    val pct = if (total > 0) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    if (pct != lastPct || now - lastEmitMs >= 300L) {
                        lastPct = pct
                        lastEmitMs = now
                        onProgress(downloaded, total, pct)
                    }
                }
            }
        }
        conn.disconnect()
        onProgress(downloaded, total, 100)
        StrideLogger.info("UPDATE", "Download complete (${downloaded / 1024 / 1024} MB), launching installer")

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    private fun compareSemver(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
