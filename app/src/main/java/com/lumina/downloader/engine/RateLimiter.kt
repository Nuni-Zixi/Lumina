package com.lumina.downloader.engine

import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min

/**
 * Thread-safe token-bucket rate limiter modeled after Lumina's RateLimiter.
 * A limit of 0 means unlimited. Live-adjustable while downloads are running.
 */
class RateLimiter(initialBytesPerSec: Long = 0L) {
    private val bytesPerSec = AtomicLong(initialBytesPerSec.coerceAtLeast(0L))
    private var tokens = 0.0
    private var lastRefillNs = System.nanoTime()
    private val lock = Any()

    fun setLimit(newBytesPerSec: Long) {
        synchronized(lock) {
            bytesPerSec.set(newBytesPerSec.coerceAtLeast(0L))
            if (newBytesPerSec > 0L) {
                tokens = min(tokens, newBytesPerSec.toDouble())
            }
        }
    }

    fun getLimit(): Long = bytesPerSec.get()

    /**
     * Blocks the calling IO thread briefly until [bytes] tokens are available.
     */
    fun acquire(bytes: Int) {
        if (bytes <= 0) return
        val limit = bytesPerSec.get()
        if (limit <= 0L) return

        var sleepMs = 0L
        synchronized(lock) {
            val currentLimit = bytesPerSec.get()
            if (currentLimit <= 0L) return

            val now = System.nanoTime()
            val elapsedSec = ((now - lastRefillNs).coerceAtLeast(0L)) / 1_000_000_000.0
            lastRefillNs = now

            tokens = min(currentLimit.toDouble(), tokens + elapsedSec * currentLimit.toDouble())
            tokens -= bytes.toDouble()
            if (tokens < 0.0) {
                sleepMs = ((-tokens / currentLimit.toDouble()) * 1000.0).toLong().coerceAtLeast(1L)
            }
        }
        if (sleepMs > 0L) {
            try {
                Thread.sleep(min(sleepMs, 250L))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }
}
