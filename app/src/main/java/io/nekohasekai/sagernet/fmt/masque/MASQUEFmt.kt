package io.nekohasekai.sagernet.fmt.masque

import io.nekohasekai.sagernet.fmt.anyToStringList
import io.nekohasekai.sagernet.ktx.blankAsNull
import io.nekohasekai.sagernet.ktx.isIpAddressV6
import io.nekohasekai.sagernet.ktx.urlSafe
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val MASQUE_WARP_PROTOCOL = "cf-connect-ip"
internal const val MASQUE_WARP_PATH = "/"
internal const val MASQUE_WARP_CONNECT_HOST = "cloudflareaccess.com"
internal const val MASQUE_WARP_SNI = "consumer-masque.cloudflareclient.com"
internal const val MASQUE_HTTP2_CONNECT_MODE_PLAIN = "plain"

private const val HEADER_HOST = "Host"
private const val HEADER_CF_CONNECT_PROTO = "cf-connect-proto"
private const val HEADER_PQ_ENABLED = "pq-enabled"
private const val HEADER_PQ_ENABLED_FALSE = "false"

fun parseMASQUE(url: String): MASQUEBean {
    val link = url.replace("masque://", "https://").toHttpUrlOrNull()
        ?: error("Invalid MASQUE URL: $url")

    return MASQUEBean().apply {
        serverAddress = link.host
        serverPort = link.port
        if (link.username.isNotEmpty()) username = link.username
        if (link.password.isNotEmpty()) password = link.password
        if (!link.fragment.isNullOrEmpty()) name = link.fragment!!

        link.queryParameter("path")?.let { path = it }
        link.queryParameter("version")?.toIntOrNull()?.let {
            if (it in 1..3) httpVersion = it
        }
        (link.queryParameter("disable_version_fallback") ?: link.queryParameter("disableVersionFallback"))?.let {
            disableVersionFallback = it == "true" || it == "1"
        }
        link.queryParameter("warp")?.let {
            warp = it == "true" || it == "1"
        }
        if (link.queryParameter("protocol") == MASQUE_WARP_PROTOCOL) {
            warp = true
        }
        (link.queryParameter("http2_connect_mode") ?: link.queryParameter("http2ConnectMode"))?.let {
            if (it == MASQUE_HTTP2_CONNECT_MODE_PLAIN) warp = true
        }
        (link.queryParameter("disable_capsule_context_id") ?: link.queryParameter("disableCapsuleContextId"))?.let {
            if (it == "true" || it == "1") warp = true
        }
        (link.queryParameter("capsule_include_context_id") ?: link.queryParameter("capsuleIncludeContextId"))?.let {
            if (it == "false" || it == "0") warp = true
        }
        (link.queryParameter("address") ?: link.queryParameter("local_address"))?.let {
            localAddress = it
        }
        link.queryParameter("tls")?.let {
            enableTLS = it != "false" && it != "0"
        }
        (link.queryParameter("sni") ?: link.queryParameter("serverName"))?.let {
            serverName = it
        }
        link.queryParameter("alpn")?.let { alpn = it }
        (link.queryParameter("allowInsecure") ?: link.queryParameter("allow_insecure") ?: link.queryParameter("insecure"))?.let {
            allowInsecure = it == "true" || it == "1"
        }
        (link.queryParameter("disableSNI") ?: link.queryParameter("disable_sni"))?.let {
            disableSNI = it == "true" || it == "1"
        }
        (link.queryParameter("utls") ?: link.queryParameter("fp"))?.let {
            utlsFingerprint = it
        }
        link.queryParameter("mtu")?.toIntOrNull()?.let {
            if (it > 0) mtu = it
        }
        (link.queryParameter("connection_rotation_interval") ?: link.queryParameter("connectionRotationInterval"))?.let {
            connectionRotationInterval = it
        }
        initializeDefaultValues()
    }
}

