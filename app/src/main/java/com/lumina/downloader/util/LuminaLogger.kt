package com.lumina.downloader.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERR")
}

data class LuminaLogEntry(
    val id: Long,
    val timestamp: Long,
    val level: LogLevel,
    val source: String,
    val message: String
) {
    fun formattedTime(): String = TIME_FMT.get()!!.format(Date(timestamp))

    companion object {
        private val TIME_FMT = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
        }
    }
}

object LuminaLogger {
    private const val MAX_ENTRIES = 1000
    private var nextId = 1L
    private var logFile: File? = null

    private val _logs = MutableStateFlow<List<LuminaLogEntry>>(emptyList())
    val logs: StateFlow<List<LuminaLogEntry>> = _logs.asStateFlow()

    @Synchronized
    fun init(context: Context, retentionDays: Int = 7) {
        val file = File(context.filesDir, "lumina_logs.jsonl")
        val legacyFile = File(context.filesDir, "prism_logs.jsonl")
        if (!file.exists() && legacyFile.exists()) {
            runCatching { legacyFile.copyTo(file, overwrite = false) }
        }
        logFile = file
        if (!file.exists()) return
        val cutoff = System.currentTimeMillis() - retentionDays.coerceAtLeast(1) * 86_400_000L
        val loaded = mutableListOf<LuminaLogEntry>()
        runCatching {
            file.forEachLine { line ->
                if (line.isBlank()) return@forEachLine
                runCatching {
                    val obj = JSONObject(line)
                    val ts = obj.optLong("ts", 0L)
                    if (ts >= cutoff) {
                        val level = runCatching { LogLevel.valueOf(obj.optString("lvl", "INFO")) }.getOrDefault(LogLevel.INFO)
                        loaded.add(
                            LuminaLogEntry(
                                id = nextId++,
                                timestamp = ts,
                                level = level,
                                source = obj.optString("src", "App"),
                                message = obj.optString("msg", "")
                            )
                        )
                    }
                }
            }
        }
        val trimmed = if (loaded.size > MAX_ENTRIES) loaded.takeLast(MAX_ENTRIES) else loaded
        _logs.value = trimmed
        rewriteDiskLocked(trimmed)
    }

    @Synchronized
    fun pruneOlderThan(days: Int) {
        val cutoff = System.currentTimeMillis() - days.coerceAtLeast(1) * 86_400_000L
        val filtered = _logs.value.filter { it.timestamp >= cutoff }
        _logs.value = filtered
        rewriteDiskLocked(filtered)
    }

    fun i(source: String, message: String) = append(LogLevel.INFO, source, message)
    fun w(source: String, message: String) = append(LogLevel.WARN, source, message)
    fun e(source: String, message: String) = append(LogLevel.ERROR, source, message)

    @Synchronized
    private fun append(level: LogLevel, source: String, message: String) {
        val entry = LuminaLogEntry(
            id = nextId++,
            timestamp = System.currentTimeMillis(),
            level = level,
            source = source,
            message = message
        )
        _logs.update { current ->
            val updated = current + entry
            if (updated.size > MAX_ENTRIES) updated.takeLast(MAX_ENTRIES) else updated
        }
        runCatching {
            val line = JSONObject().apply {
                put("ts", entry.timestamp)
                put("lvl", entry.level.name)
                put("src", entry.source)
                put("msg", entry.message)
            }.toString()
            logFile?.appendText(line + "\n")
        }
    }

    @Synchronized
    fun deleteByIds(ids: Set<Long>) {
        if (ids.isEmpty()) return
        val filtered = _logs.value.filterNot { it.id in ids }
        _logs.value = filtered
        rewriteDiskLocked(filtered)
    }

    @Synchronized
    fun clear() {
        _logs.value = emptyList()
        runCatching { logFile?.delete() }
    }

    private fun rewriteDiskLocked(entries: List<LuminaLogEntry>) {
        val file = logFile ?: return
        runCatching {
            file.writeText(
                entries.joinToString("\n") { e ->
                    JSONObject().apply {
                        put("ts", e.timestamp)
                        put("lvl", e.level.name)
                        put("src", e.source)
                        put("msg", e.message)
                    }.toString()
                } + if (entries.isNotEmpty()) "\n" else ""
            )
        }
    }
}
