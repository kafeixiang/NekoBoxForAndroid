package io.nekohasekai.sagernet.fmt.naive

import io.nekohasekai.sagernet.ProtocolProvider
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.LOCALHOST
import io.nekohasekai.sagernet.ktx.*
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.plugin.Plugins
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

fun parseNaive(link: String): NaiveBean {
    val proto = link.substringAfter("+").substringBefore(":")
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid naive link: $link")
    return NaiveBean().also {
        it.proto = proto
    }.apply {
        serverAddress = url.host
        serverPort = url.port
        username = url.username
        password = url.password
        sni = url.queryParameter("sni")
        certificates = url.queryParameter("cert")
        extraHeaders = url.queryParameter("extra-headers")?.replace("\r\n", "\n")
        insecureConcurrency = url.queryParameter("insecure-concurrency")?.toIntOrNull()
        name = url.fragment
        initializeDefaultValues()
    }
}

fun NaiveBean.toUri(proxyOnly: Boolean = false): String {
    val builder = linkBuilder().host(finalAddress ?: serverAddress ?: "").port(if (finalPort != 0) finalPort else (serverPort ?: 443))
    if (!username.isNullOrBlank()) {
        builder.username(username)
        if (!password.isNullOrBlank()) {
            builder.password(password)
        }
    }
    if (!proxyOnly) {
        if (!sni.isNullOrBlank()) {
            builder.addQueryParameter("sni", sni)
        }
        if (!certificates.isNullOrBlank()) {
            builder.addQueryParameter("cert", certificates)
        }
        if (!extraHeaders.isNullOrBlank()) {
            builder.addQueryParameter("extra-headers", extraHeaders)
        }
        if (!name.isNullOrBlank()) {
            builder.encodedFragment(name.urlSafe())
        }
        if ((insecureConcurrency ?: 0) > 0) {
            builder.addQueryParameter("insecure-concurrency", "$insecureConcurrency")
        }
    }
    return builder.toLink(if (proxyOnly) (proto ?: "https") else "naive+${proto ?: "https"}", false)
}

fun NaiveBean.buildNaiveConfig(port: Int): String {
    return JSONObject().apply {
        // process ipv6
        finalAddress = finalAddress.wrapIPV6Host()
        serverAddress = serverAddress.wrapIPV6Host()

        // process sni
        if (sni.isNotBlank()) {
            put("host-resolver-rules", "MAP $sni $finalAddress")
            finalAddress = sni
        } else {
            if (serverAddress.isIpAddress()) {
                // for naive, using IP as SNI name hardly happens
                // and host-resolver-rules cannot resolve the SNI problem
                // so do nothing
            } else {
                put("host-resolver-rules", "MAP $serverAddress $finalAddress")
                finalAddress = serverAddress
            }
        }

        put("listen", "socks://$LOCALHOST:$port")
        put("proxy", toUri(true))
        if (extraHeaders.isNotBlank()) {
            put("extra-headers", extraHeaders.split("\n").joinToString("\r\n"))
        }
        if (DataStore.logLevel > 0) {
            put("log", "")
        }
        if (insecureConcurrency > 0) {
            put("insecure-concurrency", insecureConcurrency)
        }
    }.toStringPretty()
}

fun NaiveBean.canUseSingBox(): Boolean {
    val provider = try {
        DataStore.providerNaive
    } catch (_: Throwable) {
        ProtocolProvider.CORE
    }
    if (provider == ProtocolProvider.PLUGIN && Plugins.getPluginExternal("naive-plugin") != null) return false
    return true
}

fun buildSingBoxOutboundNaiveBean(bean: NaiveBean): SingBoxOptions.Outbound_NaiveOptions {
    return SingBoxOptions.Outbound_NaiveOptions().apply {
        type = "naive"
        server = bean.serverAddress
        server_port = bean.serverPort
        username = bean.username.blankAsNull()
        password = bean.password.blankAsNull()
        if (bean.proto.equals("quic", ignoreCase = true)) {
            quic = true
            quic_congestion_control = bean.quicCongestionControl.blankAsNull()
        }
        if (!bean.extraHeaders.isNullOrBlank()) {
            val headersMap = mutableMapOf<String, MutableList<String>>()
            bean.extraHeaders.lineSequence().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotBlank() && trimmed.contains(":")) {
                    val key = trimmed.substringBefore(":").trim()
                    val value = trimmed.substringAfter(":").trim()
                    headersMap.getOrPut(key) { mutableListOf() }.add(value)
                }
            }
            if (headersMap.isNotEmpty()) {
                extra_headers = headersMap
            }
        }
        bean.insecureConcurrency?.takeIf { it > 0 }?.let {
            insecure_concurrency = it
        }
        connection_rotation_interval = bean.connectionRotationInterval.blankAsNull()
        if (bean.sUoT == true) {
            udp_over_tcp = SingBoxOptions.UDPOverTCPOptions().apply {
                enabled = true
            }
        }
        tls = SingBoxOptions.OutboundTLSOptions().apply {
            enabled = true
            server_name = bean.sni.blankAsNull() ?: bean.serverAddress.takeUnless { it.isIpAddress() }
            if (!bean.certificates.isNullOrBlank()) {
                certificate = bean.certificates
            }
        }
    }
}
