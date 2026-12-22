package com.example.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.random.Random

enum class TestMode(
    val label: String,
    val pingProbes: Int,
    val downloadBytes: Long,
    val downloadMaxDurationMs: Long,
    val uploadBytes: Long,
    val uploadMaxDurationMs: Long
) {
    QUICK(
        label = "Quick",
        pingProbes = 6,
        downloadBytes = 10_000_000L,
        downloadMaxDurationMs = 3_500L,
        uploadBytes = 4_000_000L,
        uploadMaxDurationMs = 3_000L
    ),
    STANDARD(
        label = "Standard",
        pingProbes = 10,
        downloadBytes = 25_000_000L,
        downloadMaxDurationMs = 6_000L,
        uploadBytes = 10_000_000L,
        uploadMaxDurationMs = 5_000L
    ),
    THOROUGH(
        label = "Thorough",
        pingProbes = 14,
        downloadBytes = 50_000_000L,
        downloadMaxDurationMs = 9_000L,
        uploadBytes = 20_000_000L,
        uploadMaxDurationMs = 8_000L
    )
}

enum class SpeedTestPhase {
    IDLE,
    PING,
    DOWNLOAD,
    UPLOAD,
    COMPLETED,
    ERROR,
    CANCELLED
}

data class SpeedTestProgress(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val progress: Float = 0f,
    val currentMbps: Double = 0.0,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val packetLossPct: Double? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val speedSamples: List<Float> = emptyList(),
    val errorMessage: String? = null,
    val bytesTransferred: Long = 0L
)

data class SpeedTestMeasurement(
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val packetLossPct: Double
)

/**
 * Real HTTP/HTTPS speed test engine using OkHttp against public edge endpoints.
 * Measures real TTFB latency, jitter, packet loss, download throughput, and upload throughput.
 */
class SpeedTestEngine {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .cache(null)
        .build()

    @Volatile
    private var activeCall: Call? = null

    fun cancelActiveCall() {
        runCatching { activeCall?.cancel() }
        activeCall = null
    }