fun buildSingBoxEndpointMASQUEBean(bean: MASQUEBean): SingBoxOptions.Endpoint_MASQUEClientOptions {
    val isWarp = bean.warp == true && bean.enableTLS != false
    return SingBoxOptions.Endpoint_MASQUEClientOptions().apply {
        type = "masque-client"
        server = bean.serverAddress
        server_port = bean.serverPort
        username = bean.username.blankAsNull()
        password = bean.password.blankAsNull()

        val builtHeaders = LinkedHashMap<String, MutableList<String>>()
        if (!bean.headers.isNullOrBlank()) {
            bean.headers.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val key = line.substring(0, idx).trim()
                    val value = line.substring(idx + 1).trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        builtHeaders.getOrPut(key) { mutableListOf() }.add(value)
                    }
                }
            }
        }
        if (isWarp) {
            protocol = MASQUE_WARP_PROTOCOL
            path = bean.path.blankAsNull() ?: MASQUE_WARP_PATH
            http2_connect_mode = MASQUE_HTTP2_CONNECT_MODE_PLAIN
            disable_capsule_context_id = true
            putHeaderIfAbsent(builtHeaders, HEADER_HOST, MASQUE_WARP_CONNECT_HOST)
            putHeaderIfAbsent(builtHeaders, HEADER_CF_CONNECT_PROTO, MASQUE_WARP_PROTOCOL)
            putHeaderIfAbsent(builtHeaders, HEADER_PQ_ENABLED, HEADER_PQ_ENABLED_FALSE)
        } else {
            path = bean.path.blankAsNull()
        }
        headers = builtHeaders.takeIf { it.isNotEmpty() }

        version = bean.httpVersion ?: 3
        if (bean.disableVersionFallback == true) disable_version_fallback = true
        if ((bean.httpVersion ?: 3) != 1) {
            connection_rotation_interval = bean.connectionRotationInterval.blankAsNull()
        }
        address = bean.localAddress.blankAsNull()?.listByLineOrComma()?.filter { it.isNotBlank() }?.toMutableList()
        mtu = bean.mtu ?: MASQUEBean.DEFAULT_MTU
        if (bean.enableTLS != false) {
            tls = SingBoxOptions.OutboundTLSOptions().apply {
                enabled = true
                server_name = bean.serverName.blankAsNull()
                    ?: if (isWarp) MASQUE_WARP_SNI else null
                if (bean.allowInsecure == true) insecure = true
                if (bean.disableSNI == true) disable_sni = true
                alpn = bean.alpn.blankAsNull()?.listByLineOrComma()?.toMutableList()
                certificate = bean.certificates.blankAsNull()
                bean.utlsFingerprint.blankAsNull()?.let {
                    utls = SingBoxOptions.OutboundUTLSOptions().apply {
                        enabled = true
                        fingerprint = it
                    }
                }
                val fragMethod = bean.tlsFragment.blankAsNull()
                if (fragMethod != null) {
                    fragment = fragMethod
                    if (fragMethod == "segment") {
                        fragment_fallback_delay = bean.tlsFragmentFallbackDelay.blankAsNull()
                    }
                }
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
fun parseMASQUEEndpoint(map: Map<String, Any?>): MASQUEBean = MASQUEBean().apply {
    enableTLS = false
    name = map["tag"]?.toString().orEmpty()
    serverAddress = map["server"]?.toString().orEmpty()
    map["server_port"]?.toString()?.toIntOrNull()?.let { serverPort = it }
    username = map["username"]?.toString().orEmpty()
    password = map["password"]?.toString().orEmpty()
    if (map["protocol"]?.toString() == MASQUE_WARP_PROTOCOL) {
        warp = true
    }
    path = map["path"]?.toString().orEmpty()
    map["version"]?.toString()?.toIntOrNull()?.let {
        if (it in 1..3) httpVersion = it
    }
    disableVersionFallback = map["disable_version_fallback"]?.toString().toBoolean()
    connectionRotationInterval = map["connection_rotation_interval"]?.toString().orEmpty()
    if (map["http2_connect_mode"]?.toString() == MASQUE_HTTP2_CONNECT_MODE_PLAIN) {
        warp = true
    }
    map["disable_capsule_context_id"]?.let {
        if (it.toString().toBoolean()) warp = true
    }
    map["capsule_include_context_id"]?.let {
        if (!it.toString().toBoolean()) warp = true
    }
    localAddress = anyToStringList(map["address"]).joinToString("\n")
    map["mtu"]?.toString()?.toIntOrNull()?.let { mtu = it }

    val parsedHeaders = (map["headers"] as? Map<*, *>)?.let { raw ->
        LinkedHashMap<String, MutableList<String>>().apply {
            for ((k, v) in raw) {
                val key = k?.toString()?.trim().orEmpty()
                if (key.isEmpty()) continue
                val values = anyToStringList(v)
                if (values.isNotEmpty()) {
                    put(key, values.toMutableList())
                }
            }
        }
    }

    (map["tls"] as? Map<*, *>)?.let { tlsMap ->
        if (tlsMap["enabled"]?.toString().toBoolean()) {
            enableTLS = true
            serverName = tlsMap["server_name"]?.toString().orEmpty()
            allowInsecure = tlsMap["insecure"]?.toString().toBoolean()
            disableSNI = tlsMap["disable_sni"]?.toString().toBoolean()
            alpn = anyToStringList(tlsMap["alpn"]).joinToString(",")
            certificates = anyToStringList(tlsMap["certificate"]).joinToString("\n")
            (tlsMap["utls"] as? Map<*, *>)?.let { utlsMap ->
                if (utlsMap["enabled"]?.toString().toBoolean()) {
                    utlsFingerprint = utlsMap["fingerprint"]?.toString().orEmpty()
                }
            }
            val rawFrag = tlsMap["fragment"]
            tlsFragment = when (rawFrag) {
                is Boolean -> if (rawFrag) "segment" else ""
                is String -> rawFrag
                else -> if (tlsMap["record_fragment"]?.toString().toBoolean()) "record" else ""
            }
            tlsMap["fragment_fallback_delay"]?.toString()?.takeIf { it.isNotBlank() }?.let {
                tlsFragmentFallbackDelay = it
            }
        }
    }

    if (warp == true) {
        if (path == MASQUE_WARP_PATH) {
            path = ""
        }
        if (serverName == MASQUE_WARP_SNI) {
            serverName = ""
        }
        parsedHeaders?.let { headerMap ->
            removeDefaultHeader(headerMap, HEADER_HOST, MASQUE_WARP_CONNECT_HOST)
            removeDefaultHeader(headerMap, HEADER_CF_CONNECT_PROTO, MASQUE_WARP_PROTOCOL)
            removeDefaultHeader(headerMap, HEADER_PQ_ENABLED, HEADER_PQ_ENABLED_FALSE)
        }
    }
    parsedHeaders?.takeIf { it.isNotEmpty() }?.let { headerMap ->
        headers = headerMap.entries.joinToString("\n") { (key, values) ->
            "$key:${values.joinToString(",")}"
        }
    }
    initializeDefaultValues()
}

private fun putHeaderIfAbsent(
    headers: MutableMap<String, MutableList<String>>,
    name: String,
    value: String,
) {
    if (headers.keys.none { it.equals(name, ignoreCase = true) }) {
        headers[name] = mutableListOf(value)
    }
}

private fun removeDefaultHeader(
    headers: MutableMap<String, MutableList<String>>,
    name: String,
    defaultValue: String,
) {
    val existingKey = headers.keys.firstOrNull { it.equals(name, ignoreCase = true) } ?: return
    if (headers[existingKey] == listOf(defaultValue)) {
        headers.remove(existingKey)
    }
}

fun MASQUEBean.toUri(): String {
    val builder = StringBuilder("masque://")
    val user = username.orEmpty()
    val pass = password.orEmpty()
    if (user.isNotBlank() || pass.isNotBlank()) {
        builder.append(user.urlSafe()).append(":").append(pass.urlSafe()).append("@")
    }
    val addr = serverAddress.orEmpty()
    if (addr.isIpAddressV6()) {
        builder.append("[$addr]")
    } else {
        builder.append(addr)
    }
    builder.append(":").append(if (serverPort > 0) serverPort else 443)

    val params = mutableListOf<String>()
    if (!path.isNullOrBlank()) params.add("path=${path.urlSafe()}")
    if (httpVersion != null && httpVersion != 3) params.add("version=$httpVersion")
    if (disableVersionFallback == true) params.add("disable_version_fallback=true")
    if (warp == true) params.add("warp=1")
    if (!localAddress.isNullOrBlank()) params.add("address=${localAddress.urlSafe()}")
    if (enableTLS == false) params.add("tls=false")
    if (!serverName.isNullOrBlank()) params.add("sni=${serverName.urlSafe()}")
    if (!alpn.isNullOrBlank()) params.add("alpn=${alpn.urlSafe()}")
    if (allowInsecure == true) params.add("allowInsecure=true")
    if (disableSNI == true) params.add("disableSNI=true")
    if (!utlsFingerprint.isNullOrBlank()) params.add("utls=${utlsFingerprint.urlSafe()}")
    if (mtu != null && mtu != MASQUEBean.DEFAULT_MTU) params.add("mtu=$mtu")
    if (!connectionRotationInterval.isNullOrBlank()) {
        params.add("connection_rotation_interval=${connectionRotationInterval.urlSafe()}")
    }
    if (params.isNotEmpty()) {
        builder.append("?").append(params.joinToString("&"))
    }
    if (!name.isNullOrBlank()) {
        builder.append("#").append(name.urlSafe())
    }
    return builder.toString()
}
