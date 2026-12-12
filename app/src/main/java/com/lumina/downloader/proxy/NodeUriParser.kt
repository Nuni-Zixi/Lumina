package com.lumina.downloader.proxy

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.util.Base64
import java.util.UUID

data class ProxyNode(
    val id: String,
    val name: String,
    val protocol: String,
    val server: String,
    val port: Int,
    val rawUri: String,
    val outboundJson: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("protocol", protocol)
        put("server", server)
        put("port", port)
        put("rawUri", rawUri)
        put("outboundJson", outboundJson)
    }

    companion object {
        fun fromJson(obj: JSONObject): ProxyNode = ProxyNode(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Node"),
            protocol = obj.optString("protocol", "unknown"),
            server = obj.optString("server", ""),
            port = obj.optInt("port", 443),
            rawUri = obj.optString("rawUri", ""),
            outboundJson = obj.optString("outboundJson", "{}")
        )

        fun listFromJson(raw: String): List<ProxyNode> = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())

        fun listToJson(nodes: List<ProxyNode>): String {
            val arr = JSONArray()
            nodes.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}

object NodeUriParser {

    fun parseNodes(input: String): List<ProxyNode> {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val fromJson = parseSingBoxJson(trimmed)
            if (fromJson.isNotEmpty()) return fromJson
        }
        val lines = if (!trimmed.contains("://")) {
            decodeBase64Safe(trimmed).let { decoded ->
                if (decoded.trim().startsWith("{") || decoded.trim().startsWith("[")) {
                    val fromJson = parseSingBoxJson(decoded.trim())
                    if (fromJson.isNotEmpty()) return fromJson
                }
                decoded.lines()
            }
        } else {
            trimmed.lines()
        }
        return lines.mapNotNull { line ->
            val l = line.trim()
            if (l.isEmpty()) null else parseSingle(l)
        }
    }

    private fun parseSingBoxJson(rawJson: String): List<ProxyNode> = runCatching {
        val arr = if (rawJson.startsWith("[")) {
            JSONArray(rawJson)
        } else {
            JSONObject(rawJson).optJSONArray("outbounds") ?: return emptyList()
        }
        val supported = setOf("vless", "vmess", "shadowsocks", "hysteria", "hysteria2", "anytls")
        val result = mutableListOf<ProxyNode>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val type = obj.optString("type").lowercase()
            if (type !in supported) continue
            val server = obj.optString("server").takeIf { it.isNotBlank() } ?: continue
            val port = obj.optInt("server_port", 443)
            val tag = obj.optString("tag").ifBlank { "$server:$port" }
            val protoLabel = when (type) {
                "shadowsocks" -> "SS"
                "hysteria2" -> "Hy2"
                "hysteria" -> "Hy"
                "anytls" -> "AnyTLS"
                "vmess" -> "VMess"
                else -> "VLESS"
            }
            result.add(
                ProxyNode(
                    id = UUID.randomUUID().toString(),
                    name = tag,
                    protocol = protoLabel,
                    server = server,
                    port = port,
                    rawUri = "singbox://$type@$server:$port#$tag",
                    outboundJson = obj.toString()
                )
            )
        }
        result
    }.getOrDefault(emptyList())

    private fun parseSingle(raw: String): ProxyNode? = runCatching {
        val lower = raw.lowercase()
        when {
            lower.startsWith("vless://") -> parseVless(raw)
            lower.startsWith("vmess://") -> parseVmess(raw)
            lower.startsWith("ss://") -> parseShadowsocks(raw)
            lower.startsWith("hy2://") || lower.startsWith("hysteria2://") -> parseHysteria2(raw)
            lower.startsWith("hy://") || lower.startsWith("hysteria://") -> parseHysteria(raw)
            lower.startsWith("anytls://") -> parseAnyTls(raw)
            else -> null
        }
    }.getOrNull()

    private fun parseVless(raw: String): ProxyNode? {
        val uri = URI(raw)
        val uuid = uri.userInfo ?: return null
        val host = uri.host ?: return null
        val port = uri.port.takeIf { it > 0 } ?: 443
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "$host:$port" }

        val out = JSONObject().apply {
            put("type", "vless")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            params["flow"]?.takeIf { it.isNotBlank() }?.let { put("flow", it) }

            val sec = params["security"]?.lowercase().orEmpty()
            if (sec == "tls" || sec == "reality") {
                put("tls", JSONObject().apply {
                    put("enabled", true)
                    params["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                    if (params["allowInsecure"] == "1" || params["insecure"] == "1") {
                        put("insecure", true)
                    }
                    params["fp"]?.takeIf { it.isNotBlank() }?.let { fp ->
                        put("utls", JSONObject().apply {
                            put("enabled", true)
                            put("fingerprint", fp)
                        })
                    }
                    if (sec == "reality") {
                        put("reality", JSONObject().apply {
                            put("enabled", true)
                            put("public_key", params["pbk"].orEmpty())
                            params["sid"]?.let { put("short_id", it) }
                        })
                    }
                })
            }

            when (params["type"]?.lowercase()) {
                "ws" -> put("transport", JSONObject().apply {
                    put("type", "ws")
                    params["path"]?.let { put("path", it) }
                    params["host"]?.takeIf { it.isNotBlank() }?.let { h ->
                        put("headers", JSONObject().apply { put("Host", h) })
                    }
                })
                "grpc" -> put("transport", JSONObject().apply {
                    put("type", "grpc")
                    params["serviceName"]?.let { put("service_name", it) }
                })
            }
        }
        return ProxyNode(UUID.randomUUID().toString(), name, "VLESS", host, port, raw, out.toString())
    }

    private fun parseVmess(raw: String): ProxyNode? {
        val payload = raw.substringAfter("vmess://").trim()
        val json = JSONObject(decodeBase64Safe(payload))
        val host = json.optString("add").takeIf { it.isNotBlank() } ?: return null
        val port = json.optInt("port", 443)
        val uuid = json.optString("id").takeIf { it.isNotBlank() } ?: return null
        val name = json.optString("ps").ifBlank { "$host:$port" }

        val out = JSONObject().apply {
            put("type", "vmess")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            put("alter_id", json.optInt("aid", 0))
            put("security", json.optString("scy", "auto").ifBlank { "auto" })
            if (json.optString("tls").equals("tls", ignoreCase = true)) {
                put("tls", JSONObject().apply {
                    put("enabled", true)
                    val sni = json.optString("sni").ifBlank { json.optString("host") }
                    if (sni.isNotBlank()) put("server_name", sni)
                })
            }
            when (json.optString("net").lowercase()) {
                "ws" -> put("transport", JSONObject().apply {
                    put("type", "ws")
                    val path = json.optString("path").ifBlank { "/" }
                    put("path", path)
                    val wsHost = json.optString("host")
                    if (wsHost.isNotBlank()) {
                        put("headers", JSONObject().apply { put("Host", wsHost) })
                    }
                })
                "grpc" -> put("transport", JSONObject().apply {
                    put("type", "grpc")
                    put("service_name", json.optString("path"))
                })
            }
        }
        return ProxyNode(UUID.randomUUID().toString(), name, "VMess", host, port, raw, out.toString())
    }

    private fun parseShadowsocks(raw: String): ProxyNode? {
        val after = raw.substringAfter("ss://")
        val name = decodeUrl(after.substringAfter('#', "")).ifBlank { "Shadowsocks" }
        val main = after.substringBefore('#').substringBefore('?')
        val decodedFull = if (!main.contains("@")) decodeBase64Safe(main) else main
        val userInfo = decodedFull.substringBefore('@')
        val hostPort = decodedFull.substringAfter('@')
        val host = hostPort.substringBeforeLast(':').trim('[', ']')
        val port = hostPort.substringAfterLast(':').toIntOrNull() ?: return null
        val cred = if (userInfo.contains(':')) userInfo else decodeBase64Safe(userInfo)
        val method = cred.substringBefore(':')
        val password = cred.substringAfter(':', "")
        if (host.isBlank() || method.isBlank()) return null

        val out = JSONObject().apply {
            put("type", "shadowsocks")
            put("server", host)
            put("server_port", port)
            put("method", method)
            put("password", password)
        }
        val label = if (name == "Shadowsocks") "$host:$port" else name
        return ProxyNode(UUID.randomUUID().toString(), label, "SS", host, port, raw, out.toString())
    }

    private fun parseHysteria2(raw: String): ProxyNode? {
        val normalized = if (raw.startsWith("hy2://", ignoreCase = true)) {
            "hysteria2://" + raw.substring(6)
        } else raw
        val uri = URI(normalized)
        val host = uri.host ?: return null
        val port = uri.port.takeIf { it > 0 } ?: 443
        val password = decodeUrl(uri.rawUserInfo)
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "$host:$port" }

        val out = JSONObject().apply {
            put("type", "hysteria2")
            put("server", host)
            put("server_port", port)
            put("password", password)
            put("tls", JSONObject().apply {
                put("enabled", true)
                params["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                if (params["insecure"] == "1") put("insecure", true)
            })
            if (params["obfs"] == "salamander") {
                put("obfs", JSONObject().apply {
                    put("type", "salamander")
                    put("password", params["obfs-password"].orEmpty())
                })
            }
        }
        return ProxyNode(UUID.randomUUID().toString(), name, "Hy2", host, port, raw, out.toString())
    }

    private fun parseHysteria(raw: String): ProxyNode? {
        val normalized = if (raw.startsWith("hy://", ignoreCase = true)) {
            "hysteria://" + raw.substring(5)
        } else raw
        val uri = URI(normalized)
        val host = uri.host ?: return null
        val port = uri.port.takeIf { it > 0 } ?: 443
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "$host:$port" }

        val out = JSONObject().apply {
            put("type", "hysteria")
            put("server", host)
            put("server_port", port)
            put("up_mbps", params["upmbps"]?.toIntOrNull() ?: 50)
            put("down_mbps", params["downmbps"]?.toIntOrNull() ?: 100)
            params["auth"]?.let { put("auth_str", it) }
            put("tls", JSONObject().apply {
                put("enabled", true)
                (params["peer"] ?: params["sni"])?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                if (params["insecure"] == "1") put("insecure", true)
                params["alpn"]?.takeIf { it.isNotBlank() }?.let { alpn ->
                    put("alpn", JSONArray(alpn.split(',')))
                }
            })
        }
        return ProxyNode(UUID.randomUUID().toString(), name, "Hy", host, port, raw, out.toString())
    }

    private fun parseAnyTls(raw: String): ProxyNode? {
        val uri = URI(raw)
        val host = uri.host ?: return null
        val port = uri.port.takeIf { it > 0 } ?: 443
        val password = decodeUrl(uri.rawUserInfo)
        val params = parseQuery(uri.rawQuery)
        val name = decodeUrl(uri.rawFragment).ifBlank { "$host:$port" }

        val out = JSONObject().apply {
            put("type", "anytls")
            put("server", host)
            put("server_port", port)
            put("password", password)
            put("tls", JSONObject().apply {
                put("enabled", true)
                params["sni"]?.takeIf { it.isNotBlank() }?.let { put("server_name", it) }
                if (params["insecure"] == "1" || params["allowInsecure"] == "1") put("insecure", true)
            })
        }
        return ProxyNode(UUID.randomUUID().toString(), name, "AnyTLS", host, port, raw, out.toString())
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else decodeUrl(pair.substring(0, idx)) to decodeUrl(pair.substring(idx + 1))
        }.toMap()
    }

    private fun decodeUrl(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }

    private fun decodeBase64Safe(raw: String): String {
        val padded = raw.trim().replace('-', '+').replace('_', '/').let { s ->
            val rem = s.length % 4
            if (rem == 0) s else s + "=".repeat(4 - rem)
        }
        return runCatching { String(Base64.getDecoder().decode(padded), Charsets.UTF_8) }.getOrDefault("")
    }
}
