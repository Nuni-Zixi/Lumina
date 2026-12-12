package com.lumina.downloader.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.lumina.downloader.engine.EnginePersistence
import com.lumina.downloader.engine.LiveDownloadMetrics
import com.lumina.downloader.engine.LuminaEngine
import com.lumina.downloader.engine.RateLimiter
import com.lumina.downloader.proxy.NodeUriParser
import com.lumina.downloader.proxy.ProxyNode
import com.lumina.downloader.proxy.SingBoxProxyManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.UUID

class DownloadRepository(private val context: Context) {

    private val dao = LuminaDatabase.getInstance(context).downloadDao()
    val settingsStore = SettingsStore(context)

    private val rateLimiter = RateLimiter(settingsStore.settings.value.globalSpeedLimitBytesPerSec)

    private val persistence = object : EnginePersistence {
        override suspend fun updateEntity(entity: DownloadEntity) {
            dao.upsert(entity)
        }

        override suspend fun getEntity(id: String): DownloadEntity? = dao.getById(id)
    }

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val engine = LuminaEngine(
        persistence = persistence,
        globalRateLimiter = rateLimiter,
        onStateChanged = { entity ->
            if (entity.status == DownloadStatus.COMPLETED) {
                repoScope.launch {
                    exportToPublicDownloads(File(entity.savePath), entity.fileName)
                }
            }
        }
    ).apply {
        val s = settingsStore.settings.value
        setProxy(buildJavaProxy(s.proxyType, s.proxyHost, s.proxyPort))
        if (s.proxyType == ProxyType.NODE && s.activeNodeId != null) {
            val node = ProxyNode.listFromJson(s.proxyNodesJson).find { it.id == s.activeNodeId }
            if (node != null) {
                repoScope.launch { SingBoxProxyManager.ensureStarted(context, node) }
            }
        }
    }

    val allDownloads: Flow<List<DownloadEntity>> = dao.observeAll()
    val liveMetrics: StateFlow<Map<String, LiveDownloadMetrics>> = engine.liveMetrics

    fun updateProxy(type: ProxyType, host: String, port: Int) {
        val cleanHost = host.trim()
        val safePort = port.coerceIn(1, 65535)
        settingsStore.update {
            it.copy(
                proxyType = type,
                proxyHost = cleanHost,
                proxyPort = safePort,
                githubProxyEnabled = if (type != ProxyType.NONE) false else it.githubProxyEnabled
            )
        }
        if (type == ProxyType.NODE) {
            val s = settingsStore.settings.value
            val node = ProxyNode.listFromJson(s.proxyNodesJson).find { it.id == s.activeNodeId }
            if (node != null) {
                repoScope.launch { SingBoxProxyManager.ensureStarted(context, node) }
            }
        } else {
            SingBoxProxyManager.stop()
        }
        engine.setProxy(buildJavaProxy(type, cleanHost, safePort))
    }

    fun selectProxyNode(node: ProxyNode) {
        settingsStore.update {
            it.copy(
                proxyType = ProxyType.NODE,
                activeNodeId = node.id,
                githubProxyEnabled = false
            )
        }
        repoScope.launch { SingBoxProxyManager.ensureStarted(context, node) }
        engine.setProxy(buildJavaProxy(ProxyType.NODE, "", SingBoxProxyManager.LOCAL_PROXY_PORT))
    }

    private fun buildJavaProxy(type: ProxyType, host: String, port: Int): Proxy {
        if (type == ProxyType.NODE) {
            com.lumina.downloader.engine.TorrentDownloader.updateProxy(
                ProxyType.NODE,
                SingBoxProxyManager.LOCAL_PROXY_HOST,
                SingBoxProxyManager.LOCAL_PROXY_PORT
            )
            return Proxy(
                Proxy.Type.SOCKS,
                InetSocketAddress.createUnresolved(SingBoxProxyManager.LOCAL_PROXY_HOST, SingBoxProxyManager.LOCAL_PROXY_PORT)
            )
        }
        val trimmed = host.trim()
        if (type == ProxyType.NONE || trimmed.isBlank()) {
            com.lumina.downloader.engine.TorrentDownloader.updateProxy(ProxyType.NONE, "", 0)
            return Proxy.NO_PROXY
        }
        com.lumina.downloader.engine.TorrentDownloader.updateProxy(type, trimmed, port.coerceIn(1, 65535))
        val javaType = when (type) {
            ProxyType.HTTP -> Proxy.Type.HTTP
            ProxyType.SOCKS -> Proxy.Type.SOCKS
            ProxyType.NONE, ProxyType.NODE -> return Proxy.NO_PROXY
        }
        return runCatching {
            Proxy(javaType, InetSocketAddress.createUnresolved(trimmed, port.coerceIn(1, 65535)))
        }.getOrDefault(Proxy.NO_PROXY)
    }

