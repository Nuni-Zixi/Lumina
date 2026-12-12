package com.lumina.downloader.proxy

import android.content.Context
import com.lumina.downloader.data.ProxyType
import com.lumina.downloader.util.LuminaLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.util.concurrent.TimeUnit

object SingBoxProxyManager {
    const val LOCAL_PROXY_HOST = "127.0.0.1"
    const val LOCAL_PROXY_PORT = 10808

    @Volatile
    private var process: Process? = null

    @Volatile
    private var activeNodeId: String? = null

    fun isRunning(): Boolean = process?.isAlive == true

    suspend fun ensureStarted(context: Context, node: ProxyNode): Boolean = withContext(Dispatchers.IO) {
        if (isRunning() && activeNodeId == node.id) return@withContext true
        stop()

        val bin = File(context.applicationInfo.nativeLibraryDir, "libsingbox.so")
        if (!bin.exists()) {
            LuminaLogger.e("SingBox", "libsingbox.so not found in ${context.applicationInfo.nativeLibraryDir}")
            return@withContext false
        }

        val configFile = File(context.filesDir, "singbox_config.json")
        val config = JSONObject().apply {
            put("log", JSONObject().apply { put("level", "warn") })
            put("inbounds", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "mixed")
                    put("tag", "mixed-in")
                    put("listen", LOCAL_PROXY_HOST)
                    put("listen_port", LOCAL_PROXY_PORT)
                })
            })
            put("outbounds", JSONArray().apply {
                val outObj = JSONObject(node.outboundJson).apply { put("tag", "proxy") }
                put(outObj)
                put(JSONObject().apply {
                    put("type", "direct")
                    put("tag", "direct")
                })
            })
            put("route", JSONObject().apply { put("final", "proxy") })
        }
        configFile.writeText(config.toString(2))

        return@withContext runCatching {
            val pb = ProcessBuilder(bin.absolutePath, "run", "-c", configFile.absolutePath)
                .redirectErrorStream(true)
            val proc = pb.start()
            process = proc
            activeNodeId = node.id
            LuminaLogger.i("SingBox", "Started node [${node.protocol}] ${node.name} on $LOCAL_PROXY_HOST:$LOCAL_PROXY_PORT")

            // Wait briefly for local port to bind
            repeat(20) {
                if (!proc.isAlive) return@runCatching false
                val ok = runCatching {
                    Socket().use { s ->
                        s.connect(InetSocketAddress(LOCAL_PROXY_HOST, LOCAL_PROXY_PORT), 120)
                        true
                    }
                }.getOrDefault(false)
                if (ok) return@runCatching true
                delay(100)
            }
            proc.isAlive
        }.onFailure {
            LuminaLogger.e("SingBox", "Failed to start sing-box: ${it.message}")
        }.getOrDefault(false)
    }

    fun stop() {
        process?.let { proc ->
            runCatching { proc.destroy() }
            runCatching { if (proc.isAlive) proc.destroyForcibly() }
            LuminaLogger.i("SingBox", "Stopped local sing-box core")
        }
        process = null
        activeNodeId = null
    }

    suspend fun testProxyLatency(
        proxyType: ProxyType,
        host: String,
        port: Int
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val proxy = when (proxyType) {
                ProxyType.NONE -> Proxy.NO_PROXY
                ProxyType.HTTP -> Proxy(Proxy.Type.HTTP, InetSocketAddress(host.trim(), port.coerceIn(1, 65535)))
                ProxyType.SOCKS -> Proxy(Proxy.Type.SOCKS, InetSocketAddress(host.trim(), port.coerceIn(1, 65535)))
                ProxyType.NODE -> Proxy(Proxy.Type.SOCKS, InetSocketAddress(LOCAL_PROXY_HOST, LOCAL_PROXY_PORT))
            }
            val testClient = OkHttpClient.Builder()
                .proxy(proxy)
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            val t0 = System.currentTimeMillis()
            val req = Request.Builder().url("https://www.gstatic.com/generate_204").build()
            testClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 204) {
                    error("HTTP ${resp.code}")
                }
            }
            System.currentTimeMillis() - t0
        }
    }

    suspend fun fetchProxyIpCountry(
        proxyType: ProxyType,
        host: String,
        port: Int
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val proxy = when (proxyType) {
                ProxyType.NONE -> Proxy.NO_PROXY
                ProxyType.HTTP -> Proxy(Proxy.Type.HTTP, InetSocketAddress(host.trim(), port.coerceIn(1, 65535)))
                ProxyType.SOCKS -> Proxy(Proxy.Type.SOCKS, InetSocketAddress(host.trim(), port.coerceIn(1, 65535)))
                ProxyType.NODE -> Proxy(Proxy.Type.SOCKS, InetSocketAddress(LOCAL_PROXY_HOST, LOCAL_PROXY_PORT))
            }
            val c = OkHttpClient.Builder()
                .proxy(proxy)
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder().url("http://ip-api.com/json/?fields=country,query").build()
            c.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val obj = JSONObject(resp.body?.string().orEmpty())
                val country = obj.optString("country", "").ifBlank { "Unknown" }
                val ip = obj.optString("query", "")
                country to ip
            }
        }
    }

    suspend fun testSingleNodeLatency(context: Context, node: ProxyNode): Result<Long> {
        val started = ensureStarted(context, node)
        if (!started) return Result.failure(IllegalStateException("sing-box start failed"))
        return testProxyLatency(ProxyType.NODE, LOCAL_PROXY_HOST, LOCAL_PROXY_PORT)
    }

    val GITHUB_PUBLIC_MIRRORS = listOf(
        "https://gh-proxy.com/",
        "https://ghproxy.net/",
        "https://mirror.ghproxy.com/",
        "https://gh.ddlc.top/",
        "https://ghp.ci/"
    )

    fun isGithubUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.contains("github.com") ||
            lower.contains("githubusercontent.com") ||
            lower.contains("githubassets.com")
    }

    fun stripGithubMirror(url: String): String {
        var rawTarget = url.trim()
        for (m in GITHUB_PUBLIC_MIRRORS) {
            if (rawTarget.startsWith(m, ignoreCase = true)) {
                rawTarget = rawTarget.substring(m.length)
                break
            }
        }
        val nestedIdx = rawTarget.indexOf("https://", startIndex = 8)
            .takeIf { it > 0 } ?: rawTarget.indexOf("http://", startIndex = 8)
        if (nestedIdx > 0) {
            val candidate = rawTarget.substring(nestedIdx)
            if (isGithubUrl(candidate)) return candidate
        }
        return rawTarget
    }

    fun applyGithubMirror(url: String, mirrorPrefix: String): String {
        val cleanMirror = mirrorPrefix.trim().let { if (it.endsWith("/")) it else "$it/" }
        if (cleanMirror.length <= 8) return url
        val trimmed = url.trim()
        if (trimmed.startsWith(cleanMirror, ignoreCase = true)) return trimmed
        val rawTarget = stripGithubMirror(trimmed)
        return if (isGithubUrl(rawTarget)) "$cleanMirror$rawTarget" else trimmed
    }

    suspend fun testGithubMirrorLatency(mirrorPrefix: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val testUrl = applyGithubMirror(
                "https://raw.githubusercontent.com/Nuni-Zixi/Lumina/main/LICENSE",
                mirrorPrefix
            )
            val testClient = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            val t0 = System.currentTimeMillis()
            val req = Request.Builder().url(testUrl).build()
            testClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
            System.currentTimeMillis() - t0
        }
    }

    suspend fun fetchSubscriptionText(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val subClient = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "sing-box/1.14.9")
                .build()
            subClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string().orEmpty()
            }
        }
    }
}
