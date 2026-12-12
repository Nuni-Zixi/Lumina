package com.lumina.downloader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.lumina.downloader.MainActivity
import com.lumina.downloader.LuminaApp
import com.lumina.downloader.R
import com.lumina.downloader.data.DownloadEntity
import com.lumina.downloader.data.DownloadStatus
import com.lumina.downloader.engine.LiveDownloadMetrics
import com.lumina.downloader.ui.theme.resolveStrings
import com.lumina.downloader.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notificationManager: NotificationManager
    private var isForegroundStarted = false
    private var pendingStarts = 0
    private var lastObservedActiveIds = emptySet<String>()
    private var lastNotifyMs = 0L
    private var tickerJob: Job? = null
    private var latestActive: List<DownloadEntity> = emptyList()
    private var latestMetrics: Map<String, LiveDownloadMetrics> = emptyMap()
    private var wakeLock: android.os.PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        wakeLock = runCatching {
            getSystemService(android.os.PowerManager::class.java)
                ?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Lumina:DownloadEngine")
                ?.apply { setReferenceCounted(false) }
        }.getOrNull()
        ensureChannels()
        observeDownloads()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = (application as LuminaApp).repository
        when (intent?.action) {
            ACTION_START -> {
                val id = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                pendingStarts++
                if (!isForegroundStarted) {
                    promoteToForeground(buildSummaryNotification(latestActive, latestMetrics))
                }
                if (id != null) {
                    serviceScope.launch {
                        try {
                            repo.startOrResume(id)
                        } finally {
                            pendingStarts = (pendingStarts - 1).coerceAtLeast(0)
                        }
                    }
                } else {
                    pendingStarts = (pendingStarts - 1).coerceAtLeast(0)
                }
            }
            ACTION_PAUSE -> {
                val id = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                if (id != null) {
                    serviceScope.launch { repo.pauseAndSync(id) }
                }
            }
            ACTION_PAUSE_ALL -> {
                serviceScope.launch { repo.pauseAll() }
            }
            ACTION_CANCEL -> {
                val id = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                if (id != null) {
                    serviceScope.launch { repo.cancelAndDelete(id, deleteFile = false) }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun observeDownloads() {
        val repo = (application as LuminaApp).repository
        serviceScope.launch {
            combine(repo.allDownloads, repo.liveMetrics) { list, metrics ->
                list to metrics
            }
                .flowOn(Dispatchers.Default)
                .conflate()
                .collect { (downloads, metrics) ->
                val strings = resolveStrings(repo.settingsStore.settings.value.language)
                val active = downloads.filter { it.status.isActive }
                val activeIds = active.map { it.id }.toSet()

                val finishedIds = lastObservedActiveIds - activeIds
                for (finishedId in finishedIds) {
                    val item = downloads.find { it.id == finishedId }
                    if (item?.status == DownloadStatus.COMPLETED) {
                        postAlert(
                            id = item.id.hashCode(),
                            title = if (strings.isZh) "下载完成" else "Download complete",
                            text = item.fileName
                        )
                    } else if (item?.status == DownloadStatus.FAILED) {
                        postAlert(
                            id = item.id.hashCode(),
                            title = if (strings.isZh) "下载失败：${item.fileName}" else "Download failed: ${item.fileName}",
                            text = item.errorMessage ?: "Unknown error"
                        )
                    }
                }
                lastObservedActiveIds = activeIds

                latestActive = active
                latestMetrics = metrics

                if (active.isNotEmpty()) {
                    runCatching {
                        wakeLock?.let { if (!it.isHeld) it.acquire(15 * 60_000L) }
                    }
                    val now = System.currentTimeMillis()
                    if (!isForegroundStarted) {
                        lastNotifyMs = now
                        promoteToForeground(buildSummaryNotification(active, metrics))
                    } else if (now - lastNotifyMs >= NOTIFY_THROTTLE_MS) {
                        lastNotifyMs = now
                        notificationManager.notify(
                            FOREGROUND_NOTIFICATION_ID,
                            buildSummaryNotification(active, metrics)
                        )
                    }
                    ensureTickerRunning()
                } else if (pendingStarts == 0) {
                    runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
                    stopTicker()
                    clearForegroundNotification()
                    if (isForegroundStarted) {
                        isForegroundStarted = false
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            while (isActive && latestActive.isNotEmpty()) {
                delay(NOTIFY_THROTTLE_MS)
                if (latestActive.isNotEmpty() && isForegroundStarted) {
                    lastNotifyMs = System.currentTimeMillis()
                    notificationManager.notify(
                        FOREGROUND_NOTIFICATION_ID,
                        buildSummaryNotification(latestActive, latestMetrics)
                    )
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun clearForegroundNotification() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { notificationManager.cancel(FOREGROUND_NOTIFICATION_ID) }
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(FOREGROUND_NOTIFICATION_ID, notification)
        }
        isForegroundStarted = true
    }

    private fun buildSummaryNotification(
        active: List<DownloadEntity>,
        metrics: Map<String, LiveDownloadMetrics>
    ): Notification {
        val repo = (application as LuminaApp).repository
        val strings = resolveStrings(repo.settingsStore.settings.value.language)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseAllIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_PAUSE_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val totalSpeed = active.sumOf { metrics[it.id]?.speedBytesPerSec ?: 0L }
        val totalConn = active.sumOf { metrics[it.id]?.activeConnections ?: 0 }

        val title: String
        val text: String
        val subText: String?
        val progress: Int
        val indeterminate: Boolean

        if (active.isEmpty()) {
            title = "Lumina"
            text = if (strings.isZh) "正在准备下载…" else "Preparing download…"
            subText = null
            progress = 0
            indeterminate = true
        } else if (active.size == 1) {
            val item = active.first()
            val live = metrics[item.id]
            val downloaded = live?.downloadedBytes ?: item.downloadedBytes
            val total = live?.totalBytes?.takeIf { it > 0 } ?: item.totalBytes
            title = item.fileName
            if (total > 0) {
                progress = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                indeterminate = false
                text = "$progress% • ${Formatters.formatSpeed(totalSpeed)} • $totalConn ${strings.statusConn}"
                subText = "${Formatters.formatBytes(downloaded)} / ${Formatters.formatBytes(total)}"
            } else {
                progress = 0
                indeterminate = true
                text = "${Formatters.formatBytes(downloaded)} • ${Formatters.formatSpeed(totalSpeed)} • $totalConn ${strings.statusConn}"
                subText = null
            }
        } else {
            title = if (strings.isZh) "正在下载 ${active.size} 个文件" else "Downloading ${active.size} files"
            val sumTotal = active.sumOf { (metrics[it.id]?.totalBytes ?: it.totalBytes).coerceAtLeast(0L) }
            val sumDownloaded = active.sumOf { metrics[it.id]?.downloadedBytes ?: it.downloadedBytes }
            if (sumTotal > 0L) {
                progress = ((sumDownloaded * 100L) / sumTotal).toInt().coerceIn(0, 100)
                indeterminate = false
                text = "$progress% • ${Formatters.formatSpeed(totalSpeed)} • $totalConn ${strings.statusConn}"
                subText = "${Formatters.formatBytes(sumDownloaded)} / ${Formatters.formatBytes(sumTotal)}"
            } else {
                progress = 0
                indeterminate = true
                text = "${Formatters.formatSpeed(totalSpeed)} • $totalConn ${strings.statusConn}"
                subText = null
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_lumina)
            .setContentTitle(title)
            .setContentText(text)
            .apply { if (subText != null) setSubText(subText) }
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .setProgress(100, progress, indeterminate)
            .addAction(android.R.drawable.ic_media_pause, strings.pauseAll, pauseAllIntent)
            .build()
    }

    private fun postAlert(id: Int, title: String, text: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            id,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_lumina)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        notificationManager.notify(id, notification)
    }

    private fun ensureChannels() {
        val progressChannel = NotificationChannel(
            CHANNEL_PROGRESS,
            "Active Downloads",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live progress for active Lumina downloads"
        }
        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Download Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications when downloads complete or fail"
        }
        notificationManager.createNotificationChannel(progressChannel)
        notificationManager.createNotificationChannel(alertsChannel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        clearForegroundNotification()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val FOREGROUND_NOTIFICATION_ID = 1001
        private const val NOTIFY_THROTTLE_MS = 1000L
        private const val CHANNEL_PROGRESS = "lumina_downloads"
        private const val CHANNEL_ALERTS = "lumina_alerts"

        const val ACTION_START = "com.lumina.downloader.ACTION_START"
        const val ACTION_PAUSE = "com.lumina.downloader.ACTION_PAUSE"
        const val ACTION_PAUSE_ALL = "com.lumina.downloader.ACTION_PAUSE_ALL"
        const val ACTION_CANCEL = "com.lumina.downloader.ACTION_CANCEL"
        const val EXTRA_DOWNLOAD_ID = "download_id"

        fun startDownload(context: Context, id: String) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DOWNLOAD_ID, id)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseDownload(context: Context, id: String) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_DOWNLOAD_ID, id)
            }
            context.startService(intent)
        }
    }
}
