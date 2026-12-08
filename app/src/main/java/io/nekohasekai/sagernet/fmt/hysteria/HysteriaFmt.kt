package io.nekohasekai.sagernet.fmt.hysteria

import io.nekohasekai.sagernet.ProtocolProvider
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.LOCALHOST
import io.nekohasekai.sagernet.ktx.*
import io.nekohasekai.sagernet.fmt.v2ray.isCertSha256PinString
import io.nekohasekai.sagernet.fmt.v2ray.normalizeCertSha256Pins
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.plugin.Plugins
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File


// hysteria://host:port?auth=123456&peer=sni.domain&insecure=1|0&upmbps=100&downmbps=100&alpn=hysteria&obfs=xplus&obfsParam=123456#remarks
fun parseHysteria1(url: String): HysteriaBean {
    val link = url.replace("hysteria://", "https://").toHttpUrlOrNull() ?: error(
        "invalid hysteria link $url"
    )
    return HysteriaBean().apply {
        initializeDefaultValues()
        protocolVersion = 1
        serverAddress = link.host
        serverPort = link.port
        serverPorts = link.port.toString()
        name = link.fragment

        (link.queryParameter("mport") ?: link.queryParameter("ports"))?.also {
            serverPorts = it
        }
        (link.queryParameter("peer") ?: link.queryParameter("sni") ?: link.queryParameter("server_name"))?.also {
            sni = it
        }
        (link.queryParameter("auth") ?: link.queryParameter("auth_str") ?: link.queryParameter("auth-str") ?: link.queryParameter("password"))?.takeIf { it.isNotBlank() }?.also {
            authPayloadType = HysteriaBean.TYPE_STRING
            authPayload = it
        }
        (link.queryParameter("insecure") ?: link.queryParameter("allowInsecure") ?: link.queryParameter("skip-cert-verify"))?.also {
            allowInsecure = it == "1" || it == "true"
        }
        (link.queryParameter("upmbps") ?: link.queryParameter("up_mbps") ?: link.queryParameter("up"))?.also {
            uploadMbps = it.substringBefore(" ").toIntOrNull() ?: uploadMbps
        }
        (link.queryParameter("downmbps") ?: link.queryParameter("down_mbps") ?: link.queryParameter("down"))?.also {
            downloadMbps = it.substringBefore(" ").toIntOrNull() ?: downloadMbps
        }
        link.queryParameter("alpn")?.also {
            if (it != "none") alpn = it
        }
        (link.queryParameter("obfsParam")
            ?: link.queryParameter("obfs_param")
            ?: link.queryParameter("obfs-param")
            ?: link.queryParameter("obfs-password")
            ?: link.queryParameter("obfs")?.takeIf { it.lowercase() != "xplus" }
        )?.also {
            obfuscation = it
        }
        (link.queryParameter("hop_interval") ?: link.queryParameter("hop-interval"))?.toIntOrNull()?.also {
            hopInterval = it
        }
        (link.queryParameter("recv_window_conn") ?: link.queryParameter("recv-window-conn"))?.toIntOrNull()?.also {
            streamReceiveWindow = it
        }
        (link.queryParameter("recv_window") ?: link.queryParameter("recv-window"))?.toIntOrNull()?.also {
            connectionReceiveWindow = it
        }
        (link.queryParameter("disable_mtu_discovery") ?: link.queryParameter("disable-mtu-discovery"))?.also {
            disableMtuDiscovery = it == "1" || it == "true"
        }
        protocol = when (link.queryParameter("protocol")?.lowercase()) {
            "faketcp" -> HysteriaBean.PROTOCOL_FAKETCP
            "wechat-video" -> HysteriaBean.PROTOCOL_WECHAT_VIDEO
            else -> HysteriaBean.PROTOCOL_UDP
        }
    }
}

