package io.nekohasekai.sagernet.fmt.netbird

import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.fmt.anyToStringList
import io.nekohasekai.sagernet.fmt.tailscale.defaultTailscaleHostname
import io.nekohasekai.sagernet.ktx.blankAsNull
import io.nekohasekai.sagernet.ktx.linkBuilder
import io.nekohasekai.sagernet.ktx.toLink
import io.nekohasekai.sagernet.ktx.urlSafe
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File

fun buildSingBoxEndpointNetBirdBean(
    bean: NetBirdBean,
    profileId: Long? = null,
    fallbackHostname: String? = defaultTailscaleHostname(),
): SingBoxOptions.Endpoint_NetBirdOptions {
    val defaultStateDirName = if (profileId != null && profileId > 0L) "netbird-$profileId" else "netbird"
    return SingBoxOptions.Endpoint_NetBirdOptions().apply {
        type = "netbird"
        state_directory = bean.stateDirectory.blankAsNull()
            ?: runCatching {
                File(SagerNet.application.noBackupFilesDir, defaultStateDirName).apply { mkdirs() }.absolutePath
            }.getOrNull()
        management_url = bean.managementURL.blankAsNull()
        setup_key = bean.setupKey.blankAsNull()
        hostname = bean.hostname.blankAsNull() ?: fallbackHostname?.blankAsNull()
        extra_dns_labels = bean.extraDNSLabels.blankAsNull()?.listByLineOrComma()?.filter { it.isNotBlank() }?.toMutableList()
        pre_shared_key = bean.preSharedKey.blankAsNull()
        post_quantum = bean.postQuantum.blankAsNull()?.lowercase()?.takeIf { it == "preferred" || it == "required" }
        listen_port = bean.listenPort?.takeIf { it > 0 }
        exit_node = bean.exitNode.blankAsNull()
        mtu = bean.mtu?.takeIf { it > 0 }
        system = bean.systemInterface?.takeIf { it }
        udp_timeout = bean.udpTimeout.blankAsNull()
    }
}

fun NetBirdBean.toUri(): String {
    val builder = linkBuilder()
    if (!setupKey.isNullOrBlank()) {
        builder.username(setupKey)
    }
    val mUrl = managementURL?.takeIf { it.isNotBlank() }
    if (!mUrl.isNullOrBlank()) {
        val cleaned = mUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
        val hostOnly = if (cleaned.contains("/")) cleaned.substringBefore("/") else cleaned
        val host = if (hostOnly.contains(":")) hostOnly.substringBefore(":") else hostOnly
        val port = if (hostOnly.contains(":")) hostOnly.substringAfter(":").toIntOrNull() ?: 443 else 443
        builder.host(host)
        builder.port(port)
    } else {
        builder.host("api.netbird.io")
        builder.port(443)
    }

    if (!mUrl.isNullOrBlank()) builder.addQueryParameter("management_url", mUrl)
    if (!hostname.isNullOrBlank()) builder.addQueryParameter("hostname", hostname)
    if (!extraDNSLabels.isNullOrBlank()) builder.addQueryParameter("extra_dns_labels", extraDNSLabels.replace("\n", ","))
    if (!preSharedKey.isNullOrBlank()) builder.addQueryParameter("pre_shared_key", preSharedKey)
    if (!postQuantum.isNullOrBlank()) builder.addQueryParameter("post_quantum", postQuantum)
    if ((listenPort ?: 0) > 0) builder.addQueryParameter("listen_port", listenPort.toString())
    if (!exitNode.isNullOrBlank()) builder.addQueryParameter("exit_node", exitNode)
    if ((mtu ?: 0) > 0) builder.addQueryParameter("mtu", mtu.toString())
    if (systemInterface == true) builder.addQueryParameter("system", "true")
    if (!udpTimeout.isNullOrBlank()) builder.addQueryParameter("udp_timeout", udpTimeout)
    if (!stateDirectory.isNullOrBlank()) builder.addQueryParameter("state_directory", stateDirectory)
    if (acceptDefaultResolvers == true) builder.addQueryParameter("accept_default_resolvers", "true")
    if (acceptSearchDomain == true) builder.addQueryParameter("accept_search_domain", "true")

    if (!name.isNullOrBlank()) builder.encodedFragment(name.urlSafe())
    return builder.toLink("netbird", appendDefaultPort = false)
}

fun parseNetBird(url: String): NetBirdBean {
    val link = url.replace("netbird://", "https://").toHttpUrlOrNull()
        ?: error("Invalid NetBird URL: $url")

    return NetBirdBean().apply {
        initializeDefaultValues()
        if (link.username.isNotEmpty()) {
            setupKey = link.username
        }
        val hostPort = if (link.port != 443 && link.port > 0) "${link.host}:${link.port}" else link.host
        if (link.host != "api.netbird.io" || link.port != 443) {
            managementURL = "https://$hostPort"
        }

        if (!link.fragment.isNullOrEmpty()) {
            name = link.fragment!!
        }

        (link.queryParameter("setup_key") ?: link.queryParameter("setupKey"))?.let { setupKey = it }
        (link.queryParameter("management_url") ?: link.queryParameter("managementURL"))?.let { managementURL = it }
        link.queryParameter("hostname")?.let { hostname = it }
        (link.queryParameter("extra_dns_labels") ?: link.queryParameter("extraDNSLabels"))?.let {
            extraDNSLabels = it.replace(",", "\n")
        }
        (link.queryParameter("pre_shared_key") ?: link.queryParameter("psk"))?.let { preSharedKey = it }
        (link.queryParameter("post_quantum") ?: link.queryParameter("postQuantum"))?.let { postQuantum = it }
        (link.queryParameter("listen_port") ?: link.queryParameter("port"))?.toIntOrNull()?.let { listenPort = it }
        (link.queryParameter("exit_node") ?: link.queryParameter("exitNode"))?.let { exitNode = it }
        link.queryParameter("mtu")?.toIntOrNull()?.let { mtu = it }
        link.queryParameter("system")?.let { systemInterface = it == "true" || it == "1" }
        (link.queryParameter("udp_timeout") ?: link.queryParameter("udpTimeout"))?.let { udpTimeout = it }
        (link.queryParameter("state_directory") ?: link.queryParameter("state_dir"))?.let { stateDirectory = it }
        link.queryParameter("accept_default_resolvers")?.let { acceptDefaultResolvers = it == "true" || it == "1" }
        link.queryParameter("accept_search_domain")?.let { acceptSearchDomain = it == "true" || it == "1" }
    }
}

fun parseNetBirdEndpoint(map: Map<String, Any?>): NetBirdBean = NetBirdBean().apply {
    name = map["tag"]?.toString().orEmpty()
    stateDirectory = map["state_directory"]?.toString().orEmpty()
    managementURL = map["management_url"]?.toString().orEmpty()
    setupKey = map["setup_key"]?.toString().orEmpty()
    hostname = map["hostname"]?.toString().orEmpty()
    extraDNSLabels = anyToStringList(map["extra_dns_labels"]).joinToString("\n")
    preSharedKey = map["pre_shared_key"]?.toString().orEmpty()
    postQuantum = map["post_quantum"]?.toString().orEmpty()
    listenPort = map["listen_port"]?.toString()?.toIntOrNull() ?: 0
    exitNode = map["exit_node"]?.toString().orEmpty()
    mtu = map["mtu"]?.toString()?.toIntOrNull() ?: 0
    systemInterface = map["system"]?.toString().toBoolean()
    udpTimeout = map["udp_timeout"]?.toString().orEmpty()
    initializeDefaultValues()
}
