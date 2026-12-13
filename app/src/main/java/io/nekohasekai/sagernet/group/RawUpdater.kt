package io.nekohasekai.sagernet.group

import android.annotation.SuppressLint
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SubscriptionFilterMode
import io.nekohasekai.sagernet.database.*
import io.nekohasekai.sagernet.fmt.AbstractBean
import io.nekohasekai.sagernet.fmt.http.HttpBean
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.parseHysteria1Json
import io.nekohasekai.sagernet.fmt.ikev2.parseIKEv2Endpoint
import io.nekohasekai.sagernet.fmt.juicity.JuicityBean
import io.nekohasekai.sagernet.fmt.masque.parseMASQUEEndpoint
import io.nekohasekai.sagernet.fmt.shadowquic.ShadowQUICBean
import io.nekohasekai.sagernet.fmt.shadowsocks.ShadowsocksBean
import io.nekohasekai.sagernet.fmt.shadowsocks.parseShadowsocks
import io.nekohasekai.sagernet.fmt.shadowsocksr.ShadowsocksRBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.parseShadowsocksR
import io.nekohasekai.sagernet.fmt.snell.parseClashSnell
import io.nekohasekai.sagernet.fmt.socks.SOCKSBean
import io.nekohasekai.sagernet.fmt.tailscale.parseTailcatOutbound
import io.nekohasekai.sagernet.fmt.tailscale.parseTailscaleEndpoint
import io.nekohasekai.sagernet.fmt.tor.parseTorOutbound
import io.nekohasekai.sagernet.fmt.trojan.TrojanBean
import io.nekohasekai.sagernet.fmt.openconnect.looksLikeOpenConnectConfig
import io.nekohasekai.sagernet.fmt.openconnect.parseOpenConnectConfig
import io.nekohasekai.sagernet.fmt.openconnect.parseOpenConnectEndpoint
import io.nekohasekai.sagernet.fmt.openvpn.looksLikeOpenVPNConfig
import io.nekohasekai.sagernet.fmt.openvpn.parseOpenVPNConfig
import io.nekohasekai.sagernet.fmt.openvpn.parseOpenVPNEndpoint
import io.nekohasekai.sagernet.fmt.trojan_go.parseTrojanGo
import io.nekohasekai.sagernet.fmt.tuic.TuicBean
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import io.nekohasekai.sagernet.fmt.v2ray.isTLS
import io.nekohasekai.sagernet.fmt.v2ray.setTLS
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.ktx.*
import libcore.Libcore
import moe.matsuri.nb4a.Protocols
import moe.matsuri.nb4a.proxy.anytls.AnyTLSBean
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSBean
import moe.matsuri.nb4a.utils.Util
import org.ini4j.Ini
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.TypeDescription
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.YAMLException
import java.io.StringReader
import androidx.core.net.toUri

@Suppress("EXPERIMENTAL_API_USAGE")
object RawUpdater : GroupUpdater() {