// hysteria2://[auth@]hostname[:port]/?[key=value]&[key=value]...
fun parseHysteria2(url: String): HysteriaBean {
    val link = url
        .replace("hysteria2://", "https://")
        .replace("hy2://", "https://")
        .toHttpUrlOrNull() ?: error("invalid hysteria link $url")
    return HysteriaBean().apply {
        initializeDefaultValues()
        protocolVersion = 2
        serverAddress = link.host
        serverPort = link.port
        serverPorts = link.port.toString()
        authPayload = if (link.password.isNotBlank()) {
            link.username + ":" + link.password
        } else {
            link.username
        }
        name = link.fragment

        link.queryParameter("mport")?.also {
            serverPorts = it
        }
        link.queryParameter("sni")?.also {
            sni = it
        }
        link.queryParameter("insecure")?.also {
            allowInsecure = it == "1" || it == "true"
        }
//        link.queryParameter("upmbps")?.also {
//            uploadMbps = it.toIntOrNull() ?: uploadMbps
//        }
//        link.queryParameter("downmbps")?.also {
//            downloadMbps = it.toIntOrNull() ?: downloadMbps
//        }
        link.queryParameter("obfs-password")?.also {
            obfuscation = it
        }
        (link.queryParameter("pinSHA256") ?: link.queryParameter("pin-sha256") ?: link.queryParameter("pin_sha256"))?.also {
            pinSHA256 = it
        }
        (link.queryParameter("bbr_profile") ?: link.queryParameter("bbr"))?.also {
            bbrProfile = it
        }
        link.queryParameter("disable_chrome_parrot")?.also {
            disableChromeParrot = it == "1" || it == "true"
        }
        link.queryParameter("brutal_debug")?.also {
            brutalDebug = it == "1" || it == "true"
        }
        link.queryParameter("obfs")?.also {
            obfsType = it
        }
        (link.queryParameter("hop_interval") ?: link.queryParameter("hop-interval"))?.toIntOrNull()?.also {
            hopInterval = it
        }
        (link.queryParameter("hop_interval_max") ?: link.queryParameter("hop-interval-max"))?.toIntOrNull()?.also {
            hopIntervalMax = it
        }
        val hasRealm = link.queryParameter("realm") == "1" ||
                link.queryParameter("realm") == "true" ||
                !link.queryParameter("realm_server").isNullOrBlank() ||
                !link.queryParameter("realm_server_url").isNullOrBlank()
        if (hasRealm) {
            enableRealm = true
            realmServerURL = link.queryParameter("realm_server")
                ?: link.queryParameter("realm_server_url")
                ?: ""
            realmId = link.queryParameter("realm_id") ?: ""
            realmToken = link.queryParameter("realm_token") ?: ""
            realmStunServers = (link.queryParameter("realm_stun")
                ?: link.queryParameter("stun_servers")
                ?: "").replace(",", "\n")
            realmIPVersion = link.queryParameter("realm_ip_version")?.toIntOrNull() ?: 0
            realmPortMapping = link.queryParameter("realm_port_mapping") == "1" ||
                    link.queryParameter("realm_port_mapping") == "true"
            link.queryParameter("realm_port_mapping_timeout")?.toIntOrNull()?.let {
                realmPortMappingTimeout = it
            }
            link.queryParameter("realm_port_mapping_lifetime")?.toIntOrNull()?.let {
                realmPortMappingLifetime = it
            }
        }
    }
}

