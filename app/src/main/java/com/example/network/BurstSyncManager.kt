package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.MacAddress
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import com.example.R
import com.example.data.local.EspProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class BurstSyncPhase(@StringRes val labelRes: Int) {
    IDLE(R.string.burst_phase_idle),
    CHECKING_LAN(R.string.burst_phase_checking_lan),
    REQUESTING_WIFI(R.string.burst_phase_requesting_wifi),
    TRANSFERRING(R.string.burst_phase_transferring),
    RESTORING_WIFI(R.string.burst_phase_restoring_wifi),
}

data class BurstExecutionResult<T>(
    val value: T,
    val durationMs: Long,
    val viaLan: Boolean,
)

class BoundWifiSession(
    val client: OkHttpClient,
    val baseUrl: String,
    val viaLan: Boolean,
    private val releaseAction: () -> Unit,
) {
    fun close() {
        releaseAction()
    }
}

class BurstSyncManager(
    private val context: Context,
) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun isDualStaSupported(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val wifiManager =
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return false
        return runCatching {
            wifiManager.isStaConcurrencyForLocalOnlyConnectionsSupported
        }.getOrDefault(false)
    }

    fun isWifiBootstrapSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    suspend fun <T> runBurst(
        profile: EspProfileEntity,
        readTimeoutSeconds: Long = 10L,
        timeoutOverrideSeconds: Long? = null,
        onPhaseChange: (BurstSyncPhase) -> Unit = {},
        block: suspend (client: OkHttpClient, baseUrl: String, viaLan: Boolean) -> T,
    ): BurstExecutionResult<T> {
        val startedAt = System.currentTimeMillis()
        var session: BoundWifiSession? = null
        return try {
            session = openSession(
                profile = profile,
                readTimeoutSeconds = readTimeoutSeconds,
                timeoutOverrideSeconds = timeoutOverrideSeconds,
                onPhaseChange = onPhaseChange,
            )
            onPhaseChange(BurstSyncPhase.TRANSFERRING)
            val result = block(session.client, session.baseUrl, session.viaLan)
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            BurstExecutionResult(
                value = result,
                durationMs = elapsed,
                viaLan = session.viaLan,
            )
        } finally {
            if (session != null && !session.viaLan) {
                onPhaseChange(BurstSyncPhase.RESTORING_WIFI)
            }
            runCatching { session?.close() }
            onPhaseChange(BurstSyncPhase.IDLE)
        }
    }

    suspend fun openSession(
        profile: EspProfileEntity,
        readTimeoutSeconds: Long = 10L,
        timeoutOverrideSeconds: Long? = null,
        onPhaseChange: (BurstSyncPhase) -> Unit = {},
    ): BoundWifiSession {
        if (profile.lanUrl.isNotBlank()) {
            onPhaseChange(BurstSyncPhase.CHECKING_LAN)
            val lanClient = buildDefaultClient(readTimeoutSeconds)
            if (isReachable(lanClient, StadiacastApiClient.resolveUrl(profile.lanUrl, profile.statusPath))) {
                return BoundWifiSession(
                    client = lanClient,
                    baseUrl = profile.lanUrl,
                    viaLan = true,
                    releaseAction = {},
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            onPhaseChange(BurstSyncPhase.REQUESTING_WIFI)
            return requestScopedWifiSession(
                profile = profile,
                readTimeoutSeconds = readTimeoutSeconds,
                timeoutOverrideSeconds = timeoutOverrideSeconds,
            )
        }

        val fallbackClient = buildDefaultClient(readTimeoutSeconds)
        val probeUrl = StadiacastApiClient.resolveUrl(profile.baseUrl, profile.statusPath)
        if (!isReachable(fallbackClient, probeUrl)) {
            throw IOException(
                context.getString(R.string.err_android_legacy_fmt, profile.apSsid)
            )
        }
        return BoundWifiSession(
            client = fallbackClient,
            baseUrl = profile.baseUrl,
            viaLan = false,
            releaseAction = {},
        )
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun requestScopedWifiSession(
        profile: EspProfileEntity,
        readTimeoutSeconds: Long,
        timeoutOverrideSeconds: Long? = null,
    ): BoundWifiSession {
        val ssid = profile.apSsid.trim()
        if (ssid.isEmpty()) {
            throw IOException(context.getString(R.string.err_missing_ssid))
        }

        val specifierBuilder = WifiNetworkSpecifier.Builder().setSsid(ssid)
        val pass = profile.apPassphrase
        if (pass.isNotBlank()) {
            specifierBuilder.setWpa2Passphrase(pass)
        }
        val bssidRaw = profile.apBssid.trim()
        if (bssidRaw.isNotEmpty()) {
            val mac = runCatching { MacAddress.fromString(bssidRaw) }.getOrElse {
                throw IOException(context.getString(R.string.err_invalid_bssid_fmt, bssidRaw))
            }
            specifierBuilder.setBssid(mac)
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(specifierBuilder.build())
            .build()

        val effectiveSec: Long = timeoutOverrideSeconds?.coerceIn(3L, 30L)
            ?: profile.syncTimeoutSeconds.toLong().coerceIn(5L, 30L)
        val timeoutMs = effectiveSec * 1000L

        var registeredCallback: ConnectivityManager.NetworkCallback? = null
        val network: Network = try {
            withTimeout(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    val callback = object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            if (cont.isActive) cont.resume(network)
                        }

                        override fun onUnavailable() {
                            if (cont.isActive) {
                                cont.resumeWithException(
                                    IOException(
                                        context.getString(R.string.err_wifi_unavailable_fmt, ssid)
                                    )
                                )
                            }
                        }

                        override fun onLost(network: Network) {
                            // Handled on next socket call if session was open
                        }
                    }
                    registeredCallback = callback
                    connectivityManager.requestNetwork(request, callback)
                    cont.invokeOnCancellation {
                        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
                    }
                }
            }
        } catch (t: Throwable) {
            registeredCallback?.let { cb ->
                runCatching { connectivityManager.unregisterNetworkCallback(cb) }
            }
            if (t is kotlinx.coroutines.TimeoutCancellationException) {
                throw IOException(context.getString(R.string.err_wifi_timeout_fmt, ssid))
            }
            throw t
        }

        val boundClient = buildNetworkBoundClient(network, readTimeoutSeconds)
        return BoundWifiSession(
            client = boundClient,
            baseUrl = profile.baseUrl,
            viaLan = false,
            releaseAction = {
                registeredCallback?.let { cb ->
                    runCatching { connectivityManager.unregisterNetworkCallback(cb) }
                }
            },
        )
    }

    private fun buildDefaultClient(readTimeoutSeconds: Long): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .build()

    private fun buildNetworkBoundClient(
        network: Network,
        readTimeoutSeconds: Long,
    ): OkHttpClient {
        val networkDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                runCatching { network.getAllByName(hostname).toList() }
                    .getOrElse { listOf(InetAddress.getByName(hostname)) }
        }
        return OkHttpClient.Builder()
            .socketFactory(network.socketFactory)
            .dns(networkDns)
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .build()
    }

    private suspend fun isReachable(client: OkHttpClient, url: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val probeClient = client.newBuilder()
                    .connectTimeout(900, TimeUnit.MILLISECONDS)
                    .readTimeout(1200, TimeUnit.MILLISECONDS)
                    .build()
                val req = Request.Builder().url(url).get().build()
                probeClient.newCall(req).execute().use { it.isSuccessful }
            }.getOrDefault(false)
        }
}
