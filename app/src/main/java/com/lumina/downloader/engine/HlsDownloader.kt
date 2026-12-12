package com.lumina.downloader.engine

import com.lumina.downloader.data.DownloadEntity
import com.lumina.downloader.data.DownloadStatus
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.SegmentState
import com.lumina.downloader.util.LuminaLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin HLS (.m3u8) streaming downloader with master-playlist variant selection,
 * #EXT-X-MAP BYTERANGE & #EXT-X-BYTERANGE support, streaming AES-128 decryption,
 * per-segment retries, resume scanning, and sequential assembly.
 */
object HlsDownloader {

    private const val CHUNK_SIZE = 64 * 1024
    private const val MAX_PLAYLIST_BYTES = 8 * 1024 * 1024
    private const val MAX_INIT_BYTES = 4 * 1024 * 1024
    private const val MAX_SEGMENT_RETRIES = 4
    private const val TELEMETRY_INTERVAL_MS = 250L
    private const val PERSIST_INTERVAL_MS = 2000L

    fun isHlsUrl(url: String): Boolean {
        val clean = url.trim().substringBefore('?').substringBefore('#').lowercase()
        return clean.endsWith(".m3u8")
    }

    suspend fun download(
        entity: DownloadEntity,
        client: OkHttpClient,
        rateLimiter: RateLimiter,
        userAgent: String,
        activeTaskCount: Int = 1,
        paused: AtomicBoolean,
        cancelled: AtomicBoolean,
        activeCalls: CopyOnWriteArrayList<Call> = CopyOnWriteArrayList(),
        connSemaphore: Semaphore = Semaphore(16),
        onMetrics: (LiveDownloadMetrics) -> Unit,
        onPersist: suspend (DownloadEntity) -> Unit
    ) = coroutineScope {
        onMetrics(
            LiveDownloadMetrics(
                id = entity.id,
                speedBytesPerSec = 0L,
                activeConnections = 1,
                downloadedBytes = entity.downloadedBytes,
                totalBytes = entity.totalBytes
            )
        )

        val baseUrl = entity.url.trim()
        var (resolvedPlaylistUrl, playlistText) = fetchTextWithUrl(client, entity, baseUrl, userAgent, activeCalls)

        if (!playlistText.contains("#EXTM3U", ignoreCase = true)) {
            throw IOException("无效的 HLS 播放列表（缺少 #EXTM3U 文件头，目标可能为网页或非 m3u8 资源）")
        }

        if (paused.get() || cancelled.get()) throw CancellationException("Stopped")

        // Handle Master Playlist (#EXT-X-STREAM-INF) by selecting highest bandwidth variant
        if (playlistText.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            val bestVariant = pickHighestBandwidthVariant(playlistText, resolvedPlaylistUrl)
                ?: throw IOException("HLS 主播放列表中未找到可用清晰度流")
            val variantResult = fetchTextWithUrl(client, entity, bestVariant, userAgent, activeCalls)
            resolvedPlaylistUrl = variantResult.first
            playlistText = variantResult.second
            LuminaLogger.i("HLS", "Selected variant: $resolvedPlaylistUrl")
        }

        if (paused.get() || cancelled.get()) throw CancellationException("Stopped")

        val parsed = parseMediaPlaylist(playlistText, resolvedPlaylistUrl)
        if (parsed.unsupportedDrmMethod != null) {
            throw IOException("该 HLS 流采用 ${parsed.unsupportedDrmMethod} DRM 加密，暂不支持解密下载")
        }
        if (parsed.segments.isEmpty()) {
            throw IOException("HLS 播放列表不含可下载的媒体分片")
        }

        val aesKeyBytes = parsed.keyUri?.let { keyUrl ->
            fetchBytesBounded(client, entity, keyUrl, userAgent, activeCalls, null, 1024).also { key ->
                if (key.size != 16) {
                    throw IOException("AES-128 密钥长度异常（${key.size} 字节）")
                }
            }
        }

        val totalSegments = parsed.segments.size
        val saveDir = File(entity.savePath).parentFile ?: File(entity.savePath)
        saveDir.mkdirs()

        val rawName = entity.fileName.ifBlank { "hls_${System.currentTimeMillis()}.ts" }
        val finalName = if (rawName.endsWith(".m3u8", true)) {
            rawName.substringBeforeLast('.') + if (parsed.initMap != null) ".mp4" else ".ts"
        } else if (!rawName.contains('.')) {
            rawName + if (parsed.initMap != null) ".mp4" else ".ts"
        } else {
            rawName
        }

        val finalFile = File(saveDir, finalName)
        val partsDir = File(entity.tempPath + ".hls_parts").apply { mkdirs() }

        val maxHlsWorkers = if (activeTaskCount > 1) 3 else 6
        val concurrency = entity.maxConnections.coerceIn(1, maxHlsWorkers)

        // Fetch #EXT-X-MAP init segment using its exact BYTERANGE so we never pull a 500MB file into RAM!
        val initBytes = parsed.initMap?.let { initSpec ->
            val rangeHeader = if (initSpec.byteRangeStart != null && initSpec.byteRangeEnd != null) {
                "bytes=${initSpec.byteRangeStart}-${initSpec.byteRangeEnd}"
            } else null
            fetchBytesBounded(client, entity, initSpec.uri, userAgent, activeCalls, rangeHeader, MAX_INIT_BYTES)
        }
        val initSize = initBytes?.size?.toLong() ?: 0L

        // Exact total bytes if playlist declares #EXT-X-BYTERANGE on all segments
        val exactByteRangeTotal: Long = if (parsed.segments.all { it.byteRangeStart != null && it.byteRangeEnd != null }) {
            initSize + parsed.segments.sumOf { (it.byteRangeEnd!! - it.byteRangeStart!! + 1L) }
        } else {
            0L
        }

        // Pre-scan already completed segments for accurate resume progress
        var resumedBytes = initSize
        var resumedSegs = 0
        var resumedDurMs = 0L
        var resumedSegBytes = 0L
        for (idx in 0 until totalSegments) {
            val f = File(partsDir, "seg_%06d.part".format(idx))
            if (f.exists() && f.length() > 0L) {
                val len = f.length()
                resumedBytes += len
                resumedSegBytes += len
                resumedDurMs += parsed.segments[idx].durationMs
                resumedSegs++
            }
        }

        var currentEntity = entity.copy(
            finalUrl = resolvedPlaylistUrl,
            fileName = finalFile.name,
            savePath = finalFile.absolutePath,
            category = FileCategory.fromFileName(finalFile.name),
            totalBytes = exactByteRangeTotal,
            downloadedBytes = resumedBytes,
            status = DownloadStatus.DOWNLOADING,
            updatedAt = System.currentTimeMillis()
        )
        if (!cancelled.get()) {
            onPersist(currentEntity)
        }
        LuminaLogger.i(
            "HLS",
            "Starting ${finalFile.name}: $totalSegments segs ($concurrency threads, exactTotal=$exactByteRangeTotal, resumed=$resumedSegs)"
        )

        val completedSegs = AtomicInteger(resumedSegs)
        val completedDurationMs = AtomicLong(resumedDurMs)
        val completedSegBytes = AtomicLong(resumedSegBytes)
        val headerSizeSum = AtomicLong(0L)
        val headerSizeCount = AtomicInteger(0)
        val downloadedBytes = AtomicLong(resumedBytes)
        val bytesWindow = AtomicLong(0L)
        val activeWorkers = AtomicInteger(0)
        val speedHistory = ArrayDeque<Long>(32)

        onMetrics(
            LiveDownloadMetrics(
                id = entity.id,
                speedBytesPerSec = 0L,
                activeConnections = concurrency.coerceAtMost(totalSegments),
                downloadedBytes = resumedBytes,
                totalBytes = exactByteRangeTotal,
                segments = buildSegBar(totalSegments, resumedSegs, exactByteRangeTotal, resumedBytes)
            )
        )

        val telemetryJob = launch(Dispatchers.Default) {
            var lastMs = System.currentTimeMillis()
            var lastPersistMs = lastMs
            while (isActive && !paused.get() && !cancelled.get()) {
                delay(TELEMETRY_INTERVAL_MS)
                val now = System.currentTimeMillis()
                val elapsed = (now - lastMs).coerceAtLeast(1L)
                lastMs = now
                val speed = (bytesWindow.getAndSet(0L) * 1000L) / elapsed
                if (speedHistory.size >= 30) speedHistory.removeFirst()
                speedHistory.addLast(speed)

                val done = completedSegs.get()
                val dlBytes = downloadedBytes.get()
                val doneMs = completedDurationMs.get()
                val hdrCount = headerSizeCount.get()
                val estTotal = when {
                    exactByteRangeTotal > 0L -> exactByteRangeTotal.coerceAtLeast(dlBytes)
                    parsed.totalDurationMs > 0L && doneMs > 0L -> {
                        val avgBytesPerMs = completedSegBytes.get().toDouble() / doneMs.toDouble()
                        ((avgBytesPerMs * parsed.totalDurationMs).toLong() + initSize).coerceAtLeast(dlBytes)
                    }
                    done > 0 -> ((dlBytes * totalSegments) / done).coerceAtLeast(dlBytes)
                    hdrCount > 0 -> ((headerSizeSum.get() / hdrCount) * totalSegments + initSize).coerceAtLeast(dlBytes)
                    else -> 0L
                }

                onMetrics(
                    LiveDownloadMetrics(
                        id = entity.id,
                        speedBytesPerSec = speed,
                        activeConnections = activeWorkers.get().coerceAtLeast(if (done < totalSegments) 1 else 0),
                        downloadedBytes = dlBytes,
                        totalBytes = estTotal,
                        segments = buildSegBar(totalSegments, done, estTotal, dlBytes),
                        speedHistory = speedHistory.toList()
                    )
                )

                if (now - lastPersistMs >= PERSIST_INTERVAL_MS && !paused.get() && !cancelled.get()) {
                    lastPersistMs = now
                    currentEntity = currentEntity.copy(
                        downloadedBytes = dlBytes,
                        totalBytes = estTotal,
                        updatedAt = now
                    )
                    onPersist(currentEntity)
                }
            }
        }

        val nextSegIdx = AtomicInteger(0)

        try {
            val jobs = (0 until concurrency).map {
                async(Dispatchers.IO) {
                    while (!paused.get() && !cancelled.get()) {
                        val idx = nextSegIdx.getAndIncrement()
                        if (idx >= totalSegments) break
                        val segFile = File(partsDir, "seg_%06d.part".format(idx))
                        if (segFile.exists() && segFile.length() > 0L) {
                            // Already accounted for during pre-scan
                            continue
                        }
                        activeWorkers.incrementAndGet()
                        try {
                            val segSpec = parsed.segments[idx]
                            val segBytes = streamSegmentWithRetry(
                                client = client,
                                entity = entity,
                                seg = segSpec,
                                ua = userAgent,
                                destFile = segFile,
                                aesKey = aesKeyBytes,
                                ivHex = parsed.ivHex,
                                seq = parsed.mediaSequence + idx,
                                rateLimiter = rateLimiter,
                                paused = paused,
                                cancelled = cancelled,
                                activeCalls = activeCalls,
                                connSemaphore = connSemaphore,
                                onHeaderLength = { len ->
                                    if (len > 0L) {
                                        headerSizeSum.addAndGet(len)
                                        headerSizeCount.incrementAndGet()
                                    }
                                },
                                onBytesDelta = { delta ->
                                    downloadedBytes.addAndGet(delta)
                                    if (delta > 0L) bytesWindow.addAndGet(delta)
                                }
                            )
                            completedSegBytes.addAndGet(segBytes)
                            completedDurationMs.addAndGet(segSpec.durationMs)
                            completedSegs.incrementAndGet()
                        } finally {
                            activeWorkers.decrementAndGet()
                        }
                    }
                }
            }
            jobs.awaitAll()
        } finally {
            withContext(NonCancellable) {
                telemetryJob.cancel()
                runCatching { telemetryJob.join() }
            }
        }

        if (paused.get()) {
            onPersist(
                currentEntity.copy(
                    downloadedBytes = downloadedBytes.get(),
                    status = DownloadStatus.PAUSED,
                    updatedAt = System.currentTimeMillis()
                )
            )
            throw CancellationException("Paused")
        }
        if (cancelled.get()) {
            runCatching { partsDir.deleteRecursively() }
            throw CancellationException("Cancelled")
        }

        // Assemble segments sequentially into final file
        finalFile.outputStream().buffered(128 * 1024).use { out ->
            if (initBytes != null) out.write(initBytes)
            for (idx in 0 until totalSegments) {
                val part = File(partsDir, "seg_%06d.part".format(idx))
                if (!part.exists()) throw IOException("Missing HLS segment #$idx")
                part.inputStream().use { it.copyTo(out) }
            }
            out.flush()
        }
        runCatching { partsDir.deleteRecursively() }

        val finalSize = finalFile.length()
        val sha = if (!entity.expectedSha256.isNullOrBlank()) LuminaEngine.computeSha256(finalFile) else null
        val mismatch = !entity.expectedSha256.isNullOrBlank() && !entity.expectedSha256.equals(sha, ignoreCase = true)

        onPersist(
            currentEntity.copy(
                totalBytes = finalSize,
                downloadedBytes = finalSize,
                computedSha256 = sha,
                status = if (mismatch) DownloadStatus.FAILED else DownloadStatus.COMPLETED,
                errorMessage = if (mismatch) "SHA-256 mismatch (got $sha)" else null,
                segmentsJson = "[]",
                updatedAt = System.currentTimeMillis()
            )
        )
        LuminaLogger.i("HLS", "Completed ${finalFile.name} ($finalSize bytes)")
    }