fun HysteriaBean.toUri(): String {
    var un = ""
    var pw = ""
    if (protocolVersion == 2) {
        if (authPayload.contains(":")) {
            un = authPayload.substringBefore(":")
            pw = authPayload.substringAfter(":")
        } else {
            un = authPayload
        }
    }
    //
    val builder = linkBuilder()
        .host(serverAddress)
        .port(getFirstPort(serverPorts))
        .username(un)
        .password(pw)
    if (isMultiPort(displayAddress())) {
        builder.addQueryParameter("mport", serverPorts)
    }
    if (name.isNotBlank()) {
        builder.encodedFragment(name.urlSafe())
    }
    if (allowInsecure) {
        builder.addQueryParameter("insecure", "1")
    }
    if (protocolVersion == 1) {
        if (sni.isNotBlank()) {
            builder.addQueryParameter("peer", sni)
        }
        if (authPayload.isNotBlank()) {
            builder.addQueryParameter("auth", authPayload)
        }
        builder.addQueryParameter("upmbps", "$uploadMbps")
        builder.addQueryParameter("downmbps", "$downloadMbps")
        if (alpn.isNotBlank()) {
            builder.addQueryParameter("alpn", alpn)
        }
        if (obfuscation.isNotBlank()) {
            builder.addQueryParameter("obfs", "xplus")
            builder.addQueryParameter("obfsParam", obfuscation)
        }
        when (protocol) {
            HysteriaBean.PROTOCOL_FAKETCP -> {
                builder.addQueryParameter("protocol", "faketcp")
            }

            HysteriaBean.PROTOCOL_WECHAT_VIDEO -> {
                builder.addQueryParameter("protocol", "wechat-video")
            }
        }
    } else {
        if (sni.isNotBlank()) {
            builder.addQueryParameter("sni", sni)
        }
        if (!pinSHA256.isNullOrBlank()) {
            builder.addQueryParameter("pinSHA256", pinSHA256)
        }
        if (!bbrProfile.isNullOrBlank()) {
            builder.addQueryParameter("bbr_profile", bbrProfile)
        }
        if (disableChromeParrot == true) {
            builder.addQueryParameter("disable_chrome_parrot", "1")
        }
        if (brutalDebug == true) {
            builder.addQueryParameter("brutal_debug", "1")
        }
        if (obfuscation.isNotBlank()) {
            builder.addQueryParameter("obfs", if (!obfsType.isNullOrBlank()) obfsType else "salamander")
            builder.addQueryParameter("obfs-password", obfuscation)
        }
        if (hopInterval != null && hopInterval > 0) {
            builder.addQueryParameter("hop_interval", hopInterval.toString())
        }
        if (hopIntervalMax != null && hopIntervalMax > 0) {
            builder.addQueryParameter("hop_interval_max", hopIntervalMax.toString())
        }
        if (enableRealm == true) {
            builder.addQueryParameter("realm", "1")
            if (!realmServerURL.isNullOrBlank()) {
                builder.addQueryParameter("realm_server", realmServerURL)
            }
            if (!realmId.isNullOrBlank()) {
                builder.addQueryParameter("realm_id", realmId)
            }
            if (!realmToken.isNullOrBlank()) {
                builder.addQueryParameter("realm_token", realmToken)
            }
            if (!realmStunServers.isNullOrBlank()) {
                builder.addQueryParameter("realm_stun", realmStunServers.replace("\n", ","))
            }
            if (realmIPVersion != null && realmIPVersion > 0) {
                builder.addQueryParameter("realm_ip_version", realmIPVersion.toString())
            }
            if (realmPortMapping == true) {
                builder.addQueryParameter("realm_port_mapping", "1")
                if (realmPortMappingTimeout != null && realmPortMappingTimeout > 0) {
                    builder.addQueryParameter("realm_port_mapping_timeout", realmPortMappingTimeout.toString())
                }
                if (realmPortMappingLifetime != null && realmPortMappingLifetime > 0) {
                    builder.addQueryParameter("realm_port_mapping_lifetime", realmPortMappingLifetime.toString())
                }
            }
        }
    }
    return builder.toLink(if (protocolVersion == 2) "hy2" else "hysteria")
}

fun JSONObject.parseHysteria1Json(): HysteriaBean {
    // TODO parse HY2 JSON+YAML
    return HysteriaBean().apply {
        protocolVersion = 1
        serverAddress = optString("server").substringBeforeLast(":")
        serverPorts = optString("server").substringAfterLast(":")
        uploadMbps = getIntNya("up_mbps")
        downloadMbps = getIntNya("down_mbps")
        obfuscation = getStr("obfs")
        getStr("auth")?.also {
            authPayloadType = HysteriaBean.TYPE_BASE64
            authPayload = it
        }
        getStr("auth_str")?.also {
            authPayloadType = HysteriaBean.TYPE_STRING
            authPayload = it
        }
        protocol = when (getStr("protocol")?.lowercase()) {
            "faketcp" -> HysteriaBean.PROTOCOL_FAKETCP
            "wechat-video" -> HysteriaBean.PROTOCOL_WECHAT_VIDEO
            else -> HysteriaBean.PROTOCOL_UDP
        }
        sni = getStr("server_name")
        getStr("alpn")?.also { if (it != "none") alpn = it }
        allowInsecure = getBool("insecure")

        streamReceiveWindow = getIntNya("recv_window_conn")
        connectionReceiveWindow = getIntNya("recv_window")
        disableMtuDiscovery = getBool("disable_mtu_discovery")
    }
}

