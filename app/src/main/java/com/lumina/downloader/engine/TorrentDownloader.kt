package com.lumina.downloader.engine

import com.lumina.downloader.data.DownloadEntity
import com.lumina.downloader.data.DownloadStatus
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.ProxyType
import com.lumina.downloader.data.SegmentState
import com.lumina.downloader.util.LuminaLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.settings_pack
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Non-blocking BitTorrent / Magnet / Private Tracker (PT) downloader powered by libtorrent4j.
 * Uses direct SessionManager.download(magnetUri) instead of blocking fetchMagnet(),
 * applies Lumina's proxy configuration directly to libtorrent, and reports live multi-bucket progress.
 */
object TorrentDownloader {

    private var session: SessionManager? = null

    @Volatile
    private var proxyType: ProxyType = ProxyType.NONE
    @Volatile
    private var proxyHost: String = ""
    @Volatile
    private var proxyPort: Int = 0

    private val fallbackPublicTrackers = listOf(
        "https://tracker.tamersunion.org:443/announce",
        "https://tracker.gbitt.info:443/announce",
        "https://tracker.opentrackr.org:443/announce",
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://open.stealth.si:80/announce",
        "udp://tracker.dler.org:6969/announce"
    )

    fun isTorrentOrMagnet(url: String): Boolean {
        val trimmed = url.trim().lowercase()
        val cleanPath = trimmed.substringBefore('?').substringBefore('#')
        return trimmed.startsWith("magnet:?") || cleanPath.endsWith(".torrent")
    }

    @Synchronized
    fun updateProxy(type: ProxyType, host: String, port: Int) {
        proxyType = type
        proxyHost = host.trim()
        proxyPort = port.coerceIn(0, 65535)
        session?.takeIf { it.isRunning }?.let { sm ->
            runCatching {
                val sp = SettingsPack()
                applyProxyToSettings(sp)
                sm.applySettings(sp)
            }
        }
    }

    private fun applyProxyToSettings(sp: SettingsPack, forceDirect: Boolean = false) {
        val effectiveHost = proxyHost.ifBlank { "127.0.0.1" }
        val effectivePort = proxyPort.coerceIn(1, 65535)
        // Airport/sing-box proxy nodes (AnyTLS/VLESS/etc.) and HTTP proxies typically drop P2P/UDP/DHT.
        // Use direct P2P + DHT + HTTPS WebSeeds for NODE/HTTP/NONE, and only route P2P via explicit SOCKS5.
        if (!forceDirect && proxyType == ProxyType.SOCKS && effectiveHost.isNotBlank()) {
            sp.setInteger(settings_pack.int_types.proxy_type.swigValue(), settings_pack.proxy_type_t.socks5.swigValue())
            sp.setString(settings_pack.string_types.proxy_hostname.swigValue(), effectiveHost)
            sp.setInteger(settings_pack.int_types.proxy_port.swigValue(), effectivePort)
            sp.setBoolean(settings_pack.bool_types.proxy_hostnames.swigValue(), true)
            sp.setBoolean(settings_pack.bool_types.proxy_peer_connections.swigValue(), true)
            sp.setBoolean(settings_pack.bool_types.proxy_tracker_connections.swigValue(), true)
        } else {
            sp.setInteger(settings_pack.int_types.proxy_type.swigValue(), settings_pack.proxy_type_t.none.swigValue())
            sp.setString(settings_pack.string_types.proxy_hostname.swigValue(), "")
            sp.setInteger(settings_pack.int_types.proxy_port.swigValue(), 0)
        }
    }