    @SuppressLint("Recycle")
    override suspend fun doUpdate(
        proxyGroup: ProxyGroup,
        subscription: SubscriptionBean,
        userInterface: GroupManager.Interface?,
        byUser: Boolean
    ) {

        val link = subscription.link
        var proxies: List<AbstractBean>
        if (link.startsWith("content://")) {
            val contentText = app.contentResolver.openInputStream(link.toUri())
                ?.bufferedReader()
                ?.readText()

            proxies = contentText?.let { parseRaw(contentText) }
                ?: error(app.getString(R.string.no_proxies_found_in_subscription))
        } else {

            val response = Libcore.newHttpClient().apply {
                trySocks5(DataStore.mixedPort)
                tryH3Direct()
                when (DataStore.appTLSVersion) {
                    "1.3" -> restrictedTLS()
                }
            }.newRequest().apply {
                if (DataStore.allowInsecureOnRequest) {
                    allowInsecure()
                }
                setURL(subscription.link)
                setUserAgent(subscription.customUserAgent.takeIf { it.isNotBlank() } ?: USER_AGENT)
            }.execute()
            proxies = parseRaw(Util.getStringBox(response.contentString))
                ?: error(app.getString(R.string.no_proxies_found))

            subscription.subscriptionUserinfo =
                Util.getStringBox(response.getHeader("Subscription-Userinfo"))

            // 修改默认名字
            if (proxyGroup.name?.startsWith("Subscription #") == true) {
                var remoteName = Util.getStringBox(response.getHeader("content-disposition"))
                if (remoteName.isNotBlank()) {
                    remoteName = Util.decodeFilename(remoteName)
                    if (remoteName.isNotBlank()) {
                        proxyGroup.name = remoteName
                    }
                }
            }
        }

        val proxiesMap = LinkedHashMap<String, AbstractBean>()
        for (proxy in proxies) {
            var index = 0
            var name = proxy.displayName()
            while (proxiesMap.containsKey(name)) {
                println("Exists name: $name")
                index++
                name = name.replace(" (${index - 1})", "")
                name = "$name ($index)"
                proxy.name = name
            }
            proxiesMap[proxy.displayName()] = proxy
        }
        proxies = proxiesMap.values.toList()

        if (subscription.forceResolve) forceResolve(proxies, proxyGroup.id)

        val filterMode = subscription.filterMode ?: SubscriptionFilterMode.DISABLED
        val filterRegex = subscription.filterRegex ?: ""
        if (filterMode != SubscriptionFilterMode.DISABLED && filterRegex.isNotBlank()) {
            val regex = filterRegex.toRegex()
            proxies = when (filterMode) {
                SubscriptionFilterMode.INCLUDE -> proxies.filter { regex.containsMatchIn(it.displayName()) }
                SubscriptionFilterMode.EXCLUDE -> proxies.filterNot { regex.containsMatchIn(it.displayName()) }
                else -> proxies
            }
            Logs.d("After filter (mode=$filterMode): ${proxies.size}")
        }

        val exists = SagerDatabase.proxyDao.getByGroup(proxyGroup.id)
        val duplicate = ArrayList<String>()
        if (subscription.deduplication) {
            Logs.d("Before deduplication: ${proxies.size}")
            val uniqueProxies = LinkedHashSet<Protocols.Deduplication>()
            val uniqueNames = HashMap<Protocols.Deduplication, String>()
            for (_proxy in proxies) {
                val proxy = Protocols.Deduplication(_proxy, _proxy.javaClass.toString())
                if (!uniqueProxies.add(proxy)) {
                    val index = uniqueProxies.indexOf(proxy)
                    if (uniqueNames.containsKey(proxy)) {
                        val name = uniqueNames[proxy]!!.replace(" ($index)", "")
                        if (name.isNotBlank()) {
                            duplicate.add("$name ($index)")
                            uniqueNames[proxy] = ""
                        }
                    }
                    duplicate.add(_proxy.displayName() + " ($index)")
                } else {
                    uniqueNames[proxy] = _proxy.displayName()
                }
            }
            uniqueProxies.retainAll(uniqueNames.keys)
            proxies = uniqueProxies.toList().map { it.bean }
        }

        Logs.d("New profiles: ${proxies.size}")

        val nameMap = proxies.associateBy { bean ->
            bean.displayName()
        }

        Logs.d("Unique profiles: ${nameMap.size}")

        val toDelete = ArrayList<ProxyEntity>()
        val toReplace = exists.mapNotNull { entity ->
            val name = entity.displayName()
            if (nameMap.contains(name)) name to entity else let {
                toDelete.add(entity)
                null
            }
        }.toMap()

        Logs.d("toDelete profiles: ${toDelete.size}")
        Logs.d("toReplace profiles: ${toReplace.size}")

        val toUpdate = ArrayList<ProxyEntity>()
        val added = mutableListOf<String>()
        val updated = mutableMapOf<String, String>()
        val deleted = toDelete.map { it.displayName() }

        var userOrder = 1L
        var changed = toDelete.size
        for ((name, bean) in nameMap.entries) {
            if (toReplace.contains(name)) {
                val entity = toReplace[name]!!
                val existsBean = entity.requireBean()
                // 更新订阅，保留自定义覆写设置
                bean.customOutboundJson = existsBean.customOutboundJson
                bean.customConfigJson = existsBean.customConfigJson
                when {
                    existsBean != bean -> {
                        changed++
                        entity.putBean(bean)
                        toUpdate.add(entity)
                        updated[entity.displayName()] = name

                        Logs.d("Updated profile: $name")
                    }

                    entity.userOrder != userOrder -> {
                        entity.putBean(bean)
                        toUpdate.add(entity)
                        entity.userOrder = userOrder

                        Logs.d("Reordered profile: $name")
                    }

                    else -> {
                        Logs.d("Ignored profile: $name")
                    }
                }
            } else {
                changed++
                SagerDatabase.proxyDao.addProxy(
                    ProxyEntity(
                        groupId = proxyGroup.id, userOrder = userOrder
                    ).apply {
                        putBean(bean)
                    })
                added.add(name)
                Logs.d("Inserted profile: $name")
            }
            userOrder++
        }

        SagerDatabase.proxyDao.updateProxy(toUpdate).also {
            Logs.d("Updated profiles: $it")
        }

        SagerDatabase.proxyDao.deleteProxy(toDelete).also {
            Logs.d("Deleted profiles: $it")
        }

        val existCount = SagerDatabase.proxyDao.countByGroup(proxyGroup.id).toInt()

        if (existCount != proxies.size) {
            Logs.e("Exist profiles: $existCount, new profiles: ${proxies.size}")
        }

        subscription.lastUpdated = (System.currentTimeMillis() / 1000).toInt()
        SagerDatabase.groupDao.updateGroup(proxyGroup)
        finishUpdate(proxyGroup)

        userInterface?.onUpdateSuccess(
            proxyGroup, changed, added, updated, deleted, duplicate, byUser
        )
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun parseRaw(text: String, fileName: String = ""): List<AbstractBean>? {

        val proxies = mutableListOf<AbstractBean>()

        if (text.contains("proxies:")) {

            // clash & meta

            try {

                val yaml = (Yaml(SafeConstructor(LoaderOptions())).load(text) as? Map<String, Any?>) ?: error(
                    try { app.getString(R.string.no_proxies_found_in_file) } catch (_: Throwable) { "No proxies found in file" }
                )

                val globalClientFingerprint = yaml["global-client-fingerprint"]?.toString() ?: ""

                val proxyList = yaml["proxies"] as? (List<Map<String, Any?>>) ?: error(
                    try { app.getString(R.string.no_proxies_found_in_file) } catch (_: Throwable) { "No proxies found in file" }
                )

                for (proxy in proxyList) {
                    val proxyType = proxy["type"]?.toString()?.lowercase() ?: continue

                    when (proxyType) {
                        "socks5" -> {
                            proxies.add(SOCKSBean().apply {
                                serverAddress = proxy["server"]?.toString() ?: return@apply
                                serverPort = proxy["port"]?.toString()?.toIntOrNull() ?: return@apply
                                username = proxy["username"]?.toString()
                                password = proxy["password"]?.toString()
                                name = proxy["name"]?.toString()
                            })
                        }

                        "http" -> {
                            proxies.add(HttpBean().apply {
                                serverAddress = proxy["server"]?.toString() ?: return@apply
                                serverPort = proxy["port"]?.toString()?.toIntOrNull() ?: return@apply
                                username = proxy["username"]?.toString()
                                password = proxy["password"]?.toString()
                                setTLS(proxy["tls"]?.toString() == "true")
                                sni = proxy["sni"]?.toString()
                                name = proxy["name"]?.toString()
                                allowInsecure = proxy["skip-cert-verify"]?.toString() == "true"
                            })
                        }

                        "ss" -> {
                            val ssPlugin = mutableListOf<String>()
                            if (proxy.contains("plugin")) {
                                val opts = proxy["plugin-opts"] as? Map<String, Any?>
                                if (opts != null) {
                                    when (proxy["plugin"]?.toString()?.lowercase()) {
                                        "obfs" -> {
                                            ssPlugin.apply {
                                                add("obfs-local")
                                                add("obfs=" + (opts["mode"]?.toString() ?: ""))
                                                add("obfs-host=" + (opts["host"]?.toString() ?: ""))
                                            }
                                        }

                                        "v2ray-plugin" -> {
                                            ssPlugin.apply {
                                                add("v2ray-plugin")
                                                add("mode=" + (opts["mode"]?.toString() ?: ""))
                                                if (opts["tls"]?.toString() == "true") add("tls")
                                                add("host=" + (opts["host"]?.toString() ?: ""))
                                                add("path=" + (opts["path"]?.toString() ?: ""))
                                                if (opts["mux"]?.toString() == "true") add("mux=8")
                                            }
                                        }

                                        "shadow-tls", "shadowtls" -> {
                                            ssPlugin.apply {
                                                add("shadow-tls")
                                                val host = opts["host"]?.toString() ?: opts["sni"]?.toString()
                                                if (!host.isNullOrBlank()) add("host=$host")
                                                val pass = opts["password"]?.toString()
                                                if (!pass.isNullOrBlank()) add("password=$pass")
                                                val ver = opts["version"]?.toString()
                                                if (!ver.isNullOrBlank()) add("version=$ver")
                                                val fp = opts["client-fingerprint"]?.toString()
                                                    ?: opts["fingerprint"]?.toString()
                                                    ?: if (globalClientFingerprint.isNotBlank()) globalClientFingerprint else null
                                                if (!fp.isNullOrBlank()) add("fingerprint=$fp")
                                            }
                                        }
                                    }
                                }
                            }
                            proxies.add(ShadowsocksBean().apply {
                                serverAddress = proxy["server"]?.toString() ?: return@apply
                                serverPort = proxy["port"]?.toString()?.toIntOrNull() ?: return@apply
                                password = proxy["password"]?.toString()
                                method = clashCipher(proxy["cipher"]?.toString() ?: "aes-256-gcm")
                                plugin = ssPlugin.joinToString(";")
                                name = proxy["name"]?.toString()
                                val uot = proxy["udp-over-tcp"] ?: proxy["uot"]
                                if (uot != null) {
                                    sUoT = uot.toString() == "true" || uot.toString() == "1"
                                } else if (proxy["plugin"]?.toString()?.lowercase() in listOf("shadow-tls", "shadowtls")) {
                                    sUoT = true
                                }
                                val uotVer = proxy["uot-version"] ?: proxy["uot_version"]
                                if (uotVer != null) {
                                    sUoTVersion = uotVer.toString().toIntOrNull() ?: 2
                                }
                            })
                        }

                        "ssr", "shadowsocksr" -> {
                            proxies.add(ShadowsocksRBean().apply {
                                initializeDefaultValues()
                                for (opt in proxy) {
                                    if (opt.value == null) continue
                                    when (opt.key.replace("_", "-")) {
                                        "name" -> name = opt.value.toString()
                                        "server" -> serverAddress = opt.value.toString()
                                        "port" -> serverPort = opt.value.toString().toIntOrNull() ?: 8388
                                        "cipher", "method" -> method = clashCipher(opt.value.toString())
                                        "password" -> password = opt.value.toString()
                                        "obfs" -> obfs = opt.value.toString()
                                        "protocol" -> protocol = opt.value.toString()
                                        "obfs-param", "obfsparam" -> obfsParam = opt.value.toString()
                                        "protocol-param", "protoparam" -> protocolParam = opt.value.toString()
                                    }
                                }
                            })
                        }

                        "vmess", "vless", "trojan" -> {
                            val bean = when (proxy["type"] as String) {
                                "vmess" -> VMessBean()
                                "vless" -> VMessBean().apply {
                                    alterId = -1 // make it VLESS
                                    packetEncoding = 2 // clash meta default XUDP
                                }

                                "trojan" -> TrojanBean().apply {
                                    security = "tls"
                                }

                                else -> error("impossible")
                            }

                            bean.serverAddress = proxy["server"]?.toString() ?: continue
                            bean.serverPort = proxy["port"]?.toString()?.toIntOrNull() ?: continue

                            for (opt in proxy) {
                                when (opt.key) {
                                    "name" -> bean.name = opt.value?.toString()
                                    "password" -> if (bean is TrojanBean) bean.password =
                                        opt.value?.toString()

                                    "uuid" -> if (bean is VMessBean) bean.uuid =
                                        opt.value?.toString()

                                    "alterId" -> if (bean is VMessBean && !bean.isVLESS) bean.alterId =
                                        opt.value?.toString()?.toIntOrNull()

                                    "cipher" -> if (bean is VMessBean && !bean.isVLESS) bean.encryption =
                                        (opt.value as? String)

                                    "global-padding", "global_padding" -> if (bean is VMessBean && !bean.isVLESS) {
                                        bean.globalPadding = opt.value == true || opt.value.toString() == "1" || opt.value.toString() == "true"
                                    }

                                    "authenticated-length", "authenticated_length" -> if (bean is VMessBean && !bean.isVLESS) {
                                        bean.authenticatedLength = opt.value == true || opt.value.toString() == "1" || opt.value.toString() == "true"
                                    }

                                    "client-certificate", "client_certificate" -> {
                                        bean.clientCertificate = when (val v = opt.value) {
                                            is List<*> -> v.joinToString("\n")
                                            else -> v.toString()
                                        }
                                    }

                                    "client-key", "client_key" -> {
                                        bean.clientKey = when (val v = opt.value) {
                                            is List<*> -> v.joinToString("\n")
                                            else -> v.toString()
                                        }
                                    }

                                    "flow" -> if (bean is VMessBean && bean.isVLESS) {
                                        (opt.value as? String)?.let {
                                            if (it.contains("xtls-rprx-vision")) {
                                                bean.encryption = "xtls-rprx-vision"
                                            }
                                        }
                                    }

                                    "encryption" -> if (bean is VMessBean && bean.isVLESS) {
                                        bean.vlessEncryption = opt.value?.toString() ?: ""
                                    }

                                    "packet-encoding" -> if (bean is VMessBean) {
                                        bean.packetEncoding = when ((opt.value as? String)) {
                                            "packetaddr" -> 1
                                            "xudp" -> 2
                                            else -> 0
                                        }
                                    }

                                    "tls" -> {
                                        if (opt.value is Boolean) {
                                            if (bean is VMessBean) {
                                                bean.security =
                                                    if (opt.value as Boolean) "tls" else ""
                                            }
                                        } else if (opt.value is Map<*, *>) {
                                            bean.security = "tls"
                                            val tlsMap = opt.value as Map<*, *>
                                            (tlsMap["server_name"] ?: tlsMap["sni"])?.let { bean.sni = it.toString() }
                                            (tlsMap["insecure"] ?: tlsMap["skip-cert-verify"])?.let {
                                                bean.allowInsecure = it == true || it.toString() == "true"
                                            }
                                            (tlsMap["alpn"])?.let { alpnVal ->
                                                bean.alpn = when (alpnVal) {
                                                    is List<*> -> alpnVal.joinToString("\n")
                                                    else -> alpnVal.toString()
                                                }
                                            }
                                            (tlsMap["certificate"])?.let {
                                                bean.certificates = when (it) {
                                                    is List<*> -> it.joinToString("\n")
                                                    else -> it.toString()
                                                }
                                            }
                                            (tlsMap["client_certificate"] ?: tlsMap["client-certificate"])?.let {
                                                bean.clientCertificate = when (it) {
                                                    is List<*> -> it.joinToString("\n")
                                                    else -> it.toString()
                                                }
                                            }
                                            (tlsMap["client_key"] ?: tlsMap["client-key"])?.let {
                                                bean.clientKey = when (it) {
                                                    is List<*> -> it.joinToString("\n")
                                                    else -> it.toString()
                                                }
                                            }
                                        }
                                    }

                                    "servername", "sni" -> bean.sni = opt.value?.toString()

                                    "alpn" -> bean.alpn =
                                        (opt.value as? List<Any>)?.joinToString("\n")

                                    "skip-cert-verify" -> bean.allowInsecure =
                                        opt.value as? Boolean == true

                                    "client-fingerprint", "fingerprint" -> bean.utlsFingerprint =
                                        opt.value?.toString() ?: ""

                                    "reality-opts" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (realityOpt in it) {
                                            bean.security = "tls"

                                            when (realityOpt.key) {
                                                "public-key" -> bean.realityPubKey =
                                                    realityOpt.value?.toString()

                                                "short-id" -> bean.realityShortId =
                                                    realityOpt.value?.toString()
                                            }
                                        }
                                    }

                                    "network" -> {
                                        when (opt.value) {
                                            "h2", "http" -> bean.type = "http"
                                            "ws", "grpc", "kcp" -> bean.type = opt.value as String
                                            "xhttp" -> if (bean.isVLESS) bean.type = "xhttp"
                                        }
                                    }

                                    "ws-opts" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (wsOpt in it) {
                                            when (wsOpt.key) {
                                                "headers" -> (wsOpt.value as? Map<Any, Any?>)?.forEach { (key, value) ->
                                                    when (key.toString().lowercase()) {
                                                        "host" -> {
                                                            bean.host = value?.toString()
                                                        }
                                                        else -> {
                                                            val cur = bean.customHeaders ?: ""
                                                            bean.customHeaders = if (cur.isEmpty()) "$key: $value" else "$cur\n$key: $value"
                                                        }
                                                    }
                                                }

                                                "path" -> {
                                                    bean.path = wsOpt.value?.toString()
                                                }

                                                "max-early-data" -> {
                                                    bean.wsMaxEarlyData =
                                                        wsOpt.value?.toString()?.toIntOrNull()
                                                }

                                                "early-data-header-name" -> {
                                                    bean.earlyDataHeaderName =
                                                        wsOpt.value?.toString()
                                                }

                                                "v2ray-http-upgrade" -> {
                                                    if (wsOpt.value as? Boolean == true) {
                                                        bean.type = "httpupgrade"
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    "h2-opts" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (h2Opt in it) {
                                            when (h2Opt.key) {
                                                "host" -> bean.host =
                                                    (h2Opt.value as? List<Any>)?.joinToString("\n")

                                                "path" -> bean.path = h2Opt.value?.toString()
                                            }
                                        }
                                    }

                                    "http-opts" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (httpOpt in it) {
                                            when (httpOpt.key) {
                                                "path" -> bean.path =
                                                    (httpOpt.value as? List<Any>)?.joinToString("\n")

                                                "headers" -> {
                                                    (httpOpt.value as? Map<Any, List<Any>>)?.forEach { (key, value) ->
                                                        when (key.toString().lowercase()) {
                                                            "host" -> {
                                                                bean.host = value.joinToString("\n")
                                                            }
                                                            else -> {
                                                                val vStr = value.joinToString(",")
                                                                val cur = bean.customHeaders ?: ""
                                                                bean.customHeaders = if (cur.isEmpty()) "$key: $vStr" else "$cur\n$key: $vStr"
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    "grpc-opts" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (grpcOpt in it) {
                                            when (grpcOpt.key) {
                                                "grpc-service-name" -> bean.path =
                                                    grpcOpt.value?.toString()
                                            }
                                        }
                                    }

                                    "kcp-opts" -> (opt.value as? Map<String, Any?>)?.also { kcpOpts ->
                                        kcpOpts["header-type"]?.toString()?.let {
                                            bean.headerType = it
                                        }
                                        kcpOpts["seed"]?.toString()?.let {
                                            bean.mKcpSeed = it
                                        }
                                        kcpOpts["mtu"]?.toString()?.toIntOrNull()?.let {
                                            bean.kcpMtu = it
                                        }
                                        kcpOpts["tti"]?.toString()?.toIntOrNull()?.let {
                                            bean.kcpTti = it
                                        }
                                        (kcpOpts["cwnd-multiplier"] ?: kcpOpts["cwnd"])?.toString()?.toIntOrNull()?.let {
                                            bean.kcpCwndMultiplier = it
                                        }
                                    }

                                    "xhttp-opts" -> if (bean.isVLESS) {
                                        (opt.value as? Map<String, Any?>)?.also { xhttpOpts ->
                                            xhttpOpts["host"]?.toString()?.let {
                                                bean.host = it
                                            }
                                            xhttpOpts["path"]?.toString()?.let {
                                                bean.path = it
                                            }
                                            xhttpOpts["mode"]?.toString()?.let {
                                                bean.xhttpMode = when (it) {
                                                    "auto", "packet-up", "stream-up", "stream-one" -> it
                                                    "" -> "auto"
                                                    else -> bean.xhttpMode
                                                }
                                            }

                                            val extra = JSONObject()
                                            xhttpOpts["no-grpc-header"]?.let {
                                                extra.put("no_grpc_header", it)
                                            }
                                            xhttpOpts["x-padding-bytes"]?.toString()?.let {
                                                extra.put("x_padding_bytes", it)
                                            }
                                            xhttpOpts["sc-max-each-post-bytes"]?.toString()?.let {
                                                extra.put("sc_max_each_post_bytes", it)
                                            }
                                            xhttpOpts["sc-min-posts-interval-ms"]?.toString()?.let {
                                                extra.put("sc_min_posts_interval_ms", it)
                                            }
                                            xhttpOpts["x-padding-obfs-mode"]?.let {
                                                extra.put("x_padding_obfs_mode", it)
                                            }
                                            xhttpOpts["x-padding-key"]?.toString()?.let {
                                                extra.put("x_padding_key", it)
                                            }
                                            xhttpOpts["x-padding-header"]?.toString()?.let {
                                                extra.put("x_padding_header", it)
                                            }
                                            xhttpOpts["x-padding-placement"]?.toString()?.let {
                                                extra.put("x_padding_placement", it)
                                            }
                                            xhttpOpts["x-padding-method"]?.toString()?.let {
                                                extra.put("x_padding_method", it)
                                            }
                                            xhttpOpts["uplink-http-method"]?.toString()?.let {
                                                extra.put("uplink_http_method", it)
                                            }
                                            xhttpOpts["session-placement"]?.toString()?.let {
                                                extra.put("session_placement", it)
                                            }
                                            xhttpOpts["session-key"]?.toString()?.let {
                                                extra.put("session_key", it)
                                            }
                                            xhttpOpts["seq-placement"]?.toString()?.let {
                                                extra.put("seq_placement", it)
                                            }
                                            xhttpOpts["seq-key"]?.toString()?.let {
                                                extra.put("seq_key", it)
                                            }
                                            xhttpOpts["uplink-data-placement"]?.toString()?.let {
                                                extra.put("uplink_data_placement", it)
                                            }
                                            xhttpOpts["uplink-data-key"]?.toString()?.let {
                                                extra.put("uplink_data_key", it)
                                            }
                                            xhttpOpts["uplink-chunk-size"]?.toString()?.let {
                                                extra.put("uplink_chunk_size", it)
                                            }
                                            (xhttpOpts["reuse-settings"] as? Map<*, *>)?.let { reuseSettings ->
                                                val xmux = JSONObject()
                                                reuseSettings["max-connections"]?.toString()?.let {
                                                    xmux.put("max_connections", it)
                                                }
                                                reuseSettings["max-concurrency"]?.toString()?.let {
                                                    xmux.put("max_concurrency", it)
                                                }
                                                reuseSettings["c-max-reuse-times"]?.toString()?.let {
                                                    xmux.put("c_max_reuse_times", it)
                                                }
                                                reuseSettings["h-max-request-times"]?.toString()?.let {
                                                    xmux.put("h_max_request_times", it)
                                                }
                                                reuseSettings["h-max-reusable-secs"]?.toString()?.let {
                                                    xmux.put("h_max_reusable_secs", it)
                                                }
                                                reuseSettings["h-keep-alive-period"]?.toString()?.let {
                                                    xmux.put("h_keep_alive_period", it)
                                                }
                                                if (xmux.length() > 0) {
                                                    extra.put("xmux", xmux)
                                                }
                                            }
                                            if (extra.length() > 0) {
                                                bean.xhttpExtra = extra.toString(2)
                                            }
                                        }
                                    }

                                    "smux" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (smuxOpt in it) {
                                            when (smuxOpt.key) {
                                                "enabled" -> bean.enableMux =
                                                    smuxOpt.value.toString() == "true"

                                                "max-streams" -> bean.muxConcurrency =
                                                    smuxOpt.value.toString().toInt()

                                                "padding" -> bean.muxPadding =
                                                    smuxOpt.value.toString() == "true"
                                            }
                                        }
                                    }

                                    "ech-opts" -> (opt.value as? Map<String, Any?>)?.also {
                                        for (echOpt in it) {
                                            when (echOpt.key) {
                                                "enable" -> bean.enableECH =
                                                    echOpt.value.toString() == "true"

                                                "config" -> bean.echConfig =
                                                    echOpt.value?.toString()
                                            }
                                        }
                                    }
                                }
                            }
                            proxies.add(bean)
                        }

                        "anytls" -> {
                            val bean = AnyTLSBean()
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value as String
                                    "port" -> bean.serverPort = opt.value.toString().toInt()
                                    "password" -> bean.password = opt.value.toString()
                                    "client-fingerprint" -> bean.utlsFingerprint =
                                        opt.value as String

                                    "sni" -> bean.sni = opt.value.toString()
                                    "skip-cert-verify" -> bean.allowInsecure =
                                        opt.value.toString() == "true"

                                    "alpn" -> {
                                        val alpn = (opt.value as? (List<String>))
                                        bean.alpn = alpn?.joinToString("\n")
                                    }
                                    "reality-pub-key", "public-key" -> bean.realityPubKey =
                                        opt.value.toString()
                                    "reality-short-id", "short-id" -> bean.realityShortId =
                                        opt.value.toString()
                                }
                            }
                            proxies.add(bean)
                        }

                        "hysteria" -> {
                            val bean = HysteriaBean()
                            bean.protocolVersion = 1
                            bean.protocol = HysteriaBean.PROTOCOL_UDP
                            var hopPorts = ""
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value as String
                                    "port" -> bean.serverPorts = opt.value.toString()
                                    "ports" -> hopPorts = opt.value.toString()

                                    "obfs", "obfs-password", "obfs-param" -> bean.obfuscation = opt.value.toString()

                                    "auth-str", "auth", "password" -> {
                                        bean.authPayloadType = HysteriaBean.TYPE_STRING
                                        bean.authPayload = opt.value.toString()
                                    }

                                    "sni", "server-name", "peer" -> bean.sni = opt.value.toString()

                                    "skip-cert-verify" -> bean.allowInsecure =
                                        opt.value.toString() == "true"

                                    "up", "up-mbps" -> bean.uploadMbps =
                                        opt.value.toString().substringBefore(" ").toIntOrNull()
                                            ?: 100

                                    "down", "down-mbps" -> bean.downloadMbps =
                                        opt.value.toString().substringBefore(" ").toIntOrNull()
                                            ?: 100

                                    "recv-window-conn" -> {
                                        val v = opt.value.toString().toIntOrNull() ?: 0
                                        bean.connectionReceiveWindow = v
                                    }

                                    "recv-window" -> {
                                        val v = opt.value.toString().toIntOrNull() ?: 0
                                        bean.streamReceiveWindow = v
                                    }

                                    "hop-interval" -> bean.hopInterval =
                                        opt.value.toString().toIntOrNull() ?: 10

                                    "ca", "ca-str" -> bean.caText = opt.value.toString()

                                    "disable-mtu-discovery" -> bean.disableMtuDiscovery =
                                        opt.value.toString() == "true" || opt.value.toString() == "1"

                                    "alpn" -> {
                                        val alpn = (opt.value as? (List<String>))
                                        bean.alpn = alpn?.joinToString("\n") ?: "h3"
                                    }
                                }
                            }
                            if (hopPorts.isNotBlank()) {
                                bean.serverPorts = hopPorts
                            }
                            proxies.add(bean)
                        }

                        "hysteria2" -> {
                            val bean = HysteriaBean()
                            bean.protocolVersion = 2
                            var hopPorts = ""
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value as String
                                    "port" -> bean.serverPorts = opt.value.toString()
                                    "ports" -> hopPorts = opt.value.toString()

                                    "obfs-password" -> bean.obfuscation = opt.value.toString()

                                    "password" -> bean.authPayload = opt.value.toString()

                                    "sni" -> bean.sni = opt.value.toString()

                                    "skip-cert-verify" -> bean.allowInsecure =
                                        opt.value.toString() == "true"

                                    "up" -> bean.uploadMbps =
                                        opt.value.toString().substringBefore(" ").toIntOrNull() ?: 0

                                    "down" -> bean.downloadMbps =
                                        opt.value.toString().substringBefore(" ").toIntOrNull() ?: 0

                                    "hop-interval", "hop_interval" -> bean.hopInterval =
                                        opt.value.toString().toIntOrNull()

                                    "hop-interval-max", "hop_interval_max" -> bean.hopIntervalMax =
                                        opt.value.toString().toIntOrNull()

                                    "pin-sha256", "pin_sha256", "pinsha256" -> bean.pinSHA256 =
                                        opt.value.toString()

                                    "bbr", "bbr-profile", "bbr_profile" -> bean.bbrProfile =
                                        opt.value.toString()

                                    "obfs", "obfs-type", "obfs_type" -> bean.obfsType =
                                        opt.value.toString()

                                    "disable-chrome-parrot", "disable_chrome_parrot" -> bean.disableChromeParrot =
                                        opt.value.toString() == "true" || opt.value.toString() == "1"

                                    "brutal-debug", "brutal_debug" -> bean.brutalDebug =
                                        opt.value.toString() == "true" || opt.value.toString() == "1"

                                    "alpn" -> {
                                        val alpn = (opt.value as? (List<String>))
                                        bean.alpn = alpn?.joinToString("\n") ?: opt.value.toString()
                                    }
                                }
                            }
                            if (hopPorts.isNotBlank()) {
                                bean.serverPorts = hopPorts
                            }
                            proxies.add(bean)
                        }

                        "tuic" -> {
                            val bean = TuicBean()
                            var ip = ""
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value.toString()
                                    "ip" -> ip = opt.value.toString()
                                    "port" -> bean.serverPort = opt.value.toString().toIntOrNull() ?: 443

                                    "token" -> {
                                        bean.token = opt.value.toString()
                                    }

                                    "uuid" -> bean.uuid = opt.value.toString()

                                    "password" -> bean.token = opt.value.toString()

                                    "skip-cert-verify" -> bean.allowInsecure =
                                        opt.value.toString() == "true"

                                    "disable-sni" -> bean.disableSNI =
                                        opt.value.toString() == "true"

                                    "reduce-rtt" -> bean.reduceRTT =
                                        opt.value.toString() == "true"

                                    "sni" -> bean.sni = opt.value.toString()

                                    "alpn" -> {
                                        val alpn = (opt.value as? (List<String>))
                                        bean.alpn = alpn?.joinToString("\n") ?: opt.value.toString()
                                    }

                                    "congestion-controller", "congestion-control" -> bean.congestionController =
                                        opt.value.toString()

                                    "udp-relay-mode" -> bean.udpRelayMode = opt.value.toString()

                                    "udp-over-stream", "udp_over_stream" -> bean.udpOverStream =
                                        opt.value.toString() == "true" || opt.value.toString() == "1"

                                    "heartbeat" -> bean.heartbeat =
                                        opt.value.toString().replace("s", "").toIntOrNull() ?: 10
                                }
                            }
                            if (ip.isNotBlank()) {
                                val origHost = bean.serverAddress
                                if (bean.sni.isNullOrBlank() && !origHost.isNullOrBlank() && !origHost.isIpAddress()) {
                                    bean.sni = origHost
                                }
                                bean.serverAddress = ip
                            }
                            proxies.add(bean)
                        }

                        "snell" -> {
                            val bean = parseClashSnell(proxy)
                            proxies.add(bean)
                        }

                        "tailscale" -> {
                            val bean = parseTailscaleEndpoint(proxy)
                            proxies.add(bean)
                        }

                        "tailcat" -> {
                            val bean = parseTailcatOutbound(proxy)
                            proxies.add(bean)
                        }

                        "tor" -> {
                            val bean = parseTorOutbound(proxy)
                            proxies.add(bean)
                        }

                        "wireguard" -> {
                            val bean = WireGuardBean()
                            val localAddrs = mutableListOf<String>()
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value.toString()
                                    "port" -> bean.serverPort = opt.value.toString().toIntOrNull() ?: 51820
                                    "ip" -> {
                                        when (val v = opt.value) {
                                            is List<*> -> localAddrs.addAll(v.mapNotNull { it?.toString() })
                                            else -> localAddrs.add(v.toString())
                                        }
                                    }
                                    "ipv6" -> localAddrs.add(opt.value.toString())
                                    "public-key", "publickey" -> bean.peerPublicKey = opt.value.toString()
                                    "private-key", "privatekey" -> bean.privateKey = opt.value.toString()
                                    "preshared-key", "pre-shared-key", "presharedkey" -> bean.peerPreSharedKey = opt.value.toString()
                                    "reserved" -> {
                                        bean.reserved = when (val v = opt.value) {
                                            is List<*> -> v.joinToString(",")
                                            else -> v.toString()
                                        }
                                    }
                                    "mtu" -> bean.mtu = opt.value.toString().toIntOrNull() ?: 1420
                                    "workers" -> bean.workers = opt.value.toString().toIntOrNull() ?: 0
                                    "keepalive", "persistent-keepalive", "persistent-keepalive-interval" -> {
                                        bean.persistentKeepalive = opt.value.toString().toIntOrNull() ?: 0
                                    }
                                    "system-interface", "system" -> {
                                        bean.systemInterface = opt.value.toString() == "true" || opt.value.toString() == "1"
                                    }
                                    "allowed-ips", "allowed_ips", "allowedips" -> {
                                        bean.allowedIps = when (val v = opt.value) {
                                            is List<*> -> v.mapNotNull { it?.toString() }.joinToString("\n")
                                            else -> v.toString().replace(",", "\n")
                                        }
                                    }
                                }
                            }
                            if (localAddrs.isNotEmpty()) {
                                bean.localAddress = localAddrs.joinToString("\n")
                            }
                            proxies.add(bean)
                        }

                        "juicity" -> {
                            val bean = JuicityBean()
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value.toString()
                                    "port" -> bean.serverPort = opt.value.toString().toIntOrNull() ?: 443
                                    "uuid" -> bean.uuid = opt.value.toString()
                                    "password" -> bean.password = opt.value.toString()
                                    "sni" -> bean.sni = opt.value.toString()
                                    "pinned-certchain-sha256" -> bean.pinnedCertchainSha256 = opt.value.toString()
                                    "skip-cert-verify" -> bean.allowInsecure = opt.value.toString() == "true" || opt.value.toString() == "1"
                                }
                            }
                            proxies.add(bean)
                        }