fun HysteriaBean.buildHysteria1Config(port: Int, cacheFile: (() -> File)?): String {
    if (protocolVersion != 1) {
        throw Exception("error version: $protocolVersion")
    }
    return JSONObject().apply {
        put("server", displayAddress())
        when (protocol) {
            HysteriaBean.PROTOCOL_FAKETCP -> {
                put("protocol", "faketcp")
            }

            HysteriaBean.PROTOCOL_WECHAT_VIDEO -> {
                put("protocol", "wechat-video")
            }
        }
        put("up_mbps", uploadMbps)
        put("down_mbps", downloadMbps)
        put(
            "socks5", JSONObject(
                mapOf(
                    "listen" to "$LOCALHOST:$port",
                )
            )
        )
        put("retry", 5)
        put("fast_open", true)
        put("lazy_start", true)
        put("obfs", obfuscation)
        when (authPayloadType) {
            HysteriaBean.TYPE_BASE64 -> put("auth", authPayload)
            HysteriaBean.TYPE_STRING -> put("auth_str", authPayload)
        }
        if (sni.isBlank() && finalAddress == LOCALHOST && !serverAddress.isIpAddress()) {
            sni = serverAddress
        }
        if (sni.isNotBlank()) {
            put("server_name", sni)
        }
        if (alpn.isNotBlank()) put("alpn", alpn)
        if (caText.isNotBlank() && cacheFile != null) {
            val caFile = cacheFile()
            caFile.writeText(caText)
            put("ca", caFile.absolutePath)
        }

        if (allowInsecure) put("insecure", true)
        if (streamReceiveWindow > 0) put("recv_window_conn", streamReceiveWindow)
        if (connectionReceiveWindow > 0) put("recv_window", connectionReceiveWindow)
        if (disableMtuDiscovery) put("disable_mtu_discovery", true)

        put("hop_interval", hopInterval)
    }.toStringPretty()
}

fun HysteriaBean.buildHysteria2Config(port: Int, cacheFile: (() -> File)?): String {
    return JSONObject().apply {
        put("server", displayAddress())
        put("auth", authPayload)
        put("fastOpen", true)
        put("lazy", true)
        if (obfuscation.isNotBlank()) {
            put("obfs", JSONObject().apply {
                put("type", "salamander")
                put("salamander", JSONObject().apply {
                    put("password", obfuscation)
                })
            })
        }
        put("socks5", JSONObject().apply {
            put("listen", "$LOCALHOST:$port")
        })
        put("tls", JSONObject().apply {
            if (sni.isNotBlank()) {
                put("sni", sni)
            }
            if (allowInsecure) {
                put("insecure", true)
            }
            if (caText.isNotBlank() && cacheFile != null) {
                val caFile = cacheFile()
                caFile.writeText(caText)
                put("ca", caFile.absolutePath)
            }
        })
        if (uploadMbps > 0 || downloadMbps > 0) {
            put("bandwidth", JSONObject().apply {
                if (uploadMbps > 0) put("up", "$uploadMbps mbps")
                if (downloadMbps > 0) put("down", "$downloadMbps mbps")
            })
        }
    }.toStringPretty()
}

fun isMultiPort(hyAddr: String): Boolean {
    if (!hyAddr.contains(":")) return false
    val p = hyAddr.substringAfterLast(":")
    if (p.contains("-") || p.contains(",")) return true
    return false
}

fun getFirstPort(portStr: String): Int {
    return portStr.substringBefore(":").substringBefore(",").toIntOrNull() ?: 443
}