    internal fun buildSegBar(
        totalSegments: Int,
        done: Int,
        estTotal: Long,
        dlBytes: Long
    ): List<SegmentState> {
        if (estTotal <= 0L) return emptyList()
        val buckets = totalSegments.coerceIn(1, 32)
        val segFractionBytes = if (totalSegments > 0) {
            ((done.toDouble() / totalSegments.toDouble()) * estTotal).toLong()
        } else 0L
        val effectiveDone = maxOf(segFractionBytes, dlBytes).coerceIn(0L, estTotal)
        return List(buckets) { idx ->
            val startByte = (idx.toLong() * estTotal) / buckets
            val endByte = (((idx + 1).toLong() * estTotal) / buckets).coerceAtLeast(startByte + 1L)
            val posByte = effectiveDone.coerceIn(startByte, endByte)
            SegmentState(idx, startByte, posByte, endByte)
        }
    }

    private suspend fun streamSegmentWithRetry(
        client: OkHttpClient,
        entity: DownloadEntity,
        seg: MediaSegment,
        ua: String,
        destFile: File,
        aesKey: ByteArray?,
        ivHex: String?,
        seq: Long,
        rateLimiter: RateLimiter,
        paused: AtomicBoolean,
        cancelled: AtomicBoolean,
        activeCalls: CopyOnWriteArrayList<Call>,
        connSemaphore: Semaphore,
        onHeaderLength: (Long) -> Unit,
        onBytesDelta: (Long) -> Unit
    ): Long {
        var lastError: Throwable? = null
        var attemptBytes = 0L
        for (attempt in 1..MAX_SEGMENT_RETRIES) {
            if (paused.get() || cancelled.get()) throw CancellationException("Stopped")
            attemptBytes = 0L
            try {
                return connSemaphore.withPermit {
                    streamSegmentToFile(
                        client = client,
                        entity = entity,
                        seg = seg,
                        ua = ua,
                        destFile = destFile,
                        aesKey = aesKey,
                        ivHex = ivHex,
                        seq = seq,
                        rateLimiter = rateLimiter,
                        paused = paused,
                        cancelled = cancelled,
                        activeCalls = activeCalls,
                        onHeaderLength = onHeaderLength,
                        onBytesDelta = { delta ->
                            attemptBytes += delta
                            onBytesDelta(delta)
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (attemptBytes > 0L) {
                    onBytesDelta(-attemptBytes)
                }
                lastError = t
                if (paused.get() || cancelled.get()) throw CancellationException("Stopped")
                if (attempt < MAX_SEGMENT_RETRIES) {
                    delay(500L * attempt)
                }
            }
        }
        throw lastError ?: IOException("HLS segment failed: ${seg.url}")
    }

    private fun streamSegmentToFile(
        client: OkHttpClient,
        entity: DownloadEntity,
        seg: MediaSegment,
        ua: String,
        destFile: File,
        aesKey: ByteArray?,
        ivHex: String?,
        seq: Long,
        rateLimiter: RateLimiter,
        paused: AtomicBoolean,
        cancelled: AtomicBoolean,
        activeCalls: CopyOnWriteArrayList<Call>,
        onHeaderLength: (Long) -> Unit,
        onBytesDelta: (Long) -> Unit
    ): Long {
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        val rangeHeader = if (seg.byteRangeStart != null && seg.byteRangeEnd != null) {
            "bytes=${seg.byteRangeStart}-${seg.byteRangeEnd}"
        } else null
        val req = buildRequest(entity, seg.url, ua, rangeHeader)
        val call = client.newCall(req)
        activeCalls.add(call)
        var writtenBytes = 0L
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for ${seg.url}")
                val body = resp.body ?: throw IOException("Empty body for ${seg.url}")
                val expectedLen = seg.byteRangeEnd?.let { it - (seg.byteRangeStart ?: 0L) + 1L }
                    ?: body.contentLength()
                if (expectedLen > 0L) {
                    onHeaderLength(expectedLen)
                }

                val rawStream = BufferedInputStream(body.byteStream(), CHUNK_SIZE)
                val inputStream = if (aesKey != null) {
                    val cipher = createAes128Cipher(aesKey, ivHex, seq)
                    CipherInputStream(rawStream, cipher)
                } else {
                    rawStream
                }

                inputStream.use { input ->
                    tmpFile.outputStream().buffered(CHUNK_SIZE).use { out ->
                        val buf = ByteArray(CHUNK_SIZE)
                        val unlimited = rateLimiter.getLimit() <= 0L
                        while (!paused.get() && !cancelled.get()) {
                            val read = input.read(buf)
                            if (read == -1) break
                            if (!unlimited) {
                                rateLimiter.acquire(read)
                            }
                            out.write(buf, 0, read)
                            writtenBytes += read
                            onBytesDelta(read.toLong())
                        }
                        out.flush()
                    }
                }
            }
            if (paused.get() || cancelled.get()) {
                runCatching { tmpFile.delete() }
                throw CancellationException("Stopped")
            }
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            return writtenBytes
        } catch (t: Throwable) {
            runCatching { tmpFile.delete() }
            throw t
        } finally {
            activeCalls.remove(call)
        }
    }

    internal data class InitMapSpec(
        val uri: String,
        val byteRangeStart: Long? = null,
        val byteRangeEnd: Long? = null
    )

    internal data class MediaSegment(
        val url: String,
        val durationMs: Long,
        val byteRangeStart: Long? = null,
        val byteRangeEnd: Long? = null
    )

    internal data class MediaPlaylist(
        val segments: List<MediaSegment>,
        val totalDurationMs: Long,
        val initMap: InitMapSpec?,
        val keyUri: String?,
        val ivHex: String?,
        val mediaSequence: Long,
        val unsupportedDrmMethod: String? = null
    )

    internal fun pickHighestBandwidthVariant(master: String, baseUrl: String): String? {
        val lines = master.lines().map { it.trim() }
        var bestBw = -1L
        var bestUri: String? = null
        var pendingBw = -1L
        val bwRegex = Regex("(?<![A-Z-])BANDWIDTH=(\\d+)", RegexOption.IGNORE_CASE)
        for (line in lines) {
            if (line.startsWith("#EXT-X-STREAM-INF", true)) {
                val bwMatch = bwRegex.find(line)
                pendingBw = bwMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            } else if (line.isNotEmpty() && !line.startsWith("#") && pendingBw >= 0L) {
                if (pendingBw > bestBw) {
                    bestBw = pendingBw
                    bestUri = resolveUri(baseUrl, line)
                }
                pendingBw = -1L
            }
        }
        return bestUri
    }

    internal fun parseMediaPlaylist(text: String, baseUrl: String): MediaPlaylist {
        val segments = mutableListOf<MediaSegment>()
        var totalDurationMs = 0L
        var pendingDurationMs = 4000L
        var pendingRangeLen: Long? = null
        var pendingRangeOffset: Long? = null
        var runningOffset = 0L
        var lastUrlForOffset: String? = null
        var initMap: InitMapSpec? = null
        var keyUri: String? = null
        var ivHex: String? = null
        var mediaSeq = 0L
        var unsupportedDrm: String? = null

        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", true) -> {
                    mediaSeq = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXTINF:", true) -> {
                    val sec = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull()
                    if (sec != null && sec > 0.0) {
                        pendingDurationMs = (sec * 1000.0).toLong().coerceAtLeast(100L)
                    }
                }
                line.startsWith("#EXT-X-BYTERANGE:", true) -> {
                    val spec = line.substringAfter(':').trim()
                    val len = spec.substringBefore('@').trim().toLongOrNull()
                    val off = if (spec.contains('@')) spec.substringAfter('@').trim().toLongOrNull() else null
                    if (len != null && len > 0L) {
                        pendingRangeLen = len
                        pendingRangeOffset = off
                    }
                }
                line.startsWith("#EXT-X-MAP:", true) -> {
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    if (uri != null) {
                        val br = Regex("BYTERANGE=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                        var bStart: Long? = null
                        var bEnd: Long? = null
                        if (br != null) {
                            val len = br.substringBefore('@').trim().toLongOrNull()
                            val off = if (br.contains('@')) br.substringAfter('@').trim().toLongOrNull() ?: 0L else 0L
                            if (len != null && len > 0L) {
                                bStart = off
                                bEnd = off + len - 1L
                            }
                        }
                        initMap = InitMapSpec(resolveUri(baseUrl, uri), bStart, bEnd)
                    }
                }
                line.startsWith("#EXT-X-KEY:", true) -> {
                    val method = Regex("METHOD=([^,\\s]+)", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.uppercase()
                    when (method) {
                        "NONE" -> {
                            keyUri = null
                            ivHex = null
                        }
                        "AES-128" -> {
                            val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                            if (uri != null) keyUri = resolveUri(baseUrl, uri)
                            ivHex = Regex("IV=0x([0-9a-fA-F]+)", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)
                        }
                        null -> Unit
                        else -> unsupportedDrm = method
                    }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val segUrl = resolveUri(baseUrl, line)
                    var start: Long? = null
                    var end: Long? = null
                    val rLen = pendingRangeLen
                    if (rLen != null) {
                        val startPos = pendingRangeOffset ?: if (segUrl == lastUrlForOffset) runningOffset else 0L
                        start = startPos
                        end = startPos + rLen - 1L
                        runningOffset = startPos + rLen
                        lastUrlForOffset = segUrl
                    }
                    segments.add(MediaSegment(segUrl, pendingDurationMs, start, end))
                    totalDurationMs += pendingDurationMs
                    pendingDurationMs = 4000L
                    pendingRangeLen = null
                    pendingRangeOffset = null
                }
            }
        }
        return MediaPlaylist(segments, totalDurationMs, initMap, keyUri, ivHex, mediaSeq, unsupportedDrm)
    }