    @Synchronized
    private fun ensureSession(rateLimitBytesPerSec: Long): SessionManager {
        val existing = session
        if (existing != null && existing.isRunning) {
            applyRateLimit(existing, rateLimitBytesPerSec)
            return existing
        }
        val sp = SettingsPack().apply {
            setBoolean(settings_pack.bool_types.enable_dht.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_outgoing_utp.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_incoming_utp.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_outgoing_tcp.swigValue(), true)
            setBoolean(settings_pack.bool_types.enable_incoming_tcp.swigValue(), true)
            setBoolean(settings_pack.bool_types.announce_to_all_trackers.swigValue(), true)
            setBoolean(settings_pack.bool_types.announce_to_all_tiers.swigValue(), true)
            // Critical on Android: OpenSSL inside libtorrent4j cannot access Android system CA store,
            // so validate_https_trackers=true breaks HTTPS trackers & HTTPS WebSeeds (e.g. Ubuntu/Sintel).
            setBoolean(settings_pack.bool_types.validate_https_trackers.swigValue(), false)
            setBoolean(settings_pack.bool_types.ssrf_mitigation.swigValue(), false)
            setBoolean(settings_pack.bool_types.listen_system_port_fallback.swigValue(), true)
            setBoolean(settings_pack.bool_types.prefer_udp_trackers.swigValue(), false)
            // Prefer TCP over uTP LEDBAT so high-jitter mobile WiFi/5G doesn't throttle speed down to KB/s
            setInteger(
                settings_pack.int_types.mixed_mode_algorithm.swigValue(),
                settings_pack.bandwidth_mixed_algo_t.prefer_tcp.swigValue()
            )
            setInteger(settings_pack.int_types.connection_speed.swigValue(), 80)
            setInteger(settings_pack.int_types.torrent_connect_boost.swigValue(), 40)
            setInteger(settings_pack.int_types.unchoke_slots_limit.swigValue(), 16)
            setInteger(settings_pack.int_types.max_queued_disk_bytes.swigValue(), 4 * 1024 * 1024)
            setInteger(settings_pack.int_types.send_buffer_watermark.swigValue(), 1024 * 1024)
            setInteger(settings_pack.int_types.max_web_seed_connections.swigValue(), 8)
            setInteger(settings_pack.int_types.urlseed_pipeline_size.swigValue(), 8)
            listenInterfaces("0.0.0.0:6881,[::]:6881")
            setString(
                settings_pack.string_types.dht_bootstrap_nodes.swigValue(),
                "dht.libtorrent.org:25401,router.bittorrent.com:6881,router.utorrent.com:6881,dht.transmissionbt.com:6881,dht.aelitis.com:6881"
            )
            downloadRateLimit(if (rateLimitBytesPerSec > 0L) rateLimitBytesPerSec.toInt() else 0)
            uploadRateLimit(0)
            connectionsLimit(120)
            activeDownloads(4)
            maxPeerlistSize(500)
            applyProxyToSettings(this)
        }
        val params = SessionParams(sp).apply {
            // Critical on Android FUSE storage: libtorrent 2.x mmap disk I/O triggers SIGBUS native crashes
            // and write stalls on /storage/emulated/0; POSIX pread/pwrite is rock-solid on Android.
            setPosixDiskIO()
        }
        val sm = SessionManager()
        sm.start(params)
        session = sm
        return sm
    }

    private fun applyRateLimit(sm: SessionManager, limitBytes: Long) {
        runCatching {
            val sp = SettingsPack().apply {
                downloadRateLimit(if (limitBytes > 0L) limitBytes.toInt() else 0)
            }
            sm.applySettings(sp)
        }
    }

    private fun enrichMagnetTrackers(magnetUri: String): String {
        val lower = magnetUri.lowercase()
        val extras = fallbackPublicTrackers
            .filter { tr -> !lower.contains(tr.lowercase()) }
            .joinToString("") { tr -> "&tr=${URLEncoder.encode(tr, "UTF-8")}" }
        return magnetUri + extras
    }

    private fun buildProgressSegments(doneBytes: Long, totalBytes: Long): List<SegmentState> {
        if (totalBytes <= 0L) return emptyList()
        val buckets = 16
        val clampedDone = doneBytes.coerceIn(0L, totalBytes)
        return List(buckets) { idx ->
            val start = (idx.toLong() * totalBytes) / buckets
            val end = (((idx + 1).toLong() * totalBytes) / buckets).coerceAtLeast(start + 1L)
            val pos = clampedDone.coerceIn(start, end)
            SegmentState(idx, start, pos, end)
        }
    }