    fun setGlobalSpeedLimit(bytesPerSec: Long) {
        rateLimiter.setLimit(bytesPerSec)
        settingsStore.update { it.copy(globalSpeedLimitBytesPerSec = bytesPerSec) }
    }

    fun defaultDownloadDir(): File {
        val appExternal = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val luminaDir = if (appExternal != null) File(appExternal, "Lumina") else File(context.filesDir, "downloads")
        return luminaDir.apply { mkdirs() }
    }

    private fun exportToPublicDownloads(source: File, fileName: String) {
        if (!source.exists()) return
        if (source.isDirectory) {
            // Multi-file torrent folder: export contained regular files
            source.walkTopDown().filter { it.isFile && it.length() > 0L }.forEach { child ->
                exportSingleFileToPublicDownloads(child, child.name)
            }
            return
        }
        exportSingleFileToPublicDownloads(source, fileName)
    }

    private fun exportSingleFileToPublicDownloads(source: File, fileName: String) {
        if (!source.isFile) return
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val resolver = context.contentResolver

        val customUriStr = settingsStore.settings.value.customSaveDirUri
        if (customUriStr != null) {
            val exported = runCatching {
                val treeUri = Uri.parse(customUriStr)
                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val docUri = DocumentsContract.createDocument(resolver, parentDocUri, mime, fileName)
                if (docUri != null) {
                    resolver.openOutputStream(docUri)?.use { out ->
                        source.inputStream().use { input -> input.copyTo(out) }
                    }
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (exported) return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Lumina")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }

    suspend fun enqueue(
        url: String,
        fileName: String? = null,
        maxConnections: Int = settingsStore.settings.value.defaultConnections,
        referer: String? = null,
        userAgent: String? = null,
        cookies: String? = null,
        expectedSha256: String? = null
    ): DownloadEntity {
        val s = settingsStore.settings.value
        val finalUrl = if (s.githubProxyEnabled && SingBoxProxyManager.isGithubUrl(url)) {
            SingBoxProxyManager.applyGithubMirror(url, s.githubProxyUrl)
        } else {
            url
        }
        val dir = defaultDownloadDir()
        val magnetName = if (finalUrl.startsWith("magnet:", ignoreCase = true)) {
            Regex("[?&]dn=([^&]+)").find(finalUrl)?.groupValues?.get(1)?.let {
                runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrNull()
            }?.takeIf { it.isNotBlank() }
        } else null
        val guessedName = fileName?.takeIf { it.isNotBlank() }
            ?: magnetName
            ?: finalUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
                .takeIf { it.isNotBlank() && it.contains('.') }
            ?: "download_${System.currentTimeMillis()}"

        val targetFile = File(dir, guessedName)
        val tempFile = File(dir, "$guessedName.luminapart")

        val id = UUID.randomUUID().toString()
        val modeLabel = when (s.proxyType) {
            ProxyType.NONE -> if (s.githubProxyEnabled && SingBoxProxyManager.isGithubUrl(url)) "直连 (GitHub 代理)" else "直连"
            ProxyType.HTTP -> "HTTP (${s.proxyHost.ifBlank { "127.0.0.1" }}:${s.proxyPort})"
            ProxyType.SOCKS -> "SOCKS5 (${s.proxyHost.ifBlank { "127.0.0.1" }}:${s.proxyPort})"
            ProxyType.NODE -> {
                val activeNode = ProxyNode.listFromJson(s.proxyNodesJson).find { it.id == s.activeNodeId }
                if (activeNode != null) "节点 · ${activeNode.name}" else "节点代理"
            }
        }
        settingsStore.update { cur ->
            val obj = runCatching { org.json.JSONObject(cur.downloadProxyModesJson) }.getOrDefault(org.json.JSONObject())
            obj.put(id, modeLabel)
            cur.copy(downloadProxyModesJson = obj.toString())
        }

        val entity = DownloadEntity(
            id = id,
            url = finalUrl.trim(),
            fileName = guessedName,
            savePath = targetFile.absolutePath,
            tempPath = tempFile.absolutePath,
            category = FileCategory.fromFileName(guessedName),
            maxConnections = maxConnections.coerceIn(1, 512),
            referer = referer?.takeIf { it.isNotBlank() },
            userAgent = userAgent?.takeIf { it.isNotBlank() },
            cookies = cookies?.takeIf { it.isNotBlank() },
            expectedSha256 = expectedSha256?.trim()?.takeIf { it.isNotBlank() },
            status = DownloadStatus.QUEUED
        )
        dao.upsert(entity)
        return entity
    }

    suspend fun startOrResume(id: String) {
        val entity = dao.getById(id) ?: return
        if (!engine.isRunning(id)) {
            engine.start(entity)
        }
    }

    suspend fun refreshUrl(id: String, newUrl: String) {
        val entity = dao.getById(id) ?: return
        val wasRunning = engine.isRunning(id)
        if (wasRunning) {
            engine.pause(id)
        }
        dao.upsert(
            entity.copy(
                url = newUrl.trim(),
                finalUrl = newUrl.trim(),
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun verifySha256(id: String): String? = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext null
        val file = File(entity.savePath)
        if (!file.exists()) return@withContext null
        val hash = LuminaEngine.computeSha256(file)
        dao.upsert(entity.copy(computedSha256 = hash, updatedAt = System.currentTimeMillis()))
        hash
    }

    fun pause(id: String) {
        engine.pause(id)
    }

    suspend fun pauseAndSync(id: String) {
        if (engine.isRunning(id)) {
            engine.pause(id)
        } else {
            val entity = dao.getById(id)
            if (entity != null && entity.status.isActive) {
                dao.upsert(entity.copy(status = DownloadStatus.PAUSED, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    suspend fun pauseAll() {
        val active = dao.getActiveDownloads()
        for (item in active) {
            pauseAndSync(item.id)
        }
    }

    suspend fun cancelAndDelete(id: String, deleteFile: Boolean = false) = withContext(Dispatchers.IO) {
        engine.cancel(id)
        val entity = dao.getById(id)
        // Remove DB row immediately so UI responds instantaneously even if native sockets are closing
        dao.deleteById(id)
        engine.cancelAndAwait(id)
        if (entity != null) {
            runCatching { File(entity.tempPath).delete() }
            runCatching { File(entity.tempPath + ".hls_parts").deleteRecursively() }
            if (deleteFile) {
                runCatching { File(entity.savePath).deleteRecursively() }
            }
        }
    }

    suspend fun cancelKeepHistory(id: String, deleteFile: Boolean = false) = withContext(Dispatchers.IO) {
        engine.cancel(id)
        engine.cancelAndAwait(id)
        val entity = dao.getById(id) ?: return@withContext
        runCatching { File(entity.tempPath).delete() }
        runCatching { File(entity.tempPath + ".hls_parts").deleteRecursively() }
        if (deleteFile) {
            runCatching { File(entity.savePath).deleteRecursively() }
        }
        if (entity.status != DownloadStatus.COMPLETED) {
            dao.upsert(entity.copy(status = DownloadStatus.CANCELLED, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun recoverStaleActiveDownloads() {
        val stale = dao.getActiveDownloads()
        for (item in stale) {
            if (!engine.isRunning(item.id)) {
                dao.upsert(
                    item.copy(
                        status = DownloadStatus.PAUSED,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun clearFinished() {
        dao.clearFinished()
    }

    suspend fun clearAllDownloadData() {
        val all = dao.getActiveDownloads()
        for (item in all) {
            engine.cancelAndAwait(item.id)
            runCatching { File(item.tempPath).delete() }
        }
        dao.clearAll()
        settingsStore.update { it.copy(hiddenFromHomeIds = emptySet()) }
    }
}
