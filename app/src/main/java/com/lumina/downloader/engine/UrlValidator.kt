package com.lumina.downloader.engine

import java.net.URI

enum class DownloadProtocol {
    HTTP_DIRECT,
    HLS_M3U8,
    TORRENT_FILE,
    MAGNET
}

sealed class UrlValidationResult {
    data class Valid(
        val protocol: DownloadProtocol,
        val normalizedUrl: String
    ) : UrlValidationResult()

    data class Invalid(
        val reasonZh: String,
        val reasonEn: String
    ) : UrlValidationResult() {
        fun message(isZh: Boolean): String = if (isZh) reasonZh else reasonEn
    }
}

/**
 * Pre-flight validator that classifies supported download protocols and rejects
 * malformed URLs, unsupported schemes, and non-direct streaming/web page links.
 */
object UrlValidator {

    private val unsupportedSchemes = mapOf(
        "ftp" to "FTP",
        "ftps" to "FTPS",
        "sftp" to "SFTP",
        "ed2k" to "eD2k (电驴)",
        "thunder" to "Thunder (迅雷专用链)",
        "flashget" to "FlashGet",
        "qqdl" to "QQ旋风",
        "rtmp" to "RTMP",
        "rtmps" to "RTMPS",
        "rtsp" to "RTSP",
        "mms" to "MMS",
        "ws" to "WebSocket",
        "wss" to "WebSocket",
        "mailto" to "Mailto",
        "tel" to "Tel",
        "javascript" to "JavaScript",
        "data" to "Data URI",
        "blob" to "Blob URI"
    )

    private val streamingPageHosts = listOf(
        "youtube.com/watch",
        "youtu.be/",
        "m.youtube.com/watch",
        "bilibili.com/video/",
        "b23.tv/",
        "douyin.com/",
        "v.douyin.com/",
        "tiktok.com/",
        "vm.tiktok.com/",
        "iqiyi.com/v_",
        "v.qq.com/x/",
        "v.youku.com/v_show/",
        "netflix.com/watch",
        "open.spotify.com/"
    )

    private val webPageExtensions = setOf(
        "html", "htm", "shtml", "xhtml", "php", "asp", "aspx", "jsp"
    )

    fun detectProtocol(url: String): DownloadProtocol? {
        return (validate(url) as? UrlValidationResult.Valid)?.protocol
    }

    fun protocolShortLabel(url: String): String = when (detectProtocol(url)) {
        DownloadProtocol.HLS_M3U8 -> "HLS"
        DownloadProtocol.MAGNET -> "MAGNET"
        DownloadProtocol.TORRENT_FILE -> "BT/PT"
        DownloadProtocol.HTTP_DIRECT -> "HTTP"
        null -> "URL"
    }

