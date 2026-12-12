package com.lumina.downloader.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolAndUrlTest {

    @Test
    fun `validates supported protocols accurately`() {
        val http = UrlValidator.validate("https://example.com/archive.zip")
        assertTrue(http is UrlValidationResult.Valid && http.protocol == DownloadProtocol.HTTP_DIRECT)

        val hls = UrlValidator.validate("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8")
        assertTrue(hls is UrlValidationResult.Valid && hls.protocol == DownloadProtocol.HLS_M3U8)

        val torrent = UrlValidator.validate("https://releases.ubuntu.com/24.04/ubuntu.iso.torrent")
        assertTrue(torrent is UrlValidationResult.Valid && torrent.protocol == DownloadProtocol.TORRENT_FILE)

        val localTorrent = UrlValidator.validate("file:///data/user/0/app/cache/picked.torrent")
        assertTrue(localTorrent is UrlValidationResult.Valid && localTorrent.protocol == DownloadProtocol.TORRENT_FILE)

        val magnet = UrlValidator.validate(
            "magnet:?xt=urn:btih:08ada5a7a6183aae1e09d831df6748d566095a10&dn=Sintel"
        )
        assertTrue(magnet is UrlValidationResult.Valid && magnet.protocol == DownloadProtocol.MAGNET)
    }

    @Test
    fun `rejects unsupported schemes, malformed magnets, and web player pages`() {
        assertTrue(UrlValidator.validate("ftp://files.example.com/a.bin") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("ed2k://|file|movie.mkv|1234|hash|/") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("thunder://QUFodHRwOi8vZXhhbXBsZS5jb20vYQ==") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("rtsp://cam.example.com/live") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("magnet:?dn=NoHash") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("file:///sdcard/video.mp4") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("https://www.youtube.com/watch?v=dQw4w9WgXcQ") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("https://www.bilibili.com/video/BV1xx411c7mD") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("https://example.com/index.html") is UrlValidationResult.Invalid)
        assertTrue(UrlValidator.validate("https://example.com/file with spaces.zip") is UrlValidationResult.Invalid)

        assertNotNull(
            UrlValidator.checkHttpResponseDownloadable(
                url = "https://example.com/download/123",
                contentType = "text/html; charset=utf-8",
                contentDisposition = null
            )
        )
        assertNull(
            UrlValidator.checkHttpResponseDownloadable(
                url = "https://example.com/download/123",
                contentType = "application/octet-stream",
                contentDisposition = null
            )
        )
    }

    @Test
    fun `parses Apple fMP4 EXT-X-MAP BYTERANGE and EXT-X-BYTERANGE accurately`() {
        val playlist = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-MEDIA-SEQUENCE:1
            #EXT-X-MAP:URI="main.mp4",BYTERANGE="721@0"
            #EXTINF:6.00000,
            #EXT-X-BYTERANGE:5874288@721
            main.mp4
            #EXTINF:6.00000,
            #EXT-X-BYTERANGE:5863101
            main.mp4
        """.trimIndent()

        val parsed = HlsDownloader.parseMediaPlaylist(
            playlist,
            "https://devstreaming-cdn.apple.com/videos/v9/prog_index.m3u8"
        )
        assertNull(parsed.unsupportedDrmMethod)
        assertNotNull(parsed.initMap)
        assertEquals("https://devstreaming-cdn.apple.com/videos/v9/main.mp4", parsed.initMap?.uri)
        assertEquals(0L, parsed.initMap?.byteRangeStart)
        assertEquals(720L, parsed.initMap?.byteRangeEnd)

        assertEquals(2, parsed.segments.size)
        assertEquals(721L, parsed.segments[0].byteRangeStart)
        assertEquals(721L + 5874288L - 1L, parsed.segments[0].byteRangeEnd)
        assertEquals(721L + 5874288L, parsed.segments[1].byteRangeStart)
        assertEquals(721L + 5874288L + 5863101L - 1L, parsed.segments[1].byteRangeEnd)
    }

    @Test
    fun `picks highest BANDWIDTH variant ignoring AVERAGE-BANDWIDTH prefix and rejects SAMPLE-AES`() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=2168183,BANDWIDTH=2177116
            v5/prog_index.m3u8
            #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=7968416,BANDWIDTH=8001098
            v9/prog_index.m3u8
        """.trimIndent()
        val best = HlsDownloader.pickHighestBandwidthVariant(master, "https://cdn.example.com/hls/master.m3u8")
        assertEquals("https://cdn.example.com/hls/v9/prog_index.m3u8", best)

        val drmPlaylist = """
            #EXTM3U
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://key"
            #EXTINF:6.0,
            seg1.ts
        """.trimIndent()
        val parsed = HlsDownloader.parseMediaPlaylist(drmPlaylist, "https://cdn.example.com/drm.m3u8")
        assertEquals("SAMPLE-AES", parsed.unsupportedDrmMethod)
    }

    @Test
    fun `HLS segment bar maps byte coordinates cleanly`() {
        val totalBytes = 10_000_000L
        val segs = HlsDownloader.buildSegBar(totalSegments = 20, done = 10, estTotal = totalBytes, dlBytes = 5_000_000L)
        assertEquals(20, segs.size)
        val totalCovered = segs.sumOf { it.downloaded }
        assertEquals(5_000_000L, totalCovered)
        assertEquals(totalBytes, segs.last().end)
    }
}
