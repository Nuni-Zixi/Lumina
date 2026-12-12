package com.lumina.downloader.engine

import com.lumina.downloader.data.DownloadEntity
import com.lumina.downloader.data.DownloadStatus
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.SegmentState
import com.lumina.downloader.util.LuminaLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlin.random.Random

data class LiveDownloadMetrics(
    val id: String,
    val speedBytesPerSec: Long = 0L,
    val activeConnections: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val segments: List<SegmentState> = emptyList(),
    val speedHistory: List<Long> = emptyList()
)

interface EnginePersistence {
    suspend fun updateEntity(entity: DownloadEntity)
    suspend fun getEntity(id: String): DownloadEntity?
}

class LuminaEngine(
    private val persistence: EnginePersistence,
    val globalRateLimiter: RateLimiter = RateLimiter(0L),
    private val onStateChanged: (DownloadEntity) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var client: OkHttpClient = buildClient(java.net.Proxy.NO_PROXY)

    fun setProxy(proxy: java.net.Proxy) {
        client = buildClient(proxy)
    }

    private fun buildClient(proxy: java.net.Proxy): OkHttpClient = OkHttpClient.Builder()
        .proxy(proxy)
        .protocols(listOf(Protocol.HTTP_1_1))
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 16
            }
        )
        .connectionPool(okhttp3.ConnectionPool(16, 30, TimeUnit.SECONDS))
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private class ActiveJob(
        var job: Job? = null,
        val paused: AtomicBoolean = AtomicBoolean(false),
        val cancelled: AtomicBoolean = AtomicBoolean(false),
        val calls: CopyOnWriteArrayList<Call> = CopyOnWriteArrayList()
    ) {
        fun cancelAllCalls() {
            for (c in calls) {
                runCatching { c.cancel() }
            }
        }
    }

    private val activeJobs = ConcurrentHashMap<String, ActiveJob>()
    private val globalConnSemaphore = Semaphore(24)
    private val hostConcurrencyCaps = ConcurrentHashMap<String, Int>()

    private val _liveMetrics = MutableStateFlow<Map<String, LiveDownloadMetrics>>(emptyMap())
    val liveMetrics: StateFlow<Map<String, LiveDownloadMetrics>> = _liveMetrics.asStateFlow()

    fun start(entity: DownloadEntity) {
        val existing = activeJobs[entity.id]
        if (existing != null && !existing.paused.get() && !existing.cancelled.get()) {
            return
        }

        LuminaLogger.i("Engine", "Start/Resume: ${entity.fileName} (${entity.maxConnections} threads)")

        val control = ActiveJob()
        activeJobs[entity.id] = control
        val job = scope.launch {
            try {
                // Wait for any previous stopping job to finish flushing/closing its file channel
                if (existing != null) {
                    runCatching { existing.job?.join() }
                    val latest = persistence.getEntity(entity.id) ?: entity
                    runDownload(latest, control)
                } else {
                    runDownload(entity, control)
                }
            } finally {
                withContext(NonCancellable) {
                    if (activeJobs[entity.id] === control) {
                        activeJobs.remove(entity.id)
                        _liveMetrics.update { it - entity.id }
                    }
                }
            }
        }
        control.job = job
    }

    fun pause(id: String) {
        activeJobs[id]?.let {
            LuminaLogger.i("Engine", "Pause requested for $id")
            it.paused.set(true)
            it.cancelAllCalls()
            it.job?.cancel()
        }
    }

    fun cancel(id: String) {
        activeJobs[id]?.let {
            LuminaLogger.w("Engine", "Cancel requested for $id")
            it.cancelled.set(true)
            it.cancelAllCalls()
            it.job?.cancel()
        }
    }

    suspend fun cancelAndAwait(id: String) {
        val active = activeJobs[id] ?: return
        LuminaLogger.w("Engine", "Cancel & await for $id")
        active.cancelled.set(true)
        active.cancelAllCalls()
        active.job?.cancel()
        kotlinx.coroutines.withTimeoutOrNull(500L) {
            runCatching { active.job?.join() }
        }
    }

    fun isRunning(id: String): Boolean = activeJobs.containsKey(id)

    private suspend fun runDownload(initialEntity: DownloadEntity, control: ActiveJob) {
        when (val check = UrlValidator.validate(initialEntity.url)) {
            is UrlValidationResult.Invalid -> {
                LuminaLogger.w("Engine", "Rejected unsupported URL: ${initialEntity.url} (${check.reasonEn})")
                persist(
                    initialEntity.copy(
                        status = DownloadStatus.FAILED,
                        errorMessage = check.reasonZh,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                return
            }
            is UrlValidationResult.Valid -> Unit
        }

        val entity = initialEntity.copy(
            status = DownloadStatus.PROBING,
            errorMessage = null,
            updatedAt = System.currentTimeMillis()
        )
        persist(entity)

        val savedSegments = entity.parseSegments()
        val isResuming = entity.resumable && savedSegments.isNotEmpty() && entity.totalBytes > 0L &&
            File(entity.tempPath).exists()

        _liveMetrics.update {
            it + (entity.id to LiveDownloadMetrics(
                id = entity.id,
                speedBytesPerSec = 0L,
                activeConnections = 1,
                downloadedBytes = entity.downloadedBytes,
                totalBytes = entity.totalBytes,
                segments = savedSegments,
                speedHistory = emptyList()
            ))
        }

        try {
            when {
                TorrentDownloader.isTorrentOrMagnet(entity.url) -> {
                    TorrentDownloader.download(
                        entity = entity,
                        client = client,
                        rateLimitBytesPerSec = globalRateLimiter.getLimit(),
                        userAgent = USER_AGENT,
                        paused = control.paused,
                        cancelled = control.cancelled,
                        activeCalls = control.calls,
                        onMetrics = { metrics -> _liveMetrics.update { it + (entity.id to metrics) } },
                        onPersist = { if (!control.cancelled.get()) persist(it) }
                    )
                }
                HlsDownloader.isHlsUrl(entity.url) -> {
                    HlsDownloader.download(
                        entity = entity,
                        client = client,
                        rateLimiter = globalRateLimiter,
                        userAgent = USER_AGENT,
                        activeTaskCount = activeJobs.size.coerceAtLeast(1),
                        paused = control.paused,
                        cancelled = control.cancelled,
                        activeCalls = control.calls,
                        connSemaphore = globalConnSemaphore,
                        onMetrics = { metrics -> _liveMetrics.update { it + (entity.id to metrics) } },
                        onPersist = { if (!control.cancelled.get()) persist(it) }
                    )
                }
                isResuming -> executeSegmented(entity, savedSegments, control)
                else -> probeAndDownload(entity, control)
            }
        } catch (e: CancellationException) {
            handleStop(entity.id, control)
        } catch (e: Exception) {
            if (control.paused.get() || control.cancelled.get()) {
                handleStop(entity.id, control)
            } else {
                LuminaLogger.e("Engine", "Failed ${entity.fileName}: ${e.message ?: e.javaClass.simpleName}")
                val latest = persistence.getEntity(entity.id) ?: entity
                persist(
                    latest.copy(
                        status = DownloadStatus.FAILED,
                        errorMessage = e.message ?: e.javaClass.simpleName,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private suspend fun handleStop(id: String, control: ActiveJob) = withContext(NonCancellable) {
        val latest = persistence.getEntity(id) ?: return@withContext
        if (control.cancelled.get()) {
            runCatching { File(latest.tempPath).delete() }
            persist(
                latest.copy(
                    status = DownloadStatus.CANCELLED,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else if (control.paused.get()) {
            persist(
                latest.copy(
                    status = DownloadStatus.PAUSED,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun buildRequest(entity: DownloadEntity, url: String, rangeHeader: String? = null): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", entity.userAgent?.takeIf { it.isNotBlank() } ?: USER_AGENT)
            .header("Accept", "*/*")
            .header("Accept-Encoding", "identity")
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader)
        }
        entity.referer?.takeIf { it.isNotBlank() }?.let { builder.header("Referer", it) }
        entity.cookies?.takeIf { it.isNotBlank() }?.let { builder.header("Cookie", it) }
        return builder
    }

    private suspend fun probeAndDownload(initialEntity: DownloadEntity, control: ActiveJob) {
        var lastError: IOException? = null
        for (attempt in 0 until 3) {
            if (!coroutineContextActive(control)) throw CancellationException("Stopped")
            val probeReq = buildRequest(initialEntity, initialEntity.url, "bytes=0-").build()
            val probeCall = client.newCall(probeReq)
            control.calls.add(probeCall)

            try {
                probeCall.execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        throw IOException("HTTP ${response.code} ${response.message}")
                    }

                    val finalUrl = response.request.url.toString()
                    UrlValidator.checkHttpResponseDownloadable(
                        url = finalUrl,
                        contentType = response.header("Content-Type"),
                        contentDisposition = response.header("Content-Disposition")
                    )?.let { htmlErr ->
                        throw IOException(htmlErr)
                    }
                    val totalBytes = parseTotalBytes(response)
                    val resumable = response.code == 206 && totalBytes > 0L
                    val eTag = response.header("ETag")
                    val lastModified = response.header("Last-Modified")

                    val resolvedName = resolveFileName(
                        response = response,
                        url = finalUrl,
                        fallback = initialEntity.fileName
                    )
                    val saveDir = File(initialEntity.savePath).parentFile ?: File(initialEntity.savePath)
                    saveDir.mkdirs()

                    val uniqueFinal = uniqueFile(saveDir, resolvedName)
                    val tempFile = File(saveDir, "${uniqueFinal.name}.luminapart")

                    LuminaLogger.i(
                        "Probe",
                        "${uniqueFinal.name}: size=${if (totalBytes > 0) totalBytes else "unknown"}, resumable=$resumable, code=${response.code}"
                    )

                    val updated = initialEntity.copy(
                        finalUrl = finalUrl,
                        fileName = uniqueFinal.name,
                        savePath = uniqueFinal.absolutePath,
                        tempPath = tempFile.absolutePath,
                        category = FileCategory.fromFileName(uniqueFinal.name),
                        totalBytes = totalBytes,
                        downloadedBytes = 0L,
                        resumable = resumable,
                        eTag = eTag,
                        lastModified = lastModified,
                        status = DownloadStatus.DOWNLOADING,
                        updatedAt = System.currentTimeMillis()
                    )
                    persist(updated)

                    if (resumable) {
                        val pool = SegmentPool.fresh(totalBytes)
                        val slot0 = pool.claimOrSteal()!!
                        executeSegmentedWithFirstResponse(
                            entity = updated,
                            pool = pool,
                            slot0 = slot0,
                            firstResponse = response,
                            control = control
                        )
                    } else {
                        executeSingleStream(updated, response, control)
                    }
                    return
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                LuminaLogger.w("Probe", "Attempt ${attempt + 1} failed: ${e.message}")
                if (attempt < 2) {
                    delay(800L * (attempt + 1))
                }
            } finally {
                control.calls.remove(probeCall)
            }
        }
        throw lastError ?: IOException("Probe failed")
    }

    private suspend fun executeSingleStream(
        entity: DownloadEntity,
        response: Response,
        control: ActiveJob
    ) {
        val body = response.body ?: throw IOException("Empty response body")
        val tempFile = File(entity.tempPath)
        val total = entity.totalBytes
        var downloaded = 0L
        val speedTracker = SpeedTracker()
        val speedHistory = ArrayDeque<Long>(32)

        _liveMetrics.update {
            it + (entity.id to LiveDownloadMetrics(
                id = entity.id,
                speedBytesPerSec = 0L,
                activeConnections = 1,
                downloadedBytes = 0L,
                totalBytes = total,
                segments = listOf(SegmentState(0, 0L, 0L, total.coerceAtLeast(0L))),
                speedHistory = emptyList()
            ))
        }

        tempFile.outputStream().buffered(BUFFER_SIZE).use { out ->
            body.byteStream().use { input ->
                val buf = ByteArray(BUFFER_SIZE)
                var lastReport = System.currentTimeMillis()
                var lastPersist = lastReport
                while (coroutineContextActive(control)) {
                    val maxRead = if (globalRateLimiter.getLimit() > 0L) RATE_CHUNK_SIZE else buf.size
                    val read = input.read(buf, 0, maxRead)
                    if (read == -1) break
                    if (globalRateLimiter.getLimit() > 0L) {
                        globalRateLimiter.acquire(read)
                    }
                    out.write(buf, 0, read)
                    downloaded += read
                    speedTracker.add(read.toLong())

                    val now = System.currentTimeMillis()
                    if (now - lastReport >= TELEMETRY_INTERVAL_MS) {
                        val speed = speedTracker.sampleBytesPerSec()
                        if (speedHistory.size >= 30) speedHistory.removeFirst()
                        speedHistory.addLast(speed)

                        _liveMetrics.update {
                            it + (entity.id to LiveDownloadMetrics(
                                id = entity.id,
                                speedBytesPerSec = speed,
                                activeConnections = 1,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                segments = listOf(SegmentState(0, 0L, downloaded, total.coerceAtLeast(downloaded))),
                                speedHistory = speedHistory.toList()
                            ))
                        }
                        if (now - lastPersist >= PERSIST_INTERVAL_MS && coroutineContextActive(control)) {
                            lastPersist = now
                            persist(
                                entity.copy(
                                    downloadedBytes = downloaded,
                                    updatedAt = now
                                )
                            )
                        }
                        lastReport = now
                    }
                }
                out.flush()
            }
        }

        if (control.paused.get() || control.cancelled.get()) {
            throw CancellationException("Stopped")
        }

        val finalFile = File(entity.savePath)
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }

        val sha = if (!entity.expectedSha256.isNullOrBlank()) computeSha256(finalFile) else null
        val mismatch = !entity.expectedSha256.isNullOrBlank() &&
            !entity.expectedSha256.equals(sha, ignoreCase = true)

        persist(
            entity.copy(
                totalBytes = downloaded,
                downloadedBytes = downloaded,
                computedSha256 = sha,
                status = if (mismatch) DownloadStatus.FAILED else DownloadStatus.COMPLETED,
                errorMessage = if (mismatch) "SHA-256 mismatch (got $sha)" else null,
                segmentsJson = "[]",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun executeSegmented(
        entity: DownloadEntity,
        savedSegments: List<SegmentState>,
        control: ActiveJob
    ) {
        val pool = SegmentPool(savedSegments)
        val updated = entity.copy(status = DownloadStatus.DOWNLOADING, updatedAt = System.currentTimeMillis())
        persist(updated)
        executeSegmentedWithFirstResponse(
            entity = updated,
            pool = pool,
            slot0 = null,
            firstResponse = null,
            control = control
        )
    }

    private suspend fun executeSegmentedWithFirstResponse(
        entity: DownloadEntity,
        pool: SegmentPool,
        slot0: SegmentPool.Slot?,
        firstResponse: Response?,
        control: ActiveJob
    ) = coroutineScope {
        val tempFile = File(entity.tempPath)
        val raf = RandomAccessFile(tempFile, "rw")
        val channel = raf.channel

        val activeWorkers = AtomicInteger(0)
        val targetConnections = AtomicInteger(entity.maxConnections.coerceIn(1, 512))
        val speedTracker = SpeedTracker()
        val speedHistory = ArrayDeque<Long>(32)
        val fatalError = AtomicReferenceError()

        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(4)
        val concurrentTasks = activeJobs.size.coerceAtLeast(1)
        val perTaskWorkerCap = ((cpuCores * 2).coerceIn(10, 16) / concurrentTasks).coerceIn(4, 16)
        val hostKey = runCatching { java.net.URL(entity.finalUrl ?: entity.url).host.lowercase() }.getOrDefault("")
        val rememberedHostCap = hostConcurrencyCaps[hostKey] ?: perTaskWorkerCap
        val workerCount = targetConnections.get().coerceIn(1, min(perTaskWorkerCap, rememberedHostCap))

        val telemetryJob = launch(Dispatchers.Default) {
            _liveMetrics.update {
                it + (entity.id to LiveDownloadMetrics(
                    id = entity.id,
                    speedBytesPerSec = 0L,
                    activeConnections = activeWorkers.get().coerceAtLeast(1),
                    downloadedBytes = pool.totalDownloaded(),
                    totalBytes = entity.totalBytes,
                    segments = pool.snapshot(),
                    speedHistory = emptyList()
                ))
            }
            var lastPersist = System.currentTimeMillis()
            while (isActive && !control.paused.get() && !control.cancelled.get()) {
                delay(TELEMETRY_INTERVAL_MS)
                val speed = speedTracker.sampleBytesPerSec()
                if (speedHistory.size >= 30) speedHistory.removeFirst()
                speedHistory.addLast(speed)

                val downloaded = pool.totalDownloaded()
                val snapshot = pool.snapshot()

                _liveMetrics.update {
                    it + (entity.id to LiveDownloadMetrics(
                        id = entity.id,
                        speedBytesPerSec = speed,
                        activeConnections = activeWorkers.get(),
                        downloadedBytes = downloaded,
                        totalBytes = entity.totalBytes,
                        segments = snapshot,
                        speedHistory = speedHistory.toList()
                    ))
                }

                val now = System.currentTimeMillis()
                if (now - lastPersist >= PERSIST_INTERVAL_MS && !control.paused.get() && !control.cancelled.get()) {
                    lastPersist = now
                    val snapEntity = entity.copy(
                        downloadedBytes = downloaded,
                        segmentsJson = DownloadEntity.serializeSegments(snapshot),
                        updatedAt = now
                    )
                    persist(snapEntity)
                }
            }
        }

        try {
            val workers = (0 until workerCount).map { workerIdx ->
                async(Dispatchers.IO) {
                    if (workerIdx > 0) {
                        delay(min(workerIdx * 20L, 1000L))
                    }
                    runWorker(
                        workerIdx = workerIdx,
                        entity = entity,
                        pool = pool,
                        channel = channel,
                        initialSlot = if (workerIdx == 0) slot0 else null,
                        initialResponse = if (workerIdx == 0) firstResponse else null,
                        activeWorkers = activeWorkers,
                        targetConnections = targetConnections,
                        speedTracker = speedTracker,
                        control = control,
                        fatalError = fatalError
                    )
                }
            }
            workers.awaitAll()
        } finally {
            withContext(NonCancellable) {
                telemetryJob.cancel()
                runCatching { telemetryJob.join() }
                val finalDownloaded = pool.totalDownloaded()
                val finalSnapshot = pool.snapshot()

                runCatching { channel.force(true) }
                runCatching { channel.close() }
                runCatching { raf.close() }

                if (control.paused.get()) {
                    persist(
                        entity.copy(
                            downloadedBytes = finalDownloaded,
                            segmentsJson = DownloadEntity.serializeSegments(finalSnapshot),
                            status = DownloadStatus.PAUSED,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else if (control.cancelled.get()) {
                    runCatching { tempFile.delete() }
                    persist(
                        entity.copy(
                            status = DownloadStatus.CANCELLED,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
        }

        fatalError.get()?.let { throw it }

        if (!pool.allDone()) {
            throw IOException("Download ended incomplete (${pool.totalDownloaded()} / ${entity.totalBytes})")
        }

        val finalFile = File(entity.savePath)
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }

        val sha = if (!entity.expectedSha256.isNullOrBlank()) computeSha256(finalFile) else null
        val mismatch = !entity.expectedSha256.isNullOrBlank() &&
            !entity.expectedSha256.equals(sha, ignoreCase = true)

        persist(
            entity.copy(
                downloadedBytes = entity.totalBytes,
                computedSha256 = sha,
                segmentsJson = DownloadEntity.serializeSegments(pool.snapshot()),
                status = if (mismatch) DownloadStatus.FAILED else DownloadStatus.COMPLETED,
                errorMessage = if (mismatch) "SHA-256 mismatch (got $sha)" else null,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (mismatch) {
            LuminaLogger.e("Verify", "${entity.fileName} SHA-256 mismatch!")
        } else {
            LuminaLogger.i("Engine", "Completed ${entity.fileName} (${entity.totalBytes} bytes)")
        }
    }

    private suspend fun runWorker(
        workerIdx: Int,
        entity: DownloadEntity,
        pool: SegmentPool,
        channel: FileChannel,
        initialSlot: SegmentPool.Slot?,
        initialResponse: Response?,
        activeWorkers: AtomicInteger,
        targetConnections: AtomicInteger,
        speedTracker: SpeedTracker,
        control: ActiveJob,
        fatalError: AtomicReferenceError
    ) {
        var currentSlot = initialSlot
        var pendingResponse = initialResponse
        var consecutiveFailures = 0
        var useOriginalUrl = false
        val hostKey = runCatching { java.net.URL(entity.finalUrl ?: entity.url).host.lowercase() }.getOrDefault("")

        while (coroutineContextActive(control) && fatalError.get() == null) {
            if (workerIdx >= targetConnections.get() && currentSlot == null) {
                break
            }

            val slot = currentSlot ?: pool.claimOrSteal() ?: break
            currentSlot = null

            activeWorkers.incrementAndGet()
            try {
                if (pendingResponse != null) {
                    val resp = pendingResponse
                    pendingResponse = null
                    streamIntoSlot(resp, slot, channel, speedTracker, control)
                    consecutiveFailures = 0
                } else {
                    val rangeStart = slot.pos.get()
                    val rangeEnd = slot.end.get() - 1
                    if (rangeStart <= rangeEnd) {
                        val requestUrl = if (useOriginalUrl) entity.url else (entity.finalUrl ?: entity.url)
                        val reqBuilder = buildRequest(
                            entity = entity,
                            url = requestUrl,
                            rangeHeader = "bytes=$rangeStart-$rangeEnd"
                        )

                        val validator = entity.eTag?.takeIf { !it.startsWith("W/") } ?: entity.lastModified
                        if (validator != null) {
                            reqBuilder.header("If-Range", validator)
                        }

                        globalConnSemaphore.withPermit {
                            val workerCall = client.newCall(reqBuilder.build())
                            control.calls.add(workerCall)
                            try {
                                workerCall.execute().use { resp ->
                                    when (resp.code) {
                                        206 -> {
                                            streamIntoSlot(resp, slot, channel, speedTracker, control)
                                            consecutiveFailures = 0
                                        }
                                        200 -> {
                                            fatalError.setIfNull(
                                                IOException("Server file changed or does not support range resume (HTTP 200)")
                                            )
                                            pool.release(slot)
                                            return
                                        }
                                        429, 503 -> {
                                            if (workerIdx > 0 && activeWorkers.get() > 1) {
                                                val next = targetConnections.updateAndGet { cur -> maxOf(1, cur / 2) }
                                                if (hostKey.isNotEmpty()) hostConcurrencyCaps[hostKey] = next
                                            }
                                            throw RetryableHttpException(resp.code)
                                        }
                                        401, 403, 404, 410 -> {
                                            if (!useOriginalUrl && requestUrl != entity.url) {
                                                useOriginalUrl = true
                                                throw RetryableHttpException(resp.code)
                                            }
                                            if (workerIdx > 0 && resp.code == 403) {
                                                val next = targetConnections.updateAndGet { cur -> maxOf(1, cur / 2) }
                                                if (hostKey.isNotEmpty()) hostConcurrencyCaps[hostKey] = next
                                                throw RetryableHttpException(resp.code)
                                            }
                                            fatalError.setIfNull(IOException("HTTP ${resp.code} ${resp.message}"))
                                            pool.release(slot)
                                            return
                                        }
                                        else -> throw RetryableHttpException(resp.code)
                                    }
                                }
                            } finally {
                                control.calls.remove(workerCall)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                pool.release(slot)
                throw e
            } catch (e: Exception) {
                pool.release(slot)
                if (!coroutineContextActive(control)) return
                if (workerIdx > 0 && targetConnections.get() > 4) {
                    val next = targetConnections.updateAndGet { cur -> (cur * 3 / 4).coerceAtLeast(4) }
                    LuminaLogger.w("Engine", "Worker #$workerIdx error (${e.message}), scaling connections to $next")
                }
                consecutiveFailures++
                if (consecutiveFailures > MAX_RETRIES) {
                    fatalError.setIfNull(e)
                    return
                }
                val backoffMs = min(30_000L, 500L * (1L shl min(consecutiveFailures, 6))) +
                    Random.nextLong(0, 300L)
                delay(backoffMs)
            } finally {
                activeWorkers.decrementAndGet()
            }
        }
    }

    private fun streamIntoSlot(
        response: Response,
        slot: SegmentPool.Slot,
        channel: FileChannel,
        speedTracker: SpeedTracker,
        control: ActiveJob
    ) {
        val body = response.body ?: throw IOException("Empty response body")
        val buffer = ByteArray(BUFFER_SIZE)
        body.byteStream().use { input ->
            while (coroutineContextActive(control)) {
                val end = slot.end.get()
                val pos = slot.pos.get()
                val remaining = end - pos
                if (remaining <= 0L) break

                val hasCap = globalRateLimiter.getLimit() > 0L
                val maxChunk = if (hasCap) RATE_CHUNK_SIZE.toLong() else buffer.size.toLong()
                val toRead = min(maxChunk, remaining).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read == -1) {
                    if (slot.pos.get() < slot.end.get()) {
                        throw IOException("Unexpected EOF at ${slot.pos.get()} / ${slot.end.get()}")
                    }
                    break
                }

                if (hasCap) {
                    globalRateLimiter.acquire(read)
                }

                val currentEnd = slot.end.get()
                val currentPos = slot.pos.get()
                val allowed = min(read.toLong(), (currentEnd - currentPos).coerceAtLeast(0L)).toInt()
                if (allowed <= 0) break

                val bb = ByteBuffer.wrap(buffer, 0, allowed)
                var writeOffset = currentPos
                while (bb.hasRemaining()) {
                    writeOffset += channel.write(bb, writeOffset)
                }
                slot.pos.addAndGet(allowed.toLong())
                speedTracker.add(allowed.toLong())

                if (allowed < read) {
                    break
                }
            }
        }
    }

    private suspend fun persist(entity: DownloadEntity) {
        if (activeJobs[entity.id]?.cancelled?.get() == true) return
        persistence.updateEntity(entity)
        onStateChanged(entity)
    }

    private fun coroutineContextActive(control: ActiveJob): Boolean =
        !control.paused.get() && !control.cancelled.get()

    private class RetryableHttpException(code: Int) : IOException("HTTP $code")

    private class AtomicReferenceError {
        private val ref = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        fun setIfNull(t: Throwable) {
            ref.compareAndSet(null, t)
        }
        fun get(): Throwable? = ref.get()
    }

    private class SpeedTracker {
        private val bytesSinceLast = AtomicLong(0L)
        private val lastSampleMs = AtomicLong(System.currentTimeMillis())

        fun add(bytes: Long) {
            bytesSinceLast.addAndGet(bytes)
        }

        fun sampleBytesPerSec(): Long {
            val now = System.currentTimeMillis()
            val prev = lastSampleMs.getAndSet(now)
            val elapsedMs = (now - prev).coerceAtLeast(1L)
            val bytes = bytesSinceLast.getAndSet(0L)
            return (bytes * 1000L) / elapsedMs
        }
    }

    companion object {
        private const val BUFFER_SIZE = 128 * 1024 // 128 KiB (LeiFetch/NSFX-inspired bulk I/O)
        private const val RATE_CHUNK_SIZE = 16 * 1024 // 16 KiB per limiter acquire
        private const val TELEMETRY_INTERVAL_MS = 250L
        private const val PERSIST_INTERVAL_MS = 2000L
        private const val MAX_RETRIES = 6
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun computeSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            file.inputStream().use { input ->
                while (true) {
                    val r = input.read(buf)
                    if (r == -1) break
                    digest.update(buf, 0, r)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun parseTotalBytes(response: Response): Long {
            val contentRange = response.header("Content-Range")
            if (contentRange != null) {
                val slashIdx = contentRange.lastIndexOf('/')
                if (slashIdx != -1) {
                    val totalStr = contentRange.substring(slashIdx + 1).trim()
                    if (totalStr != "*") {
                        totalStr.toLongOrNull()?.let { return it }
                    }
                }
            }
            return response.header("Content-Length")?.toLongOrNull() ?: -1L
        }

        fun resolveFileName(response: Response, url: String, fallback: String): String {
            val disposition = response.header("Content-Disposition")
            if (disposition != null) {
                val utf8Match = Regex("filename\\*=UTF-8''([^;\\s]+)", RegexOption.IGNORE_CASE)
                    .find(disposition)
                if (utf8Match != null) {
                    val decoded = runCatching { URLDecoder.decode(utf8Match.groupValues[1], "UTF-8") }.getOrNull()
                    if (!decoded.isNullOrBlank()) return sanitizeFileName(decoded)
                }
                val plainMatch = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
                    .find(disposition)
                if (plainMatch != null) {
                    val name = plainMatch.groupValues[1].trim()
                    if (name.isNotBlank()) return sanitizeFileName(name)
                }
            }

            val pathName = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
            if (pathName.isNotBlank() && pathName.contains('.')) {
                return sanitizeFileName(runCatching { URLDecoder.decode(pathName, "UTF-8") }.getOrDefault(pathName))
            }

            return fallback.ifBlank { "download_${System.currentTimeMillis()}" }
        }

        private fun sanitizeFileName(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "download" }

        private fun uniqueFile(dir: File, name: String): File {
            var candidate = File(dir, name)
            if (!candidate.exists() && !File(dir, "$name.luminapart").exists()) {
                return candidate
            }
            val dotIdx = name.lastIndexOf('.')
            val base = if (dotIdx > 0) name.substring(0, dotIdx) else name
            val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
            var index = 1
            while (candidate.exists() || File(dir, "${candidate.name}.luminapart").exists()) {
                candidate = File(dir, "$base ($index)$ext")
                index++
            }
            return candidate
        }
    }
}