    fun validate(rawInput: String): UrlValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid(
                reasonZh = "请输入下载链接",
                reasonEn = "Please enter a download URL"
            )
        }
        if (trimmed.any { it.isWhitespace() }) {
            return UrlValidationResult.Invalid(
                reasonZh = "链接包含空格或换行，请检查格式",
                reasonEn = "URL contains spaces or line breaks"
            )
        }

        val lower = trimmed.lowercase()

        // 1. Magnet links
        if (lower.startsWith("magnet:")) {
            val hasV1Hex = Regex("xt=urn:btih:[0-9a-f]{40}(&|$)", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            val hasV1Base32 = Regex("xt=urn:btih:[a-z2-7]{32}(&|$)", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            val hasV2 = Regex("xt=urn:btmh:1220[0-9a-f]{64}(&|$)", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            if (!lower.startsWith("magnet:?") || (!hasV1Hex && !hasV1Base32 && !hasV2)) {
                return UrlValidationResult.Invalid(
                    reasonZh = "无效的磁力链接（缺少合法的 btih / btmh 哈希）",
                    reasonEn = "Invalid magnet URI (missing valid btih/btmh info-hash)"
                )
            }
            return UrlValidationResult.Valid(DownloadProtocol.MAGNET, trimmed)
        }

        // 2. Local picked .torrent files
        if (lower.startsWith("file://")) {
            val clean = lower.substringBefore('?').substringBefore('#')
            if (!clean.endsWith(".torrent")) {
                return UrlValidationResult.Invalid(
                    reasonZh = "本地文件仅支持 .torrent 种子文件",
                    reasonEn = "Local file:// URI only supports .torrent files"
                )
            }
            return UrlValidationResult.Valid(DownloadProtocol.TORRENT_FILE, trimmed)
        }

        // 3. Explicit unsupported schemes
        val schemeIdx = trimmed.indexOf("://")
        val colonIdx = trimmed.indexOf(':')
        val scheme = when {
            schemeIdx > 0 -> trimmed.substring(0, schemeIdx).lowercase()
            colonIdx > 0 && !trimmed.substring(0, colonIdx).contains('/') && !trimmed.substring(0, colonIdx).contains('.') ->
                trimmed.substring(0, colonIdx).lowercase()
            else -> ""
        }

        if (scheme.isEmpty()) {
            return UrlValidationResult.Invalid(
                reasonZh = "缺少协议头，请以 http://、https:// 或 magnet:? 开头",
                reasonEn = "Missing scheme; URL must start with http://, https://, or magnet:?"
            )
        }

        if (scheme != "http" && scheme != "https") {
            val label = unsupportedSchemes[scheme] ?: scheme.uppercase()
            return UrlValidationResult.Invalid(
                reasonZh = "暂不支持 $label 协议（支持 HTTP/HTTPS、HLS .m3u8、BT/PT 种子与 Magnet）",
                reasonEn = "Unsupported protocol: $label (supports HTTP/HTTPS, HLS .m3u8, .torrent, Magnet)"
            )
        }

        val uri = runCatching { URI(trimmed) }.getOrNull()
        val host = uri?.host
        if (uri == null || host.isNullOrBlank() || (!host.contains('.') && host != "localhost")) {
            return UrlValidationResult.Invalid(
                reasonZh = "无效的网络地址，域名格式不正确",
                reasonEn = "Invalid URL: host name is malformed"
            )
        }

        // 4. Reject known non-direct streaming/video webpage URLs
        val hostAndPath = (host + (uri.rawPath ?: "")).lowercase()
        if (streamingPageHosts.any { hostAndPath.contains(it) }) {
            return UrlValidationResult.Invalid(
                reasonZh = "检测到视频/音频网页播放链接，非直链或 m3u8/种子资源，无法直接下载",
                reasonEn = "Detected a web player page rather than a direct file, .m3u8, or torrent link"
            )
        }

        val cleanPath = (uri.rawPath ?: "").lowercase()
        if (cleanPath.endsWith(".m3u8") || lower.substringBefore('?').substringBefore('#').endsWith(".m3u8")) {
            return UrlValidationResult.Valid(DownloadProtocol.HLS_M3U8, trimmed)
        }
        if (cleanPath.endsWith(".torrent") || lower.substringBefore('?').substringBefore('#').endsWith(".torrent")) {
            return UrlValidationResult.Valid(DownloadProtocol.TORRENT_FILE, trimmed)
        }

        val ext = cleanPath.substringAfterLast('/', "").substringAfterLast('.', "")
        if (ext in webPageExtensions) {
            return UrlValidationResult.Invalid(
                reasonZh = "链接指向网页格式（.$ext），不是可下载的文件直链",
                reasonEn = "URL points to a web page (.$ext), not a downloadable file"
            )
        }

        return UrlValidationResult.Valid(DownloadProtocol.HTTP_DIRECT, trimmed)
    }

    /**
     * Checks HTTP response headers to reject HTML web pages served instead of downloadable files.
     */
    fun checkHttpResponseDownloadable(
        url: String,
        contentType: String?,
        contentDisposition: String?
    ): String? {
        val ct = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val hasAttachment = contentDisposition?.contains("attachment", ignoreCase = true) == true ||
            contentDisposition?.contains("filename", ignoreCase = true) == true
        if (!hasAttachment && (ct == "text/html" || ct == "application/xhtml+xml")) {
            val clean = url.substringBefore('?').substringBefore('#').lowercase()
            if (!clean.endsWith(".html") && !clean.endsWith(".htm")) {
                return "目标链接返回的是网页 ($ct)，非可下载文件直链"
            }
        }
        return null
    }
}
