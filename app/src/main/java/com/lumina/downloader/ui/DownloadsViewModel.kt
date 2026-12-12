package com.lumina.downloader.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumina.downloader.LuminaApp
import com.lumina.downloader.data.AppLanguage
import com.lumina.downloader.data.DownloadEntity
import com.lumina.downloader.data.DownloadStatus
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.PageTransitionStyle
import com.lumina.downloader.data.LuminaAccent
import com.lumina.downloader.data.LuminaSettings
import com.lumina.downloader.data.ProxyType
import com.lumina.downloader.data.SegmentState
import com.lumina.downloader.data.ThemeMode
import com.lumina.downloader.proxy.NodeUriParser
import com.lumina.downloader.proxy.ProxyNode
import com.lumina.downloader.proxy.SingBoxProxyManager
import com.lumina.downloader.service.DownloadForegroundService
import com.lumina.downloader.util.LuminaLogEntry
import com.lumina.downloader.util.LuminaLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class DownloadFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    PAUSED("Paused"),
    COMPLETED("Completed")
}

data class DownloadUiItem(
    val entity: DownloadEntity,
    val speedBytesPerSec: Long,
    val activeConnections: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val segments: List<SegmentState>,
    val speedHistory: List<Long>
) {
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class DownloadsUiState(
    val items: List<DownloadUiItem> = emptyList(),
    val filter: DownloadFilter = DownloadFilter.ALL,
    val category: FileCategory = FileCategory.ALL,
    val searchQuery: String = "",
    val totalSpeedBytesPerSec: Long = 0L,
    val activeCount: Int = 0,
    val pausedCount: Int = 0
)

class DownloadsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LuminaApp
    private val repo = app.repository
    private val settingsStore = repo.settingsStore

    private val filterFlow = MutableStateFlow(DownloadFilter.ALL)
    private val categoryFlow = MutableStateFlow(FileCategory.ALL)
    private val searchFlow = MutableStateFlow("")

    private val _clipboardCandidate = MutableStateFlow<String?>(null)
    val clipboardCandidate: StateFlow<String?> = _clipboardCandidate.asStateFlow()
    private var lastDismissedClipboardUrl: String? = null

    init {
        viewModelScope.launch {
            repo.recoverStaleActiveDownloads()
        }
    }

    val settings: StateFlow<LuminaSettings> = settingsStore.settings
    val logs: StateFlow<List<LuminaLogEntry>> = LuminaLogger.logs

    val uiState: StateFlow<DownloadsUiState> = combine(
        repo.allDownloads,
        repo.liveMetrics,
        filterFlow,
        categoryFlow,
        searchFlow
    ) { entities, metricsMap, filter, category, query ->
        val allItems = entities.map { entity ->
            val live = metricsMap[entity.id]
            DownloadUiItem(
                entity = entity,
                speedBytesPerSec = if (entity.status.isActive) live?.speedBytesPerSec ?: 0L else 0L,
                activeConnections = if (entity.status.isActive) live?.activeConnections ?: 0 else 0,
                downloadedBytes = live?.downloadedBytes ?: entity.downloadedBytes,
                totalBytes = live?.totalBytes?.takeIf { it > 0 } ?: entity.totalBytes,
                segments = live?.segments ?: if (entity.status == DownloadStatus.PAUSED && entity.segmentsJson != "[]") {
                    entity.parseSegments()
                } else {
                    emptyList()
                },
                speedHistory = live?.speedHistory ?: emptyList()
            )
        }

        val trimmedQuery = query.trim().lowercase()
        val filtered = allItems.filter { item ->
            val statusOk = when (filter) {
                DownloadFilter.ALL -> true
                DownloadFilter.ACTIVE -> item.entity.status.isActive
                DownloadFilter.PAUSED -> item.entity.status == DownloadStatus.PAUSED
                DownloadFilter.COMPLETED -> item.entity.status == DownloadStatus.COMPLETED
            }
            val categoryOk = category == FileCategory.ALL || item.entity.category == category
            val queryOk = trimmedQuery.isEmpty() ||
                item.entity.fileName.lowercase().contains(trimmedQuery) ||
                item.entity.url.lowercase().contains(trimmedQuery)
            statusOk && categoryOk && queryOk
        }

        val activeItems = allItems.filter { it.entity.status.isActive }
        val pausedItems = allItems.filter { it.entity.status == DownloadStatus.PAUSED }
        DownloadsUiState(
            items = filtered,
            filter = filter,
            category = category,
            searchQuery = query,
            totalSpeedBytesPerSec = activeItems.sumOf { it.speedBytesPerSec },
            activeCount = activeItems.size,
            pausedCount = pausedItems.size
        )
    }
        .flowOn(Dispatchers.Default)
        .conflate()
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DownloadsUiState()
    )

    fun setFilter(filter: DownloadFilter) {
        filterFlow.value = filter
    }

    fun setCategory(category: FileCategory) {
        categoryFlow.value = category
    }

    fun setSearchQuery(query: String) {
        searchFlow.value = query
    }

    fun addDownload(
        url: String,
        fileName: String? = null,
        maxConnections: Int = settings.value.defaultConnections,
        referer: String? = null,
        cookies: String? = null,
        expectedSha256: String? = null
    ) {
        viewModelScope.launch {
            val entity = repo.enqueue(
                url = url,
                fileName = fileName,
                maxConnections = maxConnections,
                referer = referer,
                cookies = cookies,
                expectedSha256 = expectedSha256
            )
            DownloadForegroundService.startDownload(app, entity.id)
        }
    }

    fun addBatchDownloads(rawText: String, maxConnections: Int) {
        val urls = expandBatchUrls(rawText).filter {
            com.lumina.downloader.engine.UrlValidator.validate(it) is com.lumina.downloader.engine.UrlValidationResult.Valid
        }
        if (urls.isEmpty()) return
        viewModelScope.launch {
            for (url in urls) {
                val entity = repo.enqueue(url = url, maxConnections = maxConnections)
                DownloadForegroundService.startDownload(app, entity.id)
            }
        }
    }

    fun pause(id: String) {
        viewModelScope.launch {
            repo.pauseAndSync(id)
        }
    }

    fun resume(id: String) {
        DownloadForegroundService.startDownload(app, id)
    }

    fun pauseAll() {
        viewModelScope.launch { repo.pauseAll() }
    }

    fun resumeAllPaused() {
        viewModelScope.launch {
            val paused = uiState.value.items.filter { it.entity.status == DownloadStatus.PAUSED }
            for (item in paused) {
                DownloadForegroundService.startDownload(app, item.entity.id)
            }
        }
    }

    fun refreshUrl(id: String, newUrl: String) {
        viewModelScope.launch {
            repo.refreshUrl(id, newUrl)
            DownloadForegroundService.startDownload(app, id)
        }
    }

    fun verifySha256(id: String) {
        viewModelScope.launch {
            repo.verifySha256(id)
        }
    }

    fun delete(id: String, deleteFile: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.cancelAndDelete(id, deleteFile)
        }
    }

    fun clearFinished() {
        viewModelScope.launch {
            repo.clearFinished()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsStore.update { it.copy(themeMode = mode) }
    }

    fun setPureBlackDark(enabled: Boolean) {
        settingsStore.update { it.copy(pureBlackDark = enabled) }
    }

    fun setCustomColorEnabled(enabled: Boolean) {
        settingsStore.update {
            it.copy(
                customColorEnabled = enabled,
                monetEnabled = if (enabled) false else it.monetEnabled
            )
        }
    }

    fun setCustomColorArgb(argb: Long) {
        settingsStore.update { it.copy(customColorArgb = argb, customColorEnabled = true, monetEnabled = false) }
    }

    fun setLiquidGlassEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(liquidGlassEnabled = enabled) }
    }

    fun setWallpaperFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                val isVideo = mime.startsWith("video/")
                val ext = when {
                    isVideo -> "mp4"
                    mime.contains("gif") -> "gif"
                    mime.contains("webp") -> "webp"
                    else -> "jpg"
                }
                // Remove any old wallpaper file first
                settings.value.wallpaperPath?.let { runCatching { File(it).delete() } }
                val dest = File(app.filesDir, "lumina_wallpaper.$ext")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
                settingsStore.update {
                    it.copy(
                        wallpaperPath = dest.absolutePath,
                        wallpaperIsVideo = isVideo,
                        dynamicAuroraEnabled = false
                    )
                }
            }
        }
    }

    fun clearWallpaper() {
        viewModelScope.launch(Dispatchers.IO) {
            settings.value.wallpaperPath?.let { runCatching { File(it).delete() } }
            settingsStore.update { it.copy(wallpaperPath = null, wallpaperIsVideo = false) }
        }
    }

    fun setDynamicAuroraEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(dynamicAuroraEnabled = enabled) }
    }

    fun setAuroraSpeed(speed: Float) {
        settingsStore.update { it.copy(auroraSpeed = speed.coerceIn(0.2f, 3.0f)) }
    }

    fun setAuroraCustomColorEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(auroraCustomColorEnabled = enabled) }
    }

    fun setAuroraColor(slot: Int, argb: Long) {
        settingsStore.update {
            when (slot) {
                1 -> it.copy(auroraColor1Argb = argb)
                2 -> it.copy(auroraColor2Argb = argb)
                else -> it.copy(auroraColor3Argb = argb)
            }
        }
    }

    fun markInitialPermissionsRequested() {
        settingsStore.update { it.copy(hasRequestedInitialPermissions = true) }
    }

    fun archiveToHistory(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.cancelKeepHistory(id, deleteFile = false)
            settingsStore.update { it.copy(hiddenFromHomeIds = it.hiddenFromHomeIds + id) }
        }
    }

    fun recordRecentClipboardLinks(links: List<String>) {
        if (links.isEmpty()) return
        settingsStore.update { cur ->
            val merged = (links + cur.recentClipboardLinks).distinct().take(cur.clipboardLinkLimit)
            cur.copy(recentClipboardLinks = merged)
        }
    }

    fun setClipboardLinkLimit(limit: Int) {
        val safe = limit.coerceIn(1, 20)
        settingsStore.update { cur ->
            cur.copy(
                clipboardLinkLimit = safe,
                recentClipboardLinks = cur.recentClipboardLinks.take(safe)
            )
        }
    }

    fun syncDeletedLocalFilesToHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            val hidden = settings.value.hiddenFromHomeIds
            val missingIds = uiState.value.items
                .filter {
                    it.entity.status == DownloadStatus.COMPLETED &&
                        it.entity.id !in hidden &&
                        !File(it.entity.savePath).exists()
                }
                .map { it.entity.id }
            if (missingIds.isNotEmpty()) {
                settingsStore.update { it.copy(hiddenFromHomeIds = it.hiddenFromHomeIds + missingIds) }
            }
        }
    }

    fun batchDelete(ids: Set<String>, deleteFiles: Boolean, keepInHistory: Boolean) {
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            if (keepInHistory) {
                for (id in ids) {
                    repo.cancelKeepHistory(id, deleteFile = deleteFiles)
                }
                settingsStore.update { it.copy(hiddenFromHomeIds = it.hiddenFromHomeIds + ids) }
            } else {
                for (id in ids) {
                    repo.cancelAndDelete(id, deleteFile = deleteFiles)
                }
                settingsStore.update { it.copy(hiddenFromHomeIds = it.hiddenFromHomeIds - ids) }
            }
        }
    }

    fun setWallpaperDim(dim: Float) {
        settingsStore.update { it.copy(wallpaperDim = dim.coerceIn(0f, 0.85f)) }
    }

    fun setCardOpacity(opacity: Float) {
        settingsStore.update { it.copy(cardOpacity = opacity.coerceIn(0f, 1.0f)) }
    }

    fun setGlassBlurDp(blurDp: Float) {
        settingsStore.update { it.copy(glassBlurDp = blurDp.coerceIn(0f, 32f)) }
    }

    fun setWallpaperBlurEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(wallpaperBlurEnabled = enabled) }
    }

    fun setWallpaperBlurDp(blurDp: Float) {
        settingsStore.update { it.copy(wallpaperBlurDp = blurDp.coerceIn(0f, 36f)) }
    }

    fun setCardBlurEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(cardBlurEnabled = enabled) }
    }

    fun setCardBlurDp(blurDp: Float) {
        settingsStore.update { it.copy(cardBlurDp = blurDp.coerceIn(0f, 32f)) }
    }

    fun setSubCardOpacity(opacity: Float) {
        settingsStore.update { it.copy(subCardOpacity = opacity.coerceIn(0f, 1.0f)) }
    }

    fun setSubCardBlurDp(blurDp: Float) {
        settingsStore.update { it.copy(subCardBlurDp = blurDp.coerceIn(0f, 32f)) }
    }

    fun setProxy(type: ProxyType, host: String, port: Int) {
        repo.updateProxy(type, host, port)
    }

    suspend fun importProxyNodes(rawInput: String): Int {
        val trimmed = rawInput.trim()
        val contentToParse = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            SingBoxProxyManager.fetchSubscriptionText(trimmed).getOrNull() ?: return 0
        } else {
            trimmed
        }
        val parsed = NodeUriParser.parseNodes(contentToParse)
        if (parsed.isEmpty()) return 0
        val existing = ProxyNode.listFromJson(settings.value.proxyNodesJson)
        val merged = existing + parsed
        settingsStore.update {
            it.copy(
                proxyNodesJson = ProxyNode.listToJson(merged),
                activeNodeId = it.activeNodeId ?: parsed.first().id
            )
        }
        return parsed.size
    }

    fun setGithubProxyEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(githubProxyEnabled = enabled) }
    }

    fun setGithubProxyUrl(url: String) {
        settingsStore.update { it.copy(githubProxyUrl = url.trim()) }
    }

    fun selectGithubMirror(mirror: String) {
        val clean = mirror.trim().let { if (it.endsWith("/")) it else "$it/" }
        settingsStore.update {
            it.copy(
                githubProxyEnabled = true,
                githubProxyUrl = clean
            )
        }
    }

    fun addCustomGithubMirror(mirror: String) {
        val clean = mirror.trim().let { if (it.endsWith("/")) it else "$it/" }
        if (clean.length <= 8) return
        settingsStore.update {
            it.copy(
                customGithubMirrors = (listOf(clean) + it.customGithubMirrors).distinct(),
                githubProxyUrl = clean,
                githubProxyEnabled = true
            )
        }
    }

    fun removeCustomGithubMirror(mirror: String) {
        settingsStore.update {
            it.copy(customGithubMirrors = it.customGithubMirrors.filterNot { m -> m == mirror })
        }
    }

    fun setMaskProxyAddress(enabled: Boolean) {
        settingsStore.update { it.copy(maskProxyAddress = enabled) }
    }

    fun selectProxyNode(node: ProxyNode) {
        repo.selectProxyNode(node)
    }

    fun deleteProxyNode(nodeId: String) {
        val existing = ProxyNode.listFromJson(settings.value.proxyNodesJson)
        val updated = existing.filterNot { it.id == nodeId }
        val nextActive = if (settings.value.activeNodeId == nodeId) updated.firstOrNull()?.id else settings.value.activeNodeId
        settingsStore.update {
            it.copy(proxyNodesJson = ProxyNode.listToJson(updated), activeNodeId = nextActive)
        }
        if (settings.value.proxyType == ProxyType.NODE && nextActive == null) {
            repo.updateProxy(ProxyType.NONE, "", 7890)
        }
    }

    fun setPageTransitionStyle(style: PageTransitionStyle) {
        settingsStore.update { it.copy(pageTransitionStyle = style) }
    }

    fun setPageTransitionSpeed(speed: Float) {
        settingsStore.update { it.copy(pageTransitionSpeed = speed.coerceIn(0.4f, 2.5f)) }
    }

    fun deleteLogsByIds(ids: Set<Long>) {
        LuminaLogger.deleteByIds(ids)
    }

    suspend fun testAllNodesLatency(onResult: (String, String) -> Unit) {
        val s = settings.value
        val nodes = ProxyNode.listFromJson(s.proxyNodesJson)
        val prevActive = nodes.find { it.id == s.activeNodeId }
        for (node in nodes) {
            val res = SingBoxProxyManager.testSingleNodeLatency(app, node)
            onResult(node.id, res.fold(onSuccess = { "${it} ms" }, onFailure = { "ERR" }))
        }
        if (s.proxyType == ProxyType.NODE && prevActive != null) {
            SingBoxProxyManager.ensureStarted(app, prevActive)
        } else if (s.proxyType != ProxyType.NODE) {
            SingBoxProxyManager.stop()
        }
    }

    suspend fun fetchProxyIpCountry(): Result<Pair<String, String>> {
        val s = settings.value
        if (s.proxyType == ProxyType.NODE) {
            val node = ProxyNode.listFromJson(s.proxyNodesJson).find { it.id == s.activeNodeId }
            if (node != null) SingBoxProxyManager.ensureStarted(app, node)
        }
        return SingBoxProxyManager.fetchProxyIpCountry(s.proxyType, s.proxyHost, s.proxyPort)
    }

    suspend fun testProxyLatency(): Result<Long> {
        val s = settings.value
        if (s.proxyType == ProxyType.NODE) {
            val node = ProxyNode.listFromJson(s.proxyNodesJson).find { it.id == s.activeNodeId }
            if (node != null) {
                SingBoxProxyManager.ensureStarted(app, node)
            }
        }
        return SingBoxProxyManager.testProxyLatency(s.proxyType, s.proxyHost, s.proxyPort)
    }

    fun setLogRetentionDays(days: Int) {
        val safe = days.coerceIn(1, 30)
        settingsStore.update { it.copy(logRetentionDays = safe) }
        LuminaLogger.pruneOlderThan(safe)
    }

    fun calculateCacheSizeBytes(): Long {
        fun dirSize(f: File?): Long {
            if (f == null || !f.exists()) return 0L
            return if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        return dirSize(app.cacheDir) + dirSize(app.externalCacheDir)
    }

    fun clearAppCache() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { app.cacheDir?.deleteRecursively() }
            runCatching { app.externalCacheDir?.deleteRecursively() }
        }
    }

    fun clearAllDownloadData() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.clearAllDownloadData()
        }
    }

    fun setHeroCardEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(heroCardEnabled = enabled) }
    }

    fun setHeroMediaFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                val isVideo = mime.startsWith("video/")
                val ext = when {
                    isVideo -> "mp4"
                    mime.contains("gif") -> "gif"
                    mime.contains("webp") -> "webp"
                    else -> "jpg"
                }
                settings.value.heroMediaPath?.let { runCatching { File(it).delete() } }
                val dest = File(app.filesDir, "lumina_hero.$ext")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
                settingsStore.update {
                    it.copy(heroMediaPath = dest.absolutePath, heroMediaIsVideo = isVideo, heroCardEnabled = true)
                }
            }
        }
    }

    fun clearHeroMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            settings.value.heroMediaPath?.let { runCatching { File(it).delete() } }
            settingsStore.update { it.copy(heroMediaPath = null, heroMediaIsVideo = false) }
        }
    }

    fun setHeroCornerRadiusDp(radiusDp: Float) {
        settingsStore.update { it.copy(heroCornerRadiusDp = radiusDp.coerceIn(4f, 48f)) }
    }

    fun setHeroWidthFraction(fraction: Float) {
        settingsStore.update { it.copy(heroWidthFraction = fraction.coerceIn(0.45f, 1.0f)) }
    }

    fun setHeroHeightDp(heightDp: Float) {
        settingsStore.update { it.copy(heroHeightDp = heightDp.coerceIn(80f, 320f)) }
    }

    fun setCustomSaveDir(uri: Uri, label: String?) {
        settingsStore.update {
            it.copy(customSaveDirUri = uri.toString(), customSaveDirLabel = label ?: uri.lastPathSegment)
        }
    }

    fun resetCustomSaveDir() {
        settingsStore.update {
            it.copy(customSaveDirUri = null, customSaveDirLabel = null)
        }
    }

    fun setTapEffectEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(tapEffectEnabled = enabled) }
    }

    fun setConfettiEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(confettiEnabled = enabled) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        settingsStore.update { it.copy(hapticEnabled = enabled) }
    }

    fun setTapEffectText(text: String) {
        settingsStore.update { it.copy(tapEffectText = text) }
    }

    fun setTapEffectImageFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                val ext = when {
                    mime.contains("png") -> "png"
                    mime.contains("webp") -> "webp"
                    else -> "jpg"
                }
                settings.value.tapEffectImagePath?.let { runCatching { File(it).delete() } }
                val dest = File(app.filesDir, "lumina_tap_effect.$ext")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { out -> input.copyTo(out) }
                }
                settingsStore.update {
                    it.copy(tapEffectImagePath = dest.absolutePath, tapEffectEnabled = true)
                }
            }
        }
    }

    fun clearTapEffectImage() {
        viewModelScope.launch(Dispatchers.IO) {
            settings.value.tapEffectImagePath?.let { runCatching { File(it).delete() } }
            settingsStore.update { it.copy(tapEffectImagePath = null) }
        }
    }

    fun resetThemeDefaults() {
        viewModelScope.launch(Dispatchers.IO) {
            settings.value.wallpaperPath?.let { runCatching { File(it).delete() } }
            settings.value.heroMediaPath?.let { runCatching { File(it).delete() } }
            settings.value.tapEffectImagePath?.let { runCatching { File(it).delete() } }
            settingsStore.update { cur ->
                cur.copy(
                    themeMode = ThemeMode.LIGHT,
                    pureBlackDark = false,
                    customColorEnabled = false,
                    customColorArgb = 0xFF6461F2L,
                    liquidGlassEnabled = true,
                    dynamicAuroraEnabled = false,
                    auroraSpeed = 1.0f,
                    auroraCustomColorEnabled = true,
                    auroraColor1Argb = 0xFFFF7F8FL,
                    auroraColor2Argb = 0xFF2FCBE6L,
                    auroraColor3Argb = 0xFF8B7BFFL,
                    wallpaperPath = null,
                    wallpaperIsVideo = false,
                    wallpaperDim = 0f,
                    wallpaperBlurEnabled = false,
                    wallpaperBlurDp = 12f,
                    cardBlurEnabled = true,
                    cardBlurDp = 4f,
                    cardOpacity = 0f,
                    subCardOpacity = 0.35f,
                    subCardBlurDp = 2f,
                    glassBlurDp = 0f,
                    heroCardEnabled = true,
                    heroMediaPath = null,
                    heroMediaIsVideo = false,
                    heroCornerRadiusDp = 22f,
                    heroWidthFraction = 1.0f,
                    heroHeightDp = 160f,
                    tapEffectEnabled = true,
                    tapEffectText = "Lumina.",
                    tapEffectImagePath = null,
                    confettiEnabled = true,
                    hapticEnabled = true,
                    accent = LuminaAccent.PRISM,
                    monetEnabled = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
                )
            }
        }
    }

    fun setAccent(accent: LuminaAccent) {
        settingsStore.update { it.copy(accent = accent, monetEnabled = false) }
    }

    fun setMonetEnabled(enabled: Boolean) {
        settingsStore.update {
            it.copy(
                monetEnabled = enabled,
                customColorEnabled = if (enabled) false else it.customColorEnabled
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        settingsStore.update { it.copy(language = language) }
    }

    fun setDefaultConnections(connections: Int) {
        settingsStore.update { it.copy(defaultConnections = connections.coerceIn(1, 512)) }
    }

    fun clearLogs() {
        LuminaLogger.clear()
    }

    fun setGlobalSpeedLimit(bytesPerSec: Long) {
        repo.setGlobalSpeedLimit(bytesPerSec)
    }

    fun setClipboardMonitor(enabled: Boolean) {
        settingsStore.update { it.copy(clipboardMonitorEnabled = enabled) }
        if (!enabled) _clipboardCandidate.value = null
    }

    fun onClipboardTextObserved(text: String?) {
        if (!settings.value.clipboardMonitorEnabled) return
        val candidate = text?.trim() ?: return
        val match = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE).find(candidate)?.value ?: return
        if (match != lastDismissedClipboardUrl) {
            _clipboardCandidate.value = match
        }
    }

    fun dismissClipboardCandidate() {
        lastDismissedClipboardUrl = _clipboardCandidate.value
        _clipboardCandidate.value = null
    }

    fun defaultSaveDirPath(): String = repo.defaultDownloadDir().absolutePath

    companion object {
        /**
         * Expands multi-line URLs and Lumina numeric ranges like
         * https://example.com/file_[01-05].zip into individual URLs (capped at 100).
         */
        fun expandBatchUrls(rawText: String): List<String> {
            val result = mutableListOf<String>()
            val rangeRegex = Regex("\\[(\\d+)-(\\d+)]")
            for (line in rawText.lines()) {
                val trimmed = line.trim()
                if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) {
                    continue
                }
                val match = rangeRegex.find(trimmed)
                if (match == null) {
                    result.add(trimmed)
                } else {
                    val startStr = match.groupValues[1]
                    val endStr = match.groupValues[2]
                    val start = startStr.toIntOrNull()
                    val end = endStr.toIntOrNull()
                    if (start != null && end != null && end >= start && (end - start) < 100) {
                        val padLen = startStr.length
                        for (i in start..end) {
                            val num = i.toString().padStart(padLen, '0')
                            result.add(trimmed.replaceRange(match.range, num))
                        }
                    } else {
                        result.add(trimmed)
                    }
                }
                if (result.size >= 100) break
            }
            return result.distinct()
        }
    }
}