    suspend fun runSpeedTest(
        mode: TestMode,
        onProgress: (SpeedTestProgress) -> Unit
    ): Result<SpeedTestMeasurement> = withContext(Dispatchers.IO) {
        try {
            val samples = mutableListOf<Float>()

            // Phase 1: Ping, Jitter, Packet Loss
            onProgress(
                SpeedTestProgress(
                    phase = SpeedTestPhase.PING,
                    progress = 0.02f
                )
            )
            val pingResult = measurePingAndJitter(mode.pingProbes) { index, total, currentAvg, currentJitter ->
                val frac = (index + 1).toFloat() / total.toFloat()
                onProgress(
                    SpeedTestProgress(
                        phase = SpeedTestPhase.PING,
                        progress = frac * 0.16f,
                        pingMs = currentAvg,
                        jitterMs = currentJitter
                    )
                )
            }

            currentCoroutineContext().ensureActive()

            // Phase 2: Download throughput
            onProgress(
                SpeedTestProgress(
                    phase = SpeedTestPhase.DOWNLOAD,
                    progress = 0.18f,
                    pingMs = pingResult.pingMs,
                    jitterMs = pingResult.jitterMs,
                    packetLossPct = pingResult.packetLossPct
                )
            )

            val downloadResult = measureDownload(
                bytesToRequest = mode.downloadBytes,
                maxDurationMs = mode.downloadMaxDurationMs
            ) { fraction, instantMbps, bytesRead ->
                if (samples.size >= 48) samples.removeAt(0)
                samples.add(instantMbps.toFloat())
                onProgress(
                    SpeedTestProgress(
                        phase = SpeedTestPhase.DOWNLOAD,
                        progress = 0.18f + fraction * 0.44f,
                        currentMbps = instantMbps,
                        pingMs = pingResult.pingMs,
                        jitterMs = pingResult.jitterMs,
                        packetLossPct = pingResult.packetLossPct,
                        downloadMbps = instantMbps,
                        speedSamples = samples.toList(),
                        bytesTransferred = bytesRead
                    )
                )
            }

            currentCoroutineContext().ensureActive()
            samples.clear()

            // Phase 3: Upload throughput
            onProgress(
                SpeedTestProgress(
                    phase = SpeedTestPhase.UPLOAD,
                    progress = 0.64f,
                    pingMs = pingResult.pingMs,
                    jitterMs = pingResult.jitterMs,
                    packetLossPct = pingResult.packetLossPct,
                    downloadMbps = downloadResult.mbps
                )
            )

            val uploadResult = measureUpload(
                bytesToSend = mode.uploadBytes,
                maxDurationMs = mode.uploadMaxDurationMs
            ) { fraction, instantMbps, bytesSent ->
                if (samples.size >= 48) samples.removeAt(0)
                samples.add(instantMbps.toFloat())
                onProgress(
                    SpeedTestProgress(
                        phase = SpeedTestPhase.UPLOAD,
                        progress = 0.64f + fraction * 0.34f,
                        currentMbps = instantMbps,
                        pingMs = pingResult.pingMs,
                        jitterMs = pingResult.jitterMs,
                        packetLossPct = pingResult.packetLossPct,
                        downloadMbps = downloadResult.mbps,
                        uploadMbps = instantMbps,
                        speedSamples = samples.toList(),
                        bytesTransferred = bytesSent
                    )
                )
            }

            val finalMeasurement = SpeedTestMeasurement(
                downloadMbps = downloadResult.mbps,
                uploadMbps = uploadResult.mbps,
                pingMs = pingResult.pingMs,
                jitterMs = pingResult.jitterMs,
                packetLossPct = pingResult.packetLossPct
            )

            onProgress(
                SpeedTestProgress(
                    phase = SpeedTestPhase.COMPLETED,
                    progress = 1f,
                    currentMbps = 0.0,
                    pingMs = finalMeasurement.pingMs,
                    jitterMs = finalMeasurement.jitterMs,
                    packetLossPct = finalMeasurement.packetLossPct,
                    downloadMbps = finalMeasurement.downloadMbps,
                    uploadMbps = finalMeasurement.uploadMbps,
                    speedSamples = samples.toList()
                )
            )

            Result.success(finalMeasurement)
        } catch (ce: CancellationException) {
            cancelActiveCall()
            throw ce
        } catch (e: Exception) {
            cancelActiveCall()
            val friendlyMessage = when (e) {
                is java.net.UnknownHostException -> "No internet access or DNS unreachable."
                is java.net.SocketTimeoutException -> "Speed test server timed out. Try again closer to a node."
                is IOException -> e.message?.takeIf { it.isNotBlank() } ?: "Network interrupted during test."
                else -> e.message ?: "Unexpected error during speed test."
            }
            Result.failure(IOException(friendlyMessage, e))
        } finally {
            activeCall = null
        }
    }

    private data class PingStats(
        val pingMs: Double,
        val jitterMs: Double,
        val packetLossPct: Double
    )

    private data class ThroughputStats(val mbps: Double, val totalBytes: Long)

    private suspend fun measurePingAndJitter(
        probes: Int,
        onProbe: (Int, Int, Double?, Double?) -> Unit
    ): PingStats {
        val pingUrls = listOf(
            "https://speed.cloudflare.com/__down?bytes=0",
            "https://cp.cloudflare.com/generate_204"
        )
        // Warm up TLS/TCP connection once so subsequent RTT probes reflect latency accurately
        warmUpConnection(pingUrls)

        val rtts = mutableListOf<Double>()
        var failures = 0
        var activeUrl = pingUrls.first()

        for (i in 0 until probes) {
            currentCoroutineContext().ensureActive()
            val request = Request.Builder()
                .url("$activeUrl${if (activeUrl.contains('?')) "&" else "?"}t=${System.nanoTime()}")
                .header("Cache-Control", "no-store")
                .header("Connection", "keep-alive")
                .get()
                .build()

            val startNs = System.nanoTime()
            val succeeded = try {
                val call = client.newCall(request)
                activeCall = call
                call.execute().use { response ->
                    response.body?.close()
                    response.isSuccessful || response.code == 204
                }
            } catch (_: CancellationException) {
                throw CancellationException("Cancelled")
            } catch (_: IOException) {
                if (i == 0 && activeUrl == pingUrls.first()) {
                    activeUrl = pingUrls.last()
                }
                false
            } finally {
                activeCall = null
            }

            if (succeeded) {
                val rttMs = (System.nanoTime() - startNs) / 1_000_000.0
                rtts.add(rttMs)
            } else {
                failures++
            }

            val avg = rtts.takeIf { it.isNotEmpty() }?.average()
            val jitter = computeJitter(rtts)
            onProbe(i, probes, avg, jitter)
        }

        if (rtts.isEmpty()) {
            throw IOException("Unable to reach speed test server. Check your connection.")
        }

        // Use median-trimmed average for resilience against single outlier spikes
        val sorted = rtts.sorted()
        val trimmed = if (sorted.size >= 5) sorted.subList(1, sorted.size - 1) else sorted
        val pingMs = trimmed.average()
        val jitterMs = computeJitter(rtts) ?: 0.0
        val lossPct = (failures.toDouble() / probes.toDouble()) * 100.0

        return PingStats(
            pingMs = pingMs,
            jitterMs = jitterMs,
            packetLossPct = lossPct
        )
    }

