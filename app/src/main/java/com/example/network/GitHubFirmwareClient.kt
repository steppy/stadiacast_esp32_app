package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
    val name: String = "",
    @Json(name = "browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String = "",
    @Json(name = "html_url") val htmlUrl: String = "",
    @Json(name = "published_at") val publishedAt: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
)

data class LatestFirmwareRelease(
    val tagName: String,
    val versionNormalized: String,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val htmlUrl: String,
    val publishedAt: String,
)

class GitHubFirmwareClient(
    private val moshi: Moshi,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)
    private val releaseListAdapter = moshi.adapter<List<GitHubReleaseDto>>(
        Types.newParameterizedType(List::class.java, GitHubReleaseDto::class.java)
    )

    suspend fun fetchLatestRelease(): LatestFirmwareRelease = withContext(Dispatchers.IO) {
        val dto = fetchReleaseDto(LATEST_RELEASE_URL)
            ?: fetchFirstFromList(RELEASES_LIST_URL)
            ?: throw IOException("No firmware release found on GitHub.")

        val binAsset = dto.assets.firstOrNull {
            it.name.equals("stadiacast-esp32.bin", ignoreCase = true)
        } ?: dto.assets.firstOrNull {
            it.name.endsWith(".bin", ignoreCase = true) && !it.name.contains("merged", ignoreCase = true)
        } ?: throw IOException("Release ${dto.tagName} does not contain a stadiacast-esp32.bin asset.")

        LatestFirmwareRelease(
            tagName = dto.tagName.ifBlank { dto.name },
            versionNormalized = normalizeVersion(dto.tagName.ifBlank { dto.name }),
            assetName = binAsset.name,
            downloadUrl = binAsset.downloadUrl,
            sizeBytes = binAsset.size,
            htmlUrl = dto.htmlUrl.ifBlank { PROJECT_RELEASES_WEB_URL },
            publishedAt = dto.publishedAt,
        )
    }

    suspend fun downloadFirmware(
        release: LatestFirmwareRelease,
        targetFile: File,
        onProgress: (Float) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        val request = Request.Builder()
            .url(release.downloadUrl)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} downloading ${release.assetName}")
            }
            val body = response.body ?: throw IOException("Empty download response")
            val total = body.contentLength().takeIf { it > 0 } ?: release.sizeBytes
            body.byteStream().use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
        onProgress(1f)
        targetFile
    }

    private fun fetchReleaseDto(url: String): GitHubReleaseDto? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            runCatching { releaseAdapter.fromJson(body) }.getOrNull()
        }
    }

    private fun fetchFirstFromList(url: String): GitHubReleaseDto? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            runCatching { releaseListAdapter.fromJson(body)?.firstOrNull() }.getOrNull()
        }
    }

    companion object {
        const val PROJECT_PAGE_URL = "https://erikb-lab.github.io/stadiacast-esp32/"
        const val GITHUB_ESP32_REPO_URL = "https://github.com/erikb-lab/stadiacast-esp32"
        const val GITHUB_UPSTREAM_REPO_URL = "https://github.com/jkfran/stadiacast"
        private const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/erikb-lab/stadiacast-esp32/releases/latest"
        private const val RELEASES_LIST_URL =
            "https://api.github.com/repos/erikb-lab/stadiacast-esp32/releases?per_page=1"
        private const val PROJECT_RELEASES_WEB_URL =
            "https://github.com/erikb-lab/stadiacast-esp32/releases"
        private const val USER_AGENT = "StadiaCast-ESP32-Bridge-Android"

        fun normalizeVersion(raw: String): String =
            raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")

        fun isNewerVersion(installedRaw: String?, latestRaw: String): Boolean {
            if (installedRaw.isNullOrBlank()) return true
            val installedParts = parseSemVer(installedRaw)
            val latestParts = parseSemVer(latestRaw)
            for (i in 0 until maxOf(installedParts.size, latestParts.size)) {
                val a = installedParts.getOrElse(i) { 0 }
                val b = latestParts.getOrElse(i) { 0 }
                if (b > a) return true
                if (b < a) return false
            }
            return false
        }

        private fun parseSemVer(raw: String): List<Int> =
            normalizeVersion(raw)
                .split(".")
                .map { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    }
}
