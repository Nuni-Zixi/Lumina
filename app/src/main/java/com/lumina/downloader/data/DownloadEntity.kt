package com.lumina.downloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val finalUrl: String? = null,
    val fileName: String,
    val savePath: String,
    val tempPath: String,
    val category: FileCategory = FileCategory.OTHER,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val resumable: Boolean = false,
    val eTag: String? = null,
    val lastModified: String? = null,
    val maxConnections: Int = 16,
    val referer: String? = null,
    val userAgent: String? = null,
    val cookies: String? = null,
    val expectedSha256: String? = null,
    val computedSha256: String? = null,
    val segmentsJson: String = "[]",
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun parseSegments(): List<SegmentState> {
        if (segmentsJson.isBlank() || segmentsJson == "[]") return emptyList()
        return try {
            val arr = JSONArray(segmentsJson)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SegmentState(
                            id = obj.getInt("id"),
                            start = obj.getLong("start"),
                            pos = obj.getLong("pos"),
                            end = obj.getLong("end")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        fun serializeSegments(segments: List<SegmentState>): String {
            val arr = JSONArray()
            for (seg in segments) {
                arr.put(
                    JSONObject().apply {
                        put("id", seg.id)
                        put("start", seg.start)
                        put("pos", seg.pos)
                        put("end", seg.end)
                    }
                )
            }
            return arr.toString()
        }
    }
}