    private fun resolveUri(base: String, ref: String): String {
        if (ref.startsWith("http://", true) || ref.startsWith("https://", true)) return ref
        return runCatching { URI(base).resolve(ref).toString() }.getOrDefault(ref)
    }

    private fun createAes128Cipher(key: ByteArray, ivHex: String?, seq: Long): Cipher {
        val ivBytes = if (!ivHex.isNullOrBlank()) {
            val padded = ivHex.padStart(32, '0').takeLast(32)
            ByteArray(16) { i -> padded.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } else {
            ByteBuffer.allocate(16).putLong(0L).putLong(seq).array()
        }
        return Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ivBytes))
        }
    }

    private fun buildRequest(
        entity: DownloadEntity,
        url: String,
        ua: String,
        rangeHeader: String? = null
    ): Request =
        Request.Builder()
            .url(url)
            .header("User-Agent", entity.userAgent?.takeIf { it.isNotBlank() } ?: ua)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
            .apply {
                if (rangeHeader != null) header("Range", rangeHeader)
                entity.referer?.takeIf { it.isNotBlank() }?.let { header("Referer", it) }
                entity.cookies?.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
            }
            .build()

    private fun fetchTextWithUrl(
        client: OkHttpClient,
        entity: DownloadEntity,
        url: String,
        ua: String,
        activeCalls: CopyOnWriteArrayList<Call>
    ): Pair<String, String> {
        val call = client.newCall(buildRequest(entity, url, ua))
        activeCalls.add(call)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for $url")
                val finalUrl = resp.request.url.toString()
                val body = resp.body ?: throw IOException("Empty playlist body for $url")
                val len = body.contentLength()
                if (len > MAX_PLAYLIST_BYTES) {
                    throw IOException("Playlist too large ($len bytes)")
                }
                val bytes = readBounded(body.byteStream(), MAX_PLAYLIST_BYTES)
                return finalUrl to String(bytes, Charsets.UTF_8)
            }
        } finally {
            activeCalls.remove(call)
        }
    }

    private fun fetchBytesBounded(
        client: OkHttpClient,
        entity: DownloadEntity,
        url: String,
        ua: String,
        activeCalls: CopyOnWriteArrayList<Call>,
        rangeHeader: String?,
        maxBytes: Int
    ): ByteArray {
        val call = client.newCall(buildRequest(entity, url, ua, rangeHeader))
        activeCalls.add(call)
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for $url")
                val body = resp.body ?: throw IOException("Empty body for $url")
                val len = body.contentLength()
                if (len > maxBytes) {
                    throw IOException("Resource too large for in-memory fetch ($len > $maxBytes bytes)")
                }
                return readBounded(body.byteStream(), maxBytes)
            }
        } finally {
            activeCalls.remove(call)
        }
    }

    private fun readBounded(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        input.use { stream ->
            while (true) {
                val r = stream.read(buf)
                if (r == -1) break
                total += r
                if (total > maxBytes) {
                    throw IOException("Response exceeds limit ($maxBytes bytes)")
                }
                out.write(buf, 0, r)
            }
        }
        return out.toByteArray()
    }
}