                        "shadowquic", "sq" -> {
                            val bean = ShadowQUICBean().apply { initializeDefaultValues() }
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server", "host", "address" -> bean.serverAddress = opt.value.toString()
                                    "port", "server-port" -> bean.serverPort = opt.value.toString().toIntOrNull() ?: 443
                                    "username", "user" -> bean.username = opt.value.toString()
                                    "password", "pass" -> bean.password = opt.value.toString()
                                    "sni", "server-name" -> bean.sni = opt.value.toString()
                                    "alpn" -> {
                                        bean.alpn = when (val v = opt.value) {
                                            is List<*> -> v.joinToString("\n")
                                            else -> v.toString()
                                        }
                                    }
                                    "congestion", "congestion-control", "congestion-controller" -> bean.congestionControl = opt.value.toString()
                                    "udp-mode", "udp-mod", "udp-over-stream" -> {
                                        val v = opt.value.toString().lowercase()
                                        bean.udpOverStream = v == "stream" || v == "true" || v == "1"
                                    }
                                    "zero-rtt", "zero-rtt-handshake" -> bean.zeroRttHandshake = opt.value.toString() == "true" || opt.value.toString() == "1"
                                    "sunny-quic", "sunnyquic" -> bean.sunnyQuic = opt.value.toString() == "true" || opt.value.toString() == "1"
                                }
                            }
                            proxies.add(bean)
                        }

                        "shadow-tls", "shadowtls" -> {
                            val bean = ShadowTLSBean().apply {
                                initializeDefaultValues()
                            }
                            for (opt in proxy) {
                                if (opt.value == null) continue
                                when (opt.key.replace("_", "-")) {
                                    "name" -> bean.name = opt.value.toString()
                                    "server" -> bean.serverAddress = opt.value.toString()
                                    "port" -> bean.serverPort = opt.value.toString().toIntOrNull() ?: 443
                                    "password" -> bean.password = opt.value.toString()
                                    "version" -> bean.version = opt.value.toString().toIntOrNull() ?: 3
                                    "host", "sni", "server-name" -> bean.sni = opt.value.toString()
                                    "client-fingerprint", "fingerprint" -> bean.utlsFingerprint = opt.value.toString()
                                    "alpn" -> {
                                        bean.alpn = when (val v = opt.value) {
                                            is List<*> -> v.joinToString("\n")
                                            else -> v.toString()
                                        }
                                    }
                                }
                            }
                            if (bean.utlsFingerprint.isNullOrBlank() && globalClientFingerprint.isNotBlank()) {
                                bean.utlsFingerprint = globalClientFingerprint
                            }
                            proxies.add(bean)
                        }
                    }
                }

                // Fix ent
                proxies.forEach {
                    it.initializeDefaultValues()
                    if (it is StandardV2RayBean) {
                        // 1. SNI
                        if (it.isTLS() && it.sni.isNullOrBlank() && !it.host.isNullOrBlank() && !it.host.isIpAddress()) {
                            it.sni = it.host
                        }
                        // 2. globalClientFingerprint
                        if (!it.realityPubKey.isNullOrBlank() && it.utlsFingerprint.isNullOrBlank()) {
                            it.utlsFingerprint = globalClientFingerprint
                            if (it.utlsFingerprint.isNullOrBlank()) it.utlsFingerprint = "chrome"
                        }
                    }
                }
                return proxies
            } catch (e: Exception) {
                Logs.w(e)
            }
        } else if (text.contains("[Interface]")) {
            // wireguard
            try {
                proxies.addAll(parseWireGuard(text).map {
                    if (fileName.isNotBlank()) it.name = fileName.removeSuffix(".conf")
                    it
                })
                return proxies
            } catch (e: Exception) {
                Logs.w(e)
            }
        } else if (looksLikeOpenVPNConfig(text)) {
            // openvpn
            try {
                val bean = parseOpenVPNConfig(text)
                if (fileName.isNotBlank()) bean.name = fileName.removeSuffix(".ovpn").removeSuffix(".conf")
                proxies.add(bean)
                return proxies
            } catch (e: Exception) {
                Logs.w(e)
            }
        } else if (looksLikeOpenConnectConfig(text)) {
            // openconnect
            try {
                val bean = parseOpenConnectConfig(text)
                if (fileName.isNotBlank()) bean.name = fileName.removeSuffix(".conf")
                proxies.add(bean)
                return proxies
            } catch (e: Exception) {
                Logs.w(e)
            }
        }

        try {
            val json = JSONTokener(text).nextValue()
            return parseJSON(json)
        } catch (ignored: Exception) {
        }

        try {
            return parseProxies(text.decodeBase64UrlSafe()).takeIf { it.isNotEmpty() }
                ?: error("Not found")
        } catch (e: Exception) {
            Logs.w(e)
        }

        try {
            return parseProxies(text).takeIf { it.isNotEmpty() } ?: error("Not found")
        } catch (e: SubscriptionFoundException) {
            throw e
        } catch (ignored: Exception) {
        }

        return null
    }

    fun clashCipher(cipher: String): String {
        return when (cipher) {
            "dummy" -> "none"
            else -> cipher
        }
    }

    fun parseWireGuard(conf: String): List<WireGuardBean> {
        val ini = Ini(StringReader(conf))
        val iface = ini["Interface"] ?: error("Missing 'Interface' selection")
        val bean = WireGuardBean().applyDefaultValues()
        val localAddresses = iface.getAll("Address")
        if (localAddresses.isNullOrEmpty()) error("Empty address in 'Interface' selection")
        bean.localAddress = localAddresses.flatMap { it.split(",") }.joinToString("\n")
        bean.privateKey = iface["PrivateKey"]
        bean.mtu = iface["MTU"]?.toIntOrNull()
        val peers = ini.getAll("Peer")
        if (peers.isNullOrEmpty()) error("Missing 'Peer' selections")
        val beans = mutableListOf<WireGuardBean>()
        for (peer in peers) {
            val endpoint = peer["Endpoint"]
            if (endpoint.isNullOrBlank() || !endpoint.contains(":")) {
                continue
            }

            val peerBean = bean.clone()
            peerBean.serverAddress = endpoint.substringBeforeLast(":")
            peerBean.serverPort = endpoint.substringAfterLast(":").toIntOrNull() ?: continue
            peerBean.peerPublicKey = peer["PublicKey"] ?: peer["public_key"] ?: continue
            peerBean.peerPreSharedKey = peer["PresharedKey"] ?: peer["PreSharedKey"] ?: peer["preshared_key"] ?: peer["psk"]
            peer["PersistentKeepalive"]?.toIntOrNull()?.let {
                peerBean.persistentKeepalive = it
            }
            (peer["Reserved"] ?: peer["reserved"] ?: iface["Reserved"] ?: iface["reserved"])?.let {
                peerBean.reserved = it
            }
            val allowedIPs = peer.getAll("AllowedIPs") ?: peer.getAll("allowed_ips")
            if (!allowedIPs.isNullOrEmpty()) {
                peerBean.allowedIps = allowedIPs.flatMap { it.split(",") }.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
            }
            beans.add(peerBean.applyDefaultValues())
        }
        if (beans.isEmpty()) error("Empty available peer list")
        return beans
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            map[k] = when (v) {
                JSONObject.NULL, null -> null
                is JSONObject -> jsonObjectToMap(v)
                is JSONArray -> jsonArrayToList(v)
                else -> v
            }
        }
        return map
    }

    private fun jsonArrayToList(arr: JSONArray): List<Any?> {
        val list = ArrayList<Any?>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            list.add(
                when (v) {
                    JSONObject.NULL, null -> null
                    is JSONObject -> jsonObjectToMap(v)
                    is JSONArray -> jsonArrayToList(v)
                    else -> v
                }
            )
        }
        return list
    }

    private fun parseSingBoxOutboundOrEndpoint(it: JSONObject): AbstractBean {
        val ty = it.getStr("type")?.lowercase().orEmpty()
        val structured = runCatching {
            when (ty) {
                "tailscale" -> parseTailscaleEndpoint(jsonObjectToMap(it))
                "openconnect" -> parseOpenConnectEndpoint(jsonObjectToMap(it))
                "openvpn-client", "openvpn" -> parseOpenVPNEndpoint(jsonObjectToMap(it))
                "ikev2-client", "ikev2" -> parseIKEv2Endpoint(jsonObjectToMap(it))
                "masque-client", "masque" -> parseMASQUEEndpoint(jsonObjectToMap(it))
                "tailcat" -> parseTailcatOutbound(jsonObjectToMap(it))
                "tor" -> parseTorOutbound(jsonObjectToMap(it))
                else -> null
            }
        }.getOrNull()
        if (structured != null) {
            return structured
        }
        return ConfigBean().apply {
            applyDefaultValues()
            type = 1
            config = it.toStringPretty()
            name = it.getStr("tag")
            (it.getStr("server") ?: it.getStr("remote_addr"))?.takeIf { s -> s.isNotBlank() }?.let { s -> serverAddress = s }
            (it.getIntNya("server_port") ?: it.getIntNya("port"))?.takeIf { p -> p > 0 }?.let { p -> serverPort = p }
        }
    }

    fun parseJSON(json: Any): List<AbstractBean> {
        val proxies = ArrayList<AbstractBean>()

        if (json is JSONObject) {
            when {
                json.has("server") && (json.has("up") || json.has("up_mbps")) -> {
                    return listOf(json.parseHysteria1Json())
                }

                json.has("method") && json.has("obfs") && json.has("protocol") -> {
                    return listOf(json.parseShadowsocksR())
                }

                json.has("method") -> {
                    return listOf(json.parseShadowsocks())
                }

                json.has("remote_addr") -> {
                    return listOf(json.parseTrojanGo())
                }

                json.has("outbounds") || json.has("endpoints") -> {
                    val result = mutableListOf<AbstractBean>()
                    if (json.has("outbounds")) {
                        json.getJSONArray("outbounds")
                            .filterIsInstance<JSONObject>()
                            .mapNotNull {
                                val ty = it.getStr("type")
                                if (ty == null || ty == "" ||
                                    ty == "dns" || ty == "block" || ty == "direct" || ty == "selector" || ty == "urltest"
                                ) {
                                    null
                                } else {
                                    it
                                }
                            }.mapTo(result) { parseSingBoxOutboundOrEndpoint(it) }
                    }
                    if (json.has("endpoints")) {
                        json.getJSONArray("endpoints")
                            .filterIsInstance<JSONObject>()
                            .mapNotNull {
                                val ty = it.getStr("type")
                                if (ty == null || ty == "") null else it
                            }.mapTo(result) { parseSingBoxOutboundOrEndpoint(it) }
                    }
                    return result
                }

                json.has("server") && json.has("server_port") -> {
                    return listOf(ConfigBean().applyDefaultValues().apply {
                        type = 1
                        config = json.toStringPretty()
                        name = json.getStr("tag") ?: ""
                        (json.getStr("server") ?: json.getStr("remote_addr"))?.takeIf { s -> s.isNotBlank() }?.let { s -> serverAddress = s }
                        (json.getIntNya("server_port") ?: json.getIntNya("port"))?.takeIf { p -> p > 0 }?.let { p -> serverPort = p }
                    })
                }
            }
        } else {
            json as JSONArray
            json.forEach { _, it ->
                if (isJsonObjectValid(it)) {
                    proxies.addAll(parseJSON(it))
                }
            }
        }

        proxies.forEach { it.initializeDefaultValues() }
        return proxies
    }

}
