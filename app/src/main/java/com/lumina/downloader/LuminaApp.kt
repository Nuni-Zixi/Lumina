package com.lumina.downloader

import android.app.Application
import com.lumina.downloader.data.DownloadRepository
import com.lumina.downloader.util.LuminaLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LuminaApp : Application() {
    val repository: DownloadRepository by lazy { DownloadRepository(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Defer logger disk parsing off the main thread to speed up cold start
        appScope.launch {
            LuminaLogger.init(this@LuminaApp, repository.settingsStore.settings.value.logRetentionDays)
        }
    }
}