    private fun warmUpConnection(urls: List<String>) {
        for (url in urls) {
            val request = Request.Builder()
                .url(url)
                .header("Cache-Control", "no-store")
                .get()
                .build()
            val ok = try {
                val call = client.newCall(request)
                activeCall = call
                call.execute().use { resp ->
                    resp.body?.close()
                    resp.isSuccessful || resp.code == 204
                }
            } catch (_: IOException) {
                false
            } finally {
                activeCall = null
            }
            if (ok) return
        }
    }

    private fun computeJitter(rtts: List<Double>): Double? {
        if (rtts.size < 2) return null
        var sumDiff = 0.0
        for (i in 1 until rtts.size) {
            sumDiff += abs(rtts[i] - rtts[i - 1])
        }
        return sumDiff / (rtts.size - 1)
    }

    private suspend fun measureDownload(
        bytesToRequest: Long,
        maxDurationMs: Long,
        onUpdate: (Float, Double, Long) -> Unit
    ): ThroughputStats {
        val candidateUrls = listOf(
            "https://speed.cloudflare.com/__down?bytes=$bytesToRequest",
            "https://cachefly.cachefly.net/10mb.test",
            "https://proof.ovh.net/files/10Mb.dat"
        )

        var lastError: Exception? = null
        for (url in candidateUrls) {
            currentCoroutineContext().ensureActive()
            try {
                return streamDownload(url, maxDurationMs, onUpdate)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Download test failed across all servers.")
    }

    private suspend fun streamDownload(
        url: String,
        maxDurationMs: Long,
        onUpdate: (Float, Double, Long) -> Unit
    ): ThroughputStats {
        val request = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-store")
            .header("Accept-Encoding", "identity")
            .get()
            .build()

        val call = client.newCall(request)
        activeCall = call

        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Download server returned HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("Empty download response")
            val contentLength = body.contentLength().takeIf { it > 0 } ?: 10_000_000L
            val source = body.source()
            val buffer = ByteArray(16 * 1024)

            val startNs = System.nanoTime()
            var lastTickNs = startNs
            var windowStartNs = startNs
            var windowBytes = 0L
            var totalBytes = 0L
            var steadyBytes = 0L
            var steadyStartNs = 0L
            val warmUpNs = 350_000_000L // 350 ms TCP slow-start exclusion
            val maxDurationNs = maxDurationMs * 1_000_000L
            val instantSamples = mutableListOf<Double>()

            while (true) {
                currentCoroutineContext().ensureActive()
                val read = source.read(buffer)
                if (read == -1) break

                totalBytes += read
                windowBytes += read
                val nowNs = System.nanoTime()
                val elapsedNs = nowNs - startNs

                if (elapsedNs >= warmUpNs) {
                    if (steadyStartNs == 0L) steadyStartNs = nowNs
                    steadyBytes += read
                }

                if (nowNs - lastTickNs >= 95_000_000L) {
                    val windowSec = ((nowNs - windowStartNs) / 1_000_000_000.0).coerceAtLeast(0.01)
                    val instantMbps = (windowBytes * 8.0) / (windowSec * 1_000_000.0)
                    instantSamples.add(instantMbps)

                    val timeFrac = elapsedNs.toFloat() / maxDurationNs.toFloat()
                    val sizeFrac = totalBytes.toFloat() / contentLength.toFloat()
                    val frac = maxOf(timeFrac, sizeFrac).coerceIn(0f, 1f)
                    onUpdate(frac, instantMbps, totalBytes)

                    lastTickNs = nowNs
                    if (nowNs - windowStartNs >= 420_000_000L) {
                        windowStartNs = nowNs
                        windowBytes = 0L
                    }
                }

                if (elapsedNs >= maxDurationNs) {
                    call.cancel()
                    break
                }
            }

            val finalNs = System.nanoTime()
            val totalSec = ((finalNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.01)
            val measuredMbps = if (steadyStartNs > 0L && steadyBytes > 64_000L) {
                val steadySec = ((finalNs - steadyStartNs) / 1_000_000_000.0).coerceAtLeast(0.01)
                (steadyBytes * 8.0) / (steadySec * 1_000_000.0)
            } else {
                (totalBytes * 8.0) / (totalSec * 1_000_000.0)
            }

            if (totalBytes <= 0L) throw IOException("No data received during download test")
            return ThroughputStats(mbps = measuredMbps.coerceAtLeast(0.01), totalBytes = totalBytes)
        }
    }

    private suspend fun measureUpload(
        bytesToSend: Long,
        maxDurationMs: Long,
        onUpdate: (Float, Double, Long) -> Unit
    ): ThroughputStats {
        val uploadUrl = "https://speed.cloudflare.com/__up"
        val chunkSize = 16 * 1024
        val payloadChunk = ByteArray(chunkSize).also { Random(42).nextBytes(it) }

        val startNs = System.nanoTime()
        val maxDurationNs = maxDurationMs * 1_000_000L
        var bytesSent = 0L
        var steadyBytes = 0L
        var steadyStartNs = 0L
        val warmUpNs = 350_000_000L

        val streamingBody = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength(): Long = -1L // chunked so we can stop gracefully on timer

            override fun writeTo(sink: BufferedSink) {
                var lastTickNs = startNs
                var windowStartNs = startNs
                var windowBytes = 0L

                while (bytesSent < bytesToSend) {
                    val nowNs = System.nanoTime()
                    val elapsedNs = nowNs - startNs
                    if (elapsedNs >= maxDurationNs) break

                    val remaining = (bytesToSend - bytesSent).coerceAtMost(chunkSize.toLong()).toInt()
                    sink.write(payloadChunk, 0, remaining)
                    sink.flush()

                    bytesSent += remaining
                    windowBytes += remaining

                    if (elapsedNs >= warmUpNs) {
                        if (steadyStartNs == 0L) steadyStartNs = nowNs
                        steadyBytes += remaining
                    }

                    if (nowNs - lastTickNs >= 95_000_000L) {
                        val windowSec = ((nowNs - windowStartNs) / 1_000_000_000.0).coerceAtLeast(0.01)
                        val instantMbps = (windowBytes * 8.0) / (windowSec * 1_000_000.0)
                        val timeFrac = elapsedNs.toFloat() / maxDurationNs.toFloat()
                        val sizeFrac = bytesSent.toFloat() / bytesToSend.toFloat()
                        val frac = maxOf(timeFrac, sizeFrac).coerceIn(0f, 1f)
                        onUpdate(frac, instantMbps, bytesSent)

                        lastTickNs = nowNs
                        if (nowNs - windowStartNs >= 420_000_000L) {
                            windowStartNs = nowNs
                            windowBytes = 0L
                        }
                    }
                }
            }
        }

        val request = Request.Builder()
            .url(uploadUrl)
            .header("Cache-Control", "no-store")
            .post(streamingBody)
            .build()

        val call = client.newCall(request)
        activeCall = call

        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Upload server returned HTTP ${response.code}")
            }
            response.body?.close()
        }

        val finalNs = System.nanoTime()
        val totalSec = ((finalNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.01)
        val measuredMbps = if (steadyStartNs > 0L && steadyBytes > 32_000L) {
            val steadySec = ((finalNs - steadyStartNs) / 1_000_000_000.0).coerceAtLeast(0.01)
            (steadyBytes * 8.0) / (steadySec * 1_000_000.0)
        } else {
            (bytesSent * 8.0) / (totalSec * 1_000_000.0)
        }

        if (bytesSent <= 0L) throw IOException("No data uploaded during upload test")
        return ThroughputStats(mbps = measuredMbps.coerceAtLeast(0.01), totalBytes = bytesSent)
    }
}
