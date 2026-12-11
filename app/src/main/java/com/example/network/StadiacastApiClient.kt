package com.example.network

import com.example.data.local.EspProfileEntity
import com.example.data.model.ControllerInputSnapshot
import com.example.data.model.StadiacastActionResponse
import com.example.data.model.StadiacastStatus
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.IOException

class StadiacastApiClient(
    private val moshi: Moshi,
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val octetStreamMediaType = "application/octet-stream".toMediaType()
    private val emptyBody = ByteArray(0).toRequestBody(null)

    private val statusAdapter = moshi.adapter(StadiacastStatus::class.java)
    private val actionAdapter = moshi.adapter(StadiacastActionResponse::class.java)
    private val inputAdapter = moshi.adapter(ControllerInputSnapshot::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun fetchStatus(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
    ): Pair<StadiacastStatus, String> = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, profile.statusPath)
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} bei $url: ${body.take(120)}")
            }
            val parsed = statusAdapter.fromJson(body)
                ?: throw IOException("Invalid JSON status response from $url")
            parsed to body
        }
    }

    suspend fun postSettings(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
        payload: Map<String, Any>,
    ): StadiacastActionResponse = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, profile.settingsPath)
        val json = mapAdapter.toJson(payload)
        val request = Request.Builder()
            .url(url)
            .post(json.toRequestBody(jsonMediaType))
            .build()
        executeActionCall(client, request, url)
    }

    suspend fun fetchInput(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
        slot: Int,
    ): ControllerInputSnapshot = withContext(Dispatchers.IO) {
        val pathWithSlot = appendQuery(profile.inputPath, "slot=$slot")
        val url = resolveUrl(baseUrl, pathWithSlot)
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} at $url")
            }
            inputAdapter.fromJson(body) ?: ControllerInputSnapshot()
        }
    }

    suspend fun postRumble(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
        slot: Int,
    ) = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, appendQuery(profile.rumblePath, "slot=$slot"))
        val request = Request.Builder().url(url).post(emptyBody).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} on rumble test")
            }
        }
    }

    suspend fun postBleProv(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
    ): StadiacastActionResponse = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, profile.bleProvPath)
        val request = Request.Builder().url(url).post(emptyBody).build()
        executeActionCall(client, request, url)
    }

    suspend fun postOtaSta(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
    ): StadiacastActionResponse = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, profile.otaStaPath)
        val request = Request.Builder().url(url).post(emptyBody).build()
        executeActionCall(client, request, url)
    }

    suspend fun postReboot(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
        bootloader: Boolean,
    ) = withContext(Dispatchers.IO) {
        val path = if (bootloader) appendQuery(profile.rebootPath, "mode=bootloader") else profile.rebootPath
        val url = resolveUrl(baseUrl, path)
        val request = Request.Builder().url(url).post(emptyBody).build()
        runCatching {
            client.newCall(request).execute().close()
        }
        Unit
    }

    suspend fun fetchUsbLog(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
    ): String = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, profile.usbLogPath)
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} loading USB log")
            }
            body.ifBlank { "{}" }
        }
    }

    suspend fun uploadOtaBinary(
        profile: EspProfileEntity,
        baseUrl: String,
        client: OkHttpClient,
        bytes: ByteArray,
        onProgress: (Float) -> Unit,
    ): StadiacastActionResponse = withContext(Dispatchers.IO) {
        val url = resolveUrl(baseUrl, profile.otaPath)
        val otaBody = object : RequestBody() {
            override fun contentType() = octetStreamMediaType
            override fun contentLength(): Long = bytes.size.toLong()
            override fun writeTo(sink: BufferedSink) {
                val chunkSize = 8192
                var offset = 0
                while (offset < bytes.size) {
                    val count = minOf(chunkSize, bytes.size - offset)
                    sink.write(bytes, offset, count)
                    offset += count
                    onProgress(offset.toFloat() / bytes.size.coerceAtLeast(1).toFloat())
                }
                sink.flush()
            }
        }
        val request = Request.Builder().url(url).post(otaBody).build()
        executeActionCall(client, request, url)
    }

    private fun executeActionCall(
        client: OkHttpClient,
        request: Request,
        url: String,
    ): StadiacastActionResponse {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val parsed = runCatching { actionAdapter.fromJson(body) }.getOrNull()
            if (!response.isSuccessful) {
                throw IOException(parsed?.msg ?: "HTTP ${response.code} at $url")
            }
            return parsed ?: StadiacastActionResponse(ok = true, msg = body.ifBlank { "Saved" })
        }
    }

    companion object {
        fun resolveUrl(baseUrl: String, path: String): String {
            val cleanBase = baseUrl.trim().removeSuffix("/")
            val normalizedBase = if (cleanBase.startsWith("http://") || cleanBase.startsWith("https://")) {
                cleanBase
            } else {
                "http://$cleanBase"
            }
            val cleanPath = path.trim().let { if (it.startsWith("/")) it else "/$it" }
            return "$normalizedBase$cleanPath"
        }

        private fun appendQuery(path: String, query: String): String {
            return if (path.contains("?")) "$path&$query" else "$path?$query"
        }
    }
}