    suspend fun download(
        entity: DownloadEntity,
        client: OkHttpClient,
        rateLimitBytesPerSec: Long,
        userAgent: String,
        paused: AtomicBoolean,
        cancelled: AtomicBoolean,
        activeCalls: CopyOnWriteArrayList<Call> = CopyOnWriteArrayList(),
        onMetrics: (LiveDownloadMetrics) -> Unit,
        onPersist: suspend (DownloadEntity) -> Unit
    ) {
        onMetrics(
            LiveDownloadMetrics(
                id = entity.id,
                speedBytesPerSec = 0L,
                activeConnections = 1,
                downloadedBytes = entity.downloadedBytes,
                totalBytes = entity.totalBytes
            )
        )

        val sm = ensureSession(rateLimitBytesPerSec)
        val saveDir = File(entity.savePath).parentFile ?: File(entity.savePath)
        saveDir.mkdirs()

        val rawUrl = entity.url.trim()
        var currentEntity = entity
        var totalSize = entity.totalBytes.coerceAtLeast(0L)
        var hasMetadata = false
        val activeHandle: TorrentHandle

        if (rawUrl.startsWith("magnet:", ignoreCase = true)) {
            val enrichedMagnet = enrichMagnetTrackers(rawUrl)
            val ec = error_code()
            val parsedParams = libtorrent.parse_magnet_uri(enrichedMagnet, ec)
            if (ec.value() != 0) {
                throw IOException("无法解析磁力链接: ${ec.message()}")
            }
            val infoHash = Sha1Hash(parsedParams.info_hashes.get_best())
            LuminaLogger.i("BT/PT", "Adding magnet directly: ${infoHash.toHex()}")

            // Add directly to session (non-blocking, instant cancel/pause, zero peer drop!)
            sm.download(enrichedMagnet, saveDir, TorrentFlags.AUTO_MANAGED)
            var found: TorrentHandle? = null
            repeat(60) {
                if (paused.get() || cancelled.get()) throw CancellationException("Stopped")
                found = sm.find(infoHash)
                if (found != null && found!!.isValid) return@repeat
                delay(50L)
            }
            activeHandle = found?.takeIf { it.isValid }
                ?: throw IOException("无法挂载磁力任务句柄")

            currentEntity = currentEntity.copy(
                status = DownloadStatus.DOWNLOADING,
                resumable = true,
                updatedAt = System.currentTimeMillis()
            )
            if (!cancelled.get()) onPersist(currentEntity)
        } else {
            LuminaLogger.i("BT/PT", "Fetching .torrent file: $rawUrl")
            val torrentBytes = when {
                rawUrl.startsWith("file://", ignoreCase = true) -> {
                    val localFile = File(rawUrl.removePrefix("file://"))
                    if (!localFile.exists()) throw IOException("本地种子文件不存在")
                    localFile.readBytes()
                }
                else -> fetchTorrentBytes(client, entity, rawUrl, userAgent, paused, cancelled, activeCalls)
            }

            if (paused.get() || cancelled.get()) throw CancellationException("Stopped")

            val ti = runCatching { TorrentInfo.bdecode(torrentBytes) }.getOrElse {
                throw IOException("无效的 .torrent 种子文件格式（非合法 Bencode 数据）")
            }
            val torrentName = ti.name().ifBlank { entity.fileName }
            totalSize = ti.totalSize().coerceAtLeast(0L)
            val targetPath = File(saveDir, torrentName).absolutePath
            hasMetadata = true

            currentEntity = currentEntity.copy(
                fileName = torrentName,
                savePath = targetPath,
                category = FileCategory.fromFileName(torrentName),
                totalBytes = totalSize,
                resumable = true,
                status = DownloadStatus.DOWNLOADING,
                updatedAt = System.currentTimeMillis()
            )
            if (!cancelled.get()) onPersist(currentEntity)
            onMetrics(
                LiveDownloadMetrics(
                    id = entity.id,
                    speedBytesPerSec = 0L,
                    activeConnections = 1,
                    downloadedBytes = currentEntity.downloadedBytes,
                    totalBytes = totalSize,
                    segments = buildProgressSegments(currentEntity.downloadedBytes, totalSize)
                )
            )
            LuminaLogger.i("BT/PT", "Downloading $torrentName ($totalSize bytes, private=${ti.isPrivate})")

            sm.download(ti, saveDir)
            var found: TorrentHandle? = null
            repeat(60) {
                if (paused.get() || cancelled.get()) throw CancellationException("Stopped")
                found = sm.find(ti.infoHash())
                if (found != null && found!!.isValid) return@repeat
                delay(50L)
            }
            activeHandle = found?.takeIf { it.isValid }
                ?: throw IOException("无法挂载 BT/PT 任务句柄")

            // For public (non-PT) torrents, append live fallback trackers so older torrents find peers reliably
            if (!ti.isPrivate) {
                fallbackPublicTrackers.forEach { tr ->
                    runCatching { activeHandle.addTracker(AnnounceEntry(tr)) }
                }
            }
        }

        // Ensure handle is actively running and announces immediately
        runCatching {
            activeHandle.unsetFlags(TorrentFlags.PAUSED)
            activeHandle.resume()
            activeHandle.forceReannounce()
            activeHandle.forceDHTAnnounce()
        }

        val speedHistory = ArrayDeque<Long>(32)
        var tick = 0
        var noMetadataTicks = 0
        var fellBackToDirectP2p = false
        var completedNormally = false

        try {
            while (!paused.get() && !cancelled.get()) {
                delay(500L)
                if (!sm.isRunning || !activeHandle.isValid) {
                    throw IOException("BT/PT 句柄意外失效")
                }
                val st = activeHandle.status()
                val err = st.errorCode()
                if (err != null && err.isError) {
                    throw IOException("BT/PT 错误: $err")
                }

                // Detect metadata arrival on magnet links seamlessly without dropping connected peers!
                if (!hasMetadata && st.hasMetadata()) {
                    val ti = runCatching { activeHandle.torrentFile() }.getOrNull()
                    if (ti != null && ti.isValid) {
                        hasMetadata = true
                        val resolvedName = ti.name().ifBlank { currentEntity.fileName }
                        totalSize = ti.totalSize().coerceAtLeast(st.totalWanted().coerceAtLeast(0L))
                        currentEntity = currentEntity.copy(
                            fileName = resolvedName,
                            savePath = File(saveDir, resolvedName).absolutePath,
                            category = FileCategory.fromFileName(resolvedName),
                            totalBytes = totalSize,
                            status = DownloadStatus.DOWNLOADING,
                            updatedAt = System.currentTimeMillis()
                        )
                        if (!cancelled.get()) onPersist(currentEntity)
                        LuminaLogger.i("BT/PT", "Magnet metadata resolved: $resolvedName ($totalSize bytes)")
                    }
                }

                if (!hasMetadata) {
                    noMetadataTicks++
                    if (noMetadataTicks % 30 == 0) {
                        runCatching {
                            activeHandle.forceReannounce()
                            activeHandle.forceDHTAnnounce()
                        }
                    }
                }

                val effectiveTotal = maxOf(totalSize, st.totalWanted().coerceAtLeast(0L))
                val doneBytes = maxOf(st.totalWantedDone().coerceAtLeast(0L), st.totalDone().coerceAtLeast(0L))
                val payloadRate = st.downloadPayloadRate().toLong().coerceAtLeast(0L)
                val totalRate = st.downloadRate().toLong().coerceAtLeast(0L)
                val rate = maxOf(payloadRate, totalRate)
                val peers = maxOf(st.numPeers(), st.numConnections())

                if (speedHistory.size >= 30) speedHistory.removeFirst()
                speedHistory.addLast(rate)

                onMetrics(
                    LiveDownloadMetrics(
                        id = entity.id,
                        speedBytesPerSec = rate,
                        activeConnections = peers,
                        downloadedBytes = doneBytes,
                        totalBytes = effectiveTotal,
                        segments = buildProgressSegments(doneBytes, effectiveTotal),
                        speedHistory = speedHistory.toList()
                    )
                )

                tick++
                if (tick == 20 && !fellBackToDirectP2p && proxyType == ProxyType.SOCKS && peers == 0 && doneBytes == 0L) {
                    fellBackToDirectP2p = true
                    LuminaLogger.w("BT/PT", "SOCKS5 proxy yielded 0 peers after 10s, falling back to direct P2P")
                    runCatching {
                        val directSp = SettingsPack()
                        applyProxyToSettings(directSp, forceDirect = true)
                        sm.applySettings(directSp)
                        activeHandle.forceReannounce()
                        activeHandle.forceDHTAnnounce()
                    }
                }
                if (tick % 4 == 0 && !cancelled.get()) {
                    currentEntity = currentEntity.copy(
                        downloadedBytes = doneBytes,
                        totalBytes = effectiveTotal,
                        updatedAt = System.currentTimeMillis()
                    )
                    onPersist(currentEntity)
                }
                if (tick % 12 == 0) {
                    val dhtNodes = runCatching { sm.stats().dhtNodes() }.getOrDefault(0L)
                    LuminaLogger.i(
                        "BT/PT",
                        "${st.state()} • peers=$peers seeds=${st.numSeeds()} dht=$dhtNodes • $doneBytes / $effectiveTotal (${(st.progress() * 100f).toInt()}%)"
                    )
                }

                if (hasMetadata && (st.isFinished || st.isSeeding)) {
                    totalSize = effectiveTotal.coerceAtLeast(doneBytes)
                    completedNormally = true
                    break
                }
            }
        } finally {
            // Always clean up native handle even when delay() throws CancellationException on Pause/Delete!
            withContext(NonCancellable) {
                if (cancelled.get()) {
                    runCatching { if (activeHandle.isValid) sm.remove(activeHandle) }
                } else if (paused.get()) {
                    val doneBytes = runCatching {
                        if (activeHandle.isValid) {
                            val st = activeHandle.status()
                            maxOf(st.totalWantedDone(), st.totalDone()).coerceAtLeast(0L)
                        } else currentEntity.downloadedBytes
                    }.getOrDefault(currentEntity.downloadedBytes)
                    runCatching {
                        if (activeHandle.isValid) {
                            activeHandle.unsetFlags(TorrentFlags.AUTO_MANAGED)
                            activeHandle.pause()
                        }
                    }
                    onPersist(
                        currentEntity.copy(
                            downloadedBytes = doneBytes,
                            status = DownloadStatus.PAUSED,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else if (completedNormally) {
                    runCatching {
                        if (activeHandle.isValid) {
                            activeHandle.unsetFlags(TorrentFlags.AUTO_MANAGED)
                            activeHandle.pause()
                        }
                    }
                }
            }
        }

        if (paused.get()) throw CancellationException("Paused")
        if (cancelled.get()) throw CancellationException("Cancelled")

        onPersist(
            currentEntity.copy(
                totalBytes = totalSize,
                downloadedBytes = totalSize,
                status = DownloadStatus.COMPLETED,
                segmentsJson = "[]",
                updatedAt = System.currentTimeMillis()
            )
        )
        LuminaLogger.i("BT/PT", "Completed ${currentEntity.fileName} ($totalSize bytes)")
    }

    private suspend fun fetchTorrentBytes(
        client: OkHttpClient,
        entity: DownloadEntity,
        url: String,
        userAgent: String,
        paused: AtomicBoolean,
        cancelled: AtomicBoolean,
        activeCalls: CopyOnWriteArrayList<Call>
    ): ByteArray {
        var lastErr: IOException? = null
        for (attempt in 1..3) {
            if (paused.get() || cancelled.get()) throw CancellationException("Stopped")
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", entity.userAgent?.takeIf { it.isNotBlank() } ?: userAgent)
                .header("Accept", "application/x-bittorrent, */*")
                .build()
            val effectiveClient = if (attempt == 3 && proxyType != ProxyType.NONE) {
                client.newBuilder().proxy(java.net.Proxy.NO_PROXY).build()
            } else {
                client
            }
            val call = effectiveClient.newCall(req)
            activeCalls.add(call)
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("获取 .torrent 失败: HTTP ${resp.code}")
                    val ct = resp.header("Content-Type")?.lowercase().orEmpty()
                    if (ct.contains("text/html")) {
                        throw IOException("种子链接返回的是 HTML 网页，非有效的 .torrent 文件")
                    }
                    return resp.body?.bytes() ?: throw IOException("种子文件内容为空")
                }
            } catch (e: IOException) {
                lastErr = e
                if (paused.get() || cancelled.get()) throw CancellationException("Stopped")
                if (attempt < 3) delay(500L * attempt)
            } finally {
                activeCalls.remove(call)
            }
        }
        throw lastErr ?: IOException("无法下载 .torrent 种子文件")
    }
}
