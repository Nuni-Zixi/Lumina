package com.lumina.downloader.data

enum class DownloadStatus {
    QUEUED,
    PROBING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED;

    val isActive: Boolean
        get() = this == QUEUED || this == PROBING || this == DOWNLOADING
}

data class SegmentState(
    val id: Int,
    val start: Long,
    val pos: Long,
    val end: Long
) {
    val total: Long get() = (end - start).coerceAtLeast(0L)
    val downloaded: Long get() = (pos - start).coerceAtLeast(0L)
    val remaining: Long get() = (end - pos).coerceAtLeast(0L)
    val isDone: Boolean get() = pos >= end
}