fun HysteriaBean.canUseSingBox(): Boolean {
    val version = protocolVersion ?: 2
    // Hysteria 2 has no plugin option and is fully natively supported by sing-box core
    if (version == 2) return true

    // Hysteria 1: Strictly prioritize native sing-box core.
    // Only use external plugin if user explicitly switched to PLUGIN mode AND the plugin is installed.
    val provider = try {
        DataStore.providerHysteria
    } catch (_: Throwable) {
        ProtocolProvider.CORE
    }
    if (provider == ProtocolProvider.PLUGIN && Plugins.getPluginExternal("hysteria-plugin") != null) {
        return false
    }
    val proto = protocol ?: HysteriaBean.PROTOCOL_UDP
    if (proto != HysteriaBean.PROTOCOL_UDP && Plugins.getPluginExternal("hysteria-plugin") != null) {
        return false
    }
    return true
}

fun buildSingBoxOutboundHysteriaBean(bean: HysteriaBean): SingBoxOptions.SingBoxOption {
    return when (bean.protocolVersion) {
        1 -> SingBoxOptions.Outbound_HysteriaOptions().apply {
            type = "hysteria"
            server = bean.serverAddress
            val sPorts = bean.serverPorts?.takeIf { it.isNotBlank() } ?: "${bean.serverPort}"
            val port = sPorts.toIntOrNull()
            if (port != null) {
                server_port = port
            } else {
                server_ports = hopPortsToSingboxList(sPorts)
                server_port = getFirstPort(sPorts)
            }
            if (bean.hopInterval != null && bean.hopInterval > 0) {
                hop_interval = "${bean.hopInterval}s"
            }
            up_mbps = if (bean.uploadMbps != null && bean.uploadMbps > 0) bean.uploadMbps else 10
            down_mbps = if (bean.downloadMbps != null && bean.downloadMbps > 0) bean.downloadMbps else 50
            obfs = bean.obfuscation
            disable_mtu_discovery = bean.disableMtuDiscovery == true
            when (bean.authPayloadType) {
                HysteriaBean.TYPE_BASE64 -> auth = bean.authPayload
                HysteriaBean.TYPE_STRING -> auth_str = bean.authPayload
                else -> {
                    if (!bean.authPayload.isNullOrBlank()) {
                        auth_str = bean.authPayload
                    }
                }
            }
            if (bean.streamReceiveWindow != null && bean.streamReceiveWindow > 0) {
                recv_window_conn = bean.streamReceiveWindow.toLong()
            }
            if (bean.connectionReceiveWindow != null && bean.connectionReceiveWindow > 0) {
                recv_window = bean.connectionReceiveWindow.toLong()
            }
            tls = SingBoxOptions.OutboundTLSOptions().apply {
                if (!bean.sni.isNullOrBlank()) {
                    server_name = bean.sni
                } else if (!bean.serverAddress.isNullOrBlank() && !bean.serverAddress.isIpAddress()) {
                    server_name = bean.serverAddress
                }
                if (!bean.alpn.isNullOrBlank()) {
                    alpn = bean.alpn.listByLineOrComma()
                }
                if (!bean.caText.isNullOrBlank()) {
                    val cert = bean.caText.trim()
                    if (isCertSha256PinString(cert)) {
                        certificate_sha256 = normalizeCertSha256Pins(cert).takeIf { it.isNotEmpty() }
                    } else {
                        certificate = bean.caText
                    }
                }
                if (!bean.pinSHA256.isNullOrBlank()) {
                    certificate_sha256 = normalizeCertSha256Pins(bean.pinSHA256).takeIf { it.isNotEmpty() }
                }
                insecure = bean.allowInsecure == true || (try { DataStore.globalAllowInsecure } catch (_: Throwable) { false })
                enabled = true
            }
        }

        2 -> SingBoxOptions.Outbound_Hysteria2Options().apply {
            type = "hysteria2"
            if (bean.enableRealm == true && !bean.realmServerURL.isNullOrBlank()) {
                server = ""
                server_port = null
                server_ports = null
                realm = SingBoxOptions.Hysteria2Realm().apply {
                    server_url = bean.realmServerURL.trim()
                    if (!bean.realmToken.isNullOrBlank()) {
                        token = bean.realmToken.trim()
                    }
                    realm_id = bean.realmId?.trim() ?: ""
                    stun_servers = bean.realmStunServers?.listByLineOrComma()?.toMutableList() ?: mutableListOf()
                    if (bean.realmIPVersion != null && bean.realmIPVersion != 0) {
                        ip_version = bean.realmIPVersion
                    }
                    if (bean.realmPortMapping == true) {
                        port_mapping = SingBoxOptions.Hysteria2RealmPortMapping().apply {
                            enabled = true
                            if (bean.realmPortMappingTimeout != null && bean.realmPortMappingTimeout > 0) {
                                timeout = "${bean.realmPortMappingTimeout}s"
                            }
                            if (bean.realmPortMappingLifetime != null && bean.realmPortMappingLifetime > 0) {
                                lifetime = "${bean.realmPortMappingLifetime}s"
                            }
                        }
                    }
                }
            } else {
                server = bean.serverAddress
                val port = bean.serverPorts.toIntOrNull()
                if (port != null) {
                    server_port = port
                } else {
                    server_ports = hopPortsToSingboxList(bean.serverPorts)
                    if (bean.hopInterval != null && bean.hopInterval > 0) {
                        hop_interval = "${bean.hopInterval}s"
                    }
                    if (bean.hopIntervalMax != null && bean.hopIntervalMax > 0) {
                        hop_interval_max = "${bean.hopIntervalMax}s"
                    }
                }
            }
            up_mbps = bean.uploadMbps
            down_mbps = bean.downloadMbps
            if (!bean.bbrProfile.isNullOrBlank()) {
                bbr_profile = bean.bbrProfile
            }
            if (bean.disableChromeParrot == true) {
                disable_chrome_parrot = true
            }
            if (bean.brutalDebug == true) {
                brutal_debug = true
            }
            if (bean.disableMtuDiscovery == true) {
                disable_path_mtu_discovery = true
            }
            if (bean.streamReceiveWindow != null && bean.streamReceiveWindow > 0) {
                stream_receive_window = bean.streamReceiveWindow.toLong()
            }
            if (bean.connectionReceiveWindow != null && bean.connectionReceiveWindow > 0) {
                connection_receive_window = bean.connectionReceiveWindow.toLong()
            }
            if (!bean.obfuscation.isNullOrBlank()) {
                obfs = SingBoxOptions.Hysteria2Obfs().apply {
                    type = if (!bean.obfsType.isNullOrBlank()) bean.obfsType else "salamander"
                    password = bean.obfuscation
                    if (type == "gecko") {
                        if (bean.geckoMinPacketSize != null && bean.geckoMinPacketSize > 0) {
                            min_packet_size = bean.geckoMinPacketSize
                        }
                        if (bean.geckoMaxPacketSize != null && bean.geckoMaxPacketSize > 0) {
                            max_packet_size = bean.geckoMaxPacketSize
                        }
                    }
                }
            }
            password = bean.authPayload
            tls = SingBoxOptions.OutboundTLSOptions().apply {
                if (!bean.sni.isNullOrBlank()) {
                    server_name = bean.sni
                } else if (bean.enableRealm == true && !bean.realmServerURL.isNullOrBlank()) {
                    try {
                        val host = java.net.URI(bean.realmServerURL).host
                        if (!host.isNullOrBlank()) server_name = host
                    } catch (_: Exception) {}
                }
                alpn = listOf("h3")
                if (!bean.caText.isNullOrBlank()) {
                    val cert = bean.caText.trim()
                    if (isCertSha256PinString(cert)) {
                        certificate_sha256 = normalizeCertSha256Pins(cert).takeIf { it.isNotEmpty() }
                    } else {
                        certificate = bean.caText
                    }
                }
                if (!bean.pinSHA256.isNullOrBlank()) {
                    certificate_sha256 = normalizeCertSha256Pins(bean.pinSHA256).takeIf { it.isNotEmpty() }
                }
                insecure = bean.allowInsecure == true || (try { DataStore.globalAllowInsecure } catch (_: Throwable) { false })
                enabled = true
            }
        }

        else -> error("error_version $bean.protocolVersion")
    }
}

fun hopPortsToSingboxList(s: String): List<String> {
    return s.split(",").mapNotNull {
        val p = it.trim().replace("-", ":")
        when {
            p.isEmpty() -> null
            p.contains(":") -> p
            p.toIntOrNull() != null -> "$p:$p"
            else -> p
        }
    }
}
