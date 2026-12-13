package io.nekohasekai.sagernet.fmt

import android.widget.Toast
import io.nekohasekai.sagernet.*
import io.nekohasekai.sagernet.bg.VpnService
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.database.ProxyEntity.Companion.TYPE_CONFIG
import io.nekohasekai.sagernet.database.RuleEntity
import io.nekohasekai.sagernet.database.SagerDatabase
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.fmt.ConfigBuildResult.IndexEntity
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.buildSingBoxOutboundHysteriaBean
import io.nekohasekai.sagernet.fmt.internal.ChainBean
import io.nekohasekai.sagernet.fmt.internal.ProxySetBean
import io.nekohasekai.sagernet.fmt.internal.buildSingBoxOutboundProxySetBean
import io.nekohasekai.sagernet.fmt.internal.resolveMembers
import io.nekohasekai.sagernet.fmt.shadowsocks.ShadowsocksBean
import io.nekohasekai.sagernet.fmt.shadowsocks.buildSingBoxOutboundShadowsocksBean
import io.nekohasekai.sagernet.fmt.socks.SOCKSBean
import io.nekohasekai.sagernet.fmt.socks.buildSingBoxOutboundSocksBean
import io.nekohasekai.sagernet.fmt.ssh.SSHBean
import io.nekohasekai.sagernet.fmt.ssh.buildSingBoxOutboundSSHBean
import io.nekohasekai.sagernet.fmt.tuic.TuicBean
import io.nekohasekai.sagernet.fmt.tuic.buildSingBoxOutboundTuicBean
import io.nekohasekai.sagernet.fmt.juicity.JuicityBean
import io.nekohasekai.sagernet.fmt.juicity.buildSingBoxOutboundJuicityBean
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelBean
import io.nekohasekai.sagernet.fmt.trusttunnel.buildSingBoxOutboundTrustTunnelBean
import io.nekohasekai.sagernet.fmt.shadowquic.ShadowQUICBean
import io.nekohasekai.sagernet.fmt.shadowquic.buildSingBoxOutboundShadowQUICBean
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.buildSingBoxOutboundStandardV2RayBean
import io.nekohasekai.sagernet.fmt.trojan_go.TrojanGoBean
import io.nekohasekai.sagernet.fmt.trojan_go.buildSingBoxOutboundTrojanGoBean
import io.nekohasekai.sagernet.fmt.mieru.MieruBean
import io.nekohasekai.sagernet.fmt.mieru.buildSingBoxOutboundMieruBean
import io.nekohasekai.sagernet.fmt.naive.NaiveBean
import io.nekohasekai.sagernet.fmt.naive.buildSingBoxOutboundNaiveBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.ShadowsocksRBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.buildSingBoxOutboundShadowsocksRBean
import io.nekohasekai.sagernet.fmt.snell.SnellBean
import io.nekohasekai.sagernet.fmt.snell.buildSingBoxOutboundSnellBean
import io.nekohasekai.sagernet.fmt.direct.DirectBean
import io.nekohasekai.sagernet.fmt.direct.buildSingBoxOutboundDirectBean
import io.nekohasekai.sagernet.fmt.ikev2.IKEv2Bean
import io.nekohasekai.sagernet.fmt.ikev2.buildSingBoxEndpointIKEv2Bean
import io.nekohasekai.sagernet.fmt.masque.MASQUEBean
import io.nekohasekai.sagernet.fmt.masque.buildSingBoxEndpointMASQUEBean
import io.nekohasekai.sagernet.fmt.openvpn.OpenVPNBean
import io.nekohasekai.sagernet.fmt.openvpn.buildSingBoxEndpointOpenVPNBean
import io.nekohasekai.sagernet.fmt.openconnect.OpenConnectBean
import io.nekohasekai.sagernet.fmt.openconnect.buildSingBoxEndpointOpenConnectBean
import io.nekohasekai.sagernet.fmt.tailscale.TailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.buildSingBoxEndpointTailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.TailcatBean
import io.nekohasekai.sagernet.fmt.tailscale.buildSingBoxOutboundTailcatBean
import io.nekohasekai.sagernet.fmt.tor.TorBean
import io.nekohasekai.sagernet.fmt.tor.buildSingBoxOutboundTorBean
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.fmt.wireguard.buildSingBoxOutboundWireguardBean
import io.nekohasekai.sagernet.ktx.isIpAddress
import io.nekohasekai.sagernet.ktx.mkPort
import io.nekohasekai.sagernet.utils.PackageCache
import moe.matsuri.nb4a.*
import moe.matsuri.nb4a.SingBoxOptions.*
import moe.matsuri.nb4a.plugin.Plugins
import moe.matsuri.nb4a.proxy.anytls.AnyTLSBean
import moe.matsuri.nb4a.proxy.anytls.buildSingBoxOutboundAnyTLSBean
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSBean
import moe.matsuri.nb4a.proxy.shadowtls.buildSingBoxOutboundShadowTLSBean
import com.github.shadowsocks.plugin.PluginOptions
import moe.matsuri.nb4a.utils.JavaUtil.gson
import moe.matsuri.nb4a.utils.Util
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

const val TAG_MIXED = "mixed-in"

const val TAG_PROXY = "proxy"
const val TAG_DIRECT = "direct"
const val TAG_BYPASS = "bypass"
const val TAG_BLOCK = "block"

const val LOCALHOST = "127.0.0.1"

class ConfigBuildResult(
    var config: String,
    var externalIndex: List<IndexEntity>,
    var mainEntId: Long,
    var trafficMap: Map<String, List<ProxyEntity>>,
    var profileTagMap: Map<Long, String>,
    val selectorGroupId: Long,
    var hasGroupBean: Boolean = false,
) {
    data class IndexEntity(var chain: LinkedHashMap<Int, ProxyEntity>)
}

fun buildConfig(
    proxy: ProxyEntity, forTest: Boolean = false, forExport: Boolean = false
): ConfigBuildResult {

    if (proxy.type == TYPE_CONFIG) {
        val bean = proxy.requireBean() as ConfigBean
        if (bean.type == 0) {
            return ConfigBuildResult(
                bean.config,
                listOf(),
                proxy.id, //
                mapOf(TAG_PROXY to listOf(proxy)), //
                mapOf(proxy.id to TAG_PROXY), //
                -1L
            )
        }
    }

    val trafficMap = HashMap<String, List<ProxyEntity>>()
    val tagMap = HashMap<Long, String>()
    val globalOutbounds = HashMap<Long, String>()
    val selectorNames = ArrayList<String>()
    val group = SagerDatabase.groupDao.getById(proxy.groupId)

    fun ProxyEntity.resolveChainInternal(): MutableList<ProxyEntity> {
        val bean = requireBean()
        if (bean is ChainBean) {
            val beans = SagerDatabase.proxyDao.getEntities(bean.proxies)
            val beansMap = beans.associateBy { it.id }
            val beanList = ArrayList<ProxyEntity>()
            for (proxyId in bean.proxies) {
                val item = beansMap[proxyId] ?: continue
                if (item.type == ProxyEntity.TYPE_PROXY_SET) {
                    beanList.add(item)
                } else {
                    beanList.addAll(item.resolveChainInternal())
                }
            }
            return beanList.asReversed()
        }
        if (bean is ProxySetBean) {
            val memberEntities = bean.resolveMembers(id)
            val beanList = mutableListOf<ProxyEntity>()
            for (item in memberEntities) {
                if (item.id == id) continue
                when (item.type) {
                    ProxyEntity.TYPE_PROXY_SET -> continue
                    ProxyEntity.TYPE_CHAIN -> continue
                }
                beanList.add(item)
            }
            beanList.add(this)
            return beanList
        }
        return mutableListOf(this)
    }

    fun selectorName(name_: String): String {
        var name = name_
        var count = 0
        while (selectorNames.contains(name)) {
            count++
            name = "$name_-$count"
        }
        selectorNames.add(name)
        return name
    }

    fun ProxyEntity.resolveChain(): MutableList<ProxyEntity> {
        val thisGroup = SagerDatabase.groupDao.getById(groupId)
        val frontProxy = thisGroup?.frontProxy?.let { SagerDatabase.proxyDao.getById(it) }
        val landingProxy = thisGroup?.landingProxy?.let { SagerDatabase.proxyDao.getById(it) }
        val list = resolveChainInternal()
        if (frontProxy != null) {
            if (type != ProxyEntity.TYPE_PROXY_SET) {
                list.add(frontProxy)
            }
        }
        if (landingProxy != null) {
            if (type != ProxyEntity.TYPE_PROXY_SET) {
                list.add(0, landingProxy)
            }
        }
        return list
    }

    val extraRules = if (forTest) listOf() else SagerDatabase.rulesDao.enabledRules()
    val extraProxies =
        if (forTest) mapOf() else SagerDatabase.proxyDao.getEntities(extraRules.mapNotNull { rule ->
            if (rule.effectiveAction() == RuleEntity.ACTION_ROUTE) {
                rule.outbound.takeIf { it > 0 && it != proxy.id }
            } else {
                null
            }
        }.toHashSet().toList()).filter { it.canRunOrInternal() }.associateBy { it.id }
    val buildSelector = !forTest && group?.isSelector == true && !forExport
    val userDNSRuleList = mutableListOf<DNSRule_DefaultOptions>()
    val domainListDNSDirectForce = mutableListOf<String>()
    val bypassDNSBeans = hashSetOf<AbstractBean>()
    val isVPN = DataStore.serviceMode == Key.MODE_VPN
    val bind = if (!forTest && DataStore.allowAccess) "0.0.0.0" else LOCALHOST
    val remoteDns = DataStore.remoteDns.split("\n")
        .mapNotNull { dns -> dns.trim().takeIf { it.isNotBlank() && !it.startsWith("#") } }
    val directDNS = DataStore.directDns.split("\n")
        .mapNotNull { dns -> dns.trim().takeIf { it.isNotBlank() && !it.startsWith("#") } }
    val enableDnsRouting = DataStore.enableDnsRouting
    val useFakeDns = DataStore.enableFakeDns && !forTest
    val needSniff = DataStore.trafficSniffing > 0
    val needSniffOverride = DataStore.trafficSniffing == 2
    val externalIndexMap = ArrayList<IndexEntity>()
    val ipv6Mode = if (forTest) IPv6Mode.ENABLE else DataStore.ipv6Mode

    fun genDomainStrategy(noAsIs: Boolean): String {
        return when {
            !noAsIs -> ""
            ipv6Mode == IPv6Mode.DISABLE -> "ipv4_only"
            ipv6Mode == IPv6Mode.PREFER -> "prefer_ipv6"
            ipv6Mode == IPv6Mode.ONLY -> "ipv6_only"
            else -> "prefer_ipv4"
        }
    }

    var selectedClashPort = 0
    return MyOptions().apply {
        if (!forTest && (DataStore.enableClashAPI || DataStore.enableNativeDashboard || DataStore.storeCacheFile)) {
            experimental = ExperimentalOptions().apply {
                if (DataStore.enableClashAPI || DataStore.enableNativeDashboard) {
                    clash_api = ClashAPIOptions().apply {
                        if (DataStore.enableClashAPI) {
                            val clashPort = pickAvailableLocalTcpPort(9090)
                            if (clashPort > 0) {
                                selectedClashPort = clashPort
                                external_controller = "127.0.0.1:$clashPort"
                                external_ui = "../files/yacd"
                                if (clashPort != 9090) {
                                    Logs.w("Port 127.0.0.1:9090 is already in use; using 127.0.0.1:$clashPort for Clash external_controller")
                                }
                            } else {
                                Logs.w("No available local port for Clash external_controller; skipping to allow VPN startup")
                            }
                        }
                        DataStore.activeClashPort = selectedClashPort
                        default_mode = DataStore.clashMode.ifBlank { "Rule" }
                        access_control_allow_origin = listOf("*")
                        access_control_allow_private_network = true
                    }
                }
                if (DataStore.storeCacheFile) {
                    cache_file = SingBoxOptions.CacheFile().apply {
                        enabled = true
                        path = "cache.db"
                        store_fakeip = true
                        store_dns = true
                        store_rdrc = true
                    }
                }
            }
        }

        if (DataStore.enableNTP) {
            ntp = SingBoxOptions.NTPOptions().apply {
                enabled = true
                server = DataStore.ntpServer.ifBlank { "time.apple.com" }
                server_port = 123
            }
        }

        log = LogOptions().apply {
            level = when (DataStore.logLevel) {
                0 -> "panic"
                1 -> "warn"
                2 -> "info"
                3 -> "debug"
                4 -> "trace"
                else -> "info"
            }
        }

        fun autoDnsDomainStrategy(s: String): String? {
            if (s.isNotEmpty()) {
                return s
            }
            return when (ipv6Mode) {
                IPv6Mode.DISABLE -> "ipv4_only"
                IPv6Mode.ENABLE -> "prefer_ipv4"
                IPv6Mode.PREFER -> "prefer_ipv6"
                IPv6Mode.ONLY -> "ipv6_only"
                else -> null
            }
        }

        val defaultServerDomainStrategy = SingBoxOptionsUtil.domainStrategy("server")
        val directDnsStrategy = autoDnsDomainStrategy(SingBoxOptionsUtil.domainStrategy("dns-direct"))
        val remoteDnsStrategy = autoDnsDomainStrategy(SingBoxOptionsUtil.domainStrategy("dns-remote"))

        dns = DNSOptions().apply {
            strategy = if (forTest) directDnsStrategy else remoteDnsStrategy
            servers = mutableListOf()
            rules = mutableListOf()
            if (DataStore.optimisticDns) {
                // sing-box optimistic dns
                _hack_config_map["optimistic"] = mapOf("enabled" to true)
            }
            if (DataStore.dnsClientSubnet.isNotBlank()) {
                client_subnet = DataStore.dnsClientSubnet.trim()
            }
            if (DataStore.dnsDisableCache) {
                disable_cache = true
            }
            if (DataStore.dnsDisableExpire) {
                disable_expire = true
            }
            if (DataStore.dnsIndependentCache) {
                independent_cache = true
            }
            if (DataStore.dnsReverseMapping) {
                reverse_mapping = true
            }
            if (DataStore.dnsCacheCapacity > 0) {
                cache_capacity = DataStore.dnsCacheCapacity
            }
        }

        inbounds = mutableListOf()

        if (!forTest) {
            if (isVPN) inbounds.add(Inbound_TunOptions().apply {
                type = "tun"
                tag = "tun-in"
                mtu = DataStore.mtu
                auto_route = false
                strict_route = DataStore.strictRoute
                if (DataStore.tunExcludeMptcp) {
                    exclude_mptcp = true
                }
                if (DataStore.tunUdpTimeout > 0) {
                    udp_timeout = DataStore.tunUdpTimeout.toLong()
                }
                if (DataStore.tunUdpMapping.isNotBlank()) {
                    val mappingVal = when (DataStore.tunUdpMapping) {
                        "full_cone", "endpoint_independent" -> "endpoint_independent"
                        "symmetric", "address_and_port_dependent" -> "address_and_port_dependent"
                        "address_dependent" -> "address_dependent"
                        else -> DataStore.tunUdpMapping
                    }
                    udp_mapping = mappingVal
                    if (mappingVal == "endpoint_independent") {
                        endpoint_independent_nat = true
                    }
                }
                if (DataStore.tunUdpFiltering.isNotBlank()) {
                    udp_filtering = DataStore.tunUdpFiltering
                }
                when (DataStore.tunImplementation) {
                    TunImplementation.SYSTEM -> stack = "system"
                    TunImplementation.GVISOR -> stack = "gvisor"
                    TunImplementation.MIXED -> stack = "mixed"
                    else -> {} // 默认使用 sing-tun 自有 TCP/IP stack (省略 stack 字段)
                }
                when (ipv6Mode) {
                    IPv6Mode.DISABLE -> {
                        address = listOf(VpnService.PRIVATE_VLAN4_CLIENT + "/28")
                    }

                    IPv6Mode.ONLY -> {
                        address = listOf(VpnService.PRIVATE_VLAN6_CLIENT + "/126")
                    }

                    else -> {
                        address = listOf(
                            VpnService.PRIVATE_VLAN4_CLIENT + "/28",
                            VpnService.PRIVATE_VLAN6_CLIENT + "/126"
                        )
                    }
                }
            })
            if (!isVPN || isLocalTcpPortAvailable(DataStore.mixedPort, bind)) {
                inbounds.add(Inbound_MixedOptions().apply {
                    type = "mixed"
                    tag = TAG_MIXED
                    listen = bind
                    listen_port = DataStore.mixedPort
                })
            } else {
                Logs.w("Port $bind:${DataStore.mixedPort} is already in use; skipping mixed-in so VPN can start")
            }
        }

        outbounds = mutableListOf()

        // init routing object
        route = RouteOptions().apply {
            auto_detect_interface = true
            find_process = true
            default_domain_resolver = "dns-direct"
            rules = mutableListOf()
            rule_set = mutableListOf()
            if (DataStore.overrideAndroidVpn) {
                override_android_vpn = true
            }
            if (DataStore.defaultNetworkStrategy.isNotBlank() && DataStore.defaultNetworkStrategy != "default") {
                default_network_strategy = DataStore.defaultNetworkStrategy
                if (DataStore.defaultNetworkStrategy == "fallback") {
                    default_network_type = listOf("wifi")
                    default_fallback_network_type = listOf("cellular")
                    if (DataStore.defaultFallbackDelay > 0) {
                        default_fallback_delay = "${DataStore.defaultFallbackDelay}ms"
                    }
                }
            }
        }

        val vpnWithPushDNS = mutableMapOf<String, String>() // endpointTag:dnsType

        // returns outbound tag
        fun buildChain(
            chainId: Long, entity: ProxyEntity
        ): String {
            val profileList = entity.resolveChain()
            val chainTrafficSet = HashSet<ProxyEntity>().apply {
                plusAssign(profileList)
                add(entity)
            }

            var currentOutbound: SingBoxOption
            lateinit var pastOutbound: SingBoxOption
            lateinit var pastInboundTag: String
            var pastEntity: ProxyEntity? = null
            val externalChainMap = LinkedHashMap<Int, ProxyEntity>()
            externalIndexMap.add(IndexEntity(externalChainMap))
            val chainOutbounds = ArrayList<SingBoxOption>()

            // chainTagOut: v2ray outbound tag for this chain
            var chainTagOut = ""
            val chainTag = "c-$chainId"
            var muxApplied = false

            val isProxySet = entity.type == ProxyEntity.TYPE_PROXY_SET
            val outboundsStartIndex = outbounds.size
            val readableNames = linkedSetOf<String>()

            fun addReadableName(name: String): String {
                if (readableNames.add(name)) {
                    return name
                }
                var count = 0
                var newName = "$name-$count"
                while (!readableNames.add(newName)) {
                    count++
                    newName = "$name-$count"
                }
                return newName
            }

            profileList.forEachIndexed { index, proxyEntity ->
                val bean = proxyEntity.requireBean()

                // tagOut: v2ray outbound tag for a profile
                // profile2 (in) (global)   tag g-(id)
                // profile1                 tag (chainTag)-(id)
                // profile0 (out)           tag (chainTag)-(id) / single: "proxy"
                var tagOut = if (
                    chainId == 0L &&
                    ((isProxySet && index == profileList.lastIndex) || (!isProxySet && index == 0))
                ) {
                    TAG_PROXY
                } else if (isProxySet) {
                    addReadableName(proxyEntity.displayName())
                } else {
                    "$chainTag-${proxyEntity.id}"
                }

                // needGlobal: can only contain one?
                var needGlobal = false

                // first profile set as global (not for proxy set)
                if (!isProxySet && index == profileList.lastIndex) {
                    needGlobal = true
                    tagOut = "g-" + proxyEntity.id
                    bypassDNSBeans += proxyEntity.requireBean()
                }

                // selector human readable name
                if (buildSelector && index == 0 && !isProxySet) {
                    tagOut = selectorName(bean.displayName())
                }


                // chain rules
                if (!isProxySet) {
                    if (index > 0) {
                        // chain route/proxy rules
                        if (pastEntity!!.needExternal()) {
                            route.rules.add(Rule_DefaultOptions().apply {
                                inbound = listOf(pastInboundTag)
                                outbound = tagOut
                            })
                        } else {
                            pastOutbound._hack_config_map["detour"] = tagOut
                            pastOutbound._hack_config_map.remove("domain_resolver")
                            if (pastOutbound is Outbound_TailcatOptions) {
                                pastOutbound._hack_config_map["http_client"] = mapOf("detour" to tagOut)
                            }
                        }
                    } else {
                        // index == 0 means last profile in chain / not chain
                        chainTagOut = tagOut
                    }
                } else {
                    if (index == profileList.lastIndex) {
                        chainTagOut = tagOut
                    }
                }

                // now tagOut is determined
                if (needGlobal) {
                    globalOutbounds[proxyEntity.id]?.let {
                        if (index == 0) chainTagOut = it // single, duplicate chain
                        return@forEachIndexed
                    }
                    globalOutbounds[proxyEntity.id] = tagOut
                }

                if (proxyEntity.needExternal()) { // externel outbound
                    val localPort = mkPort()
                    externalChainMap[localPort] = proxyEntity
                    currentOutbound = Outbound_SocksOptions().apply {
                        type = "socks"
                        server = LOCALHOST
                        server_port = localPort
                    }
                } else {
                    // internal outbound

                    currentOutbound = when (bean) {
                        is ConfigBean -> CustomSingBoxOption(bean.config) as SingBoxOption

                        is ShadowTLSBean -> // before StandardV2RayBean
                            buildSingBoxOutboundShadowTLSBean(bean)

                        is StandardV2RayBean -> // http/trojan/vmess/vless
                            buildSingBoxOutboundStandardV2RayBean(bean)

                        is TrojanGoBean ->
                            buildSingBoxOutboundTrojanGoBean(bean)

                        is HysteriaBean ->
                            buildSingBoxOutboundHysteriaBean(bean)

                        is TuicBean ->
                            buildSingBoxOutboundTuicBean(bean)

                        is JuicityBean ->
                            buildSingBoxOutboundJuicityBean(bean)

                        is TrustTunnelBean ->
                            buildSingBoxOutboundTrustTunnelBean(bean)

                        is ShadowQUICBean ->
                            buildSingBoxOutboundShadowQUICBean(bean)

                        is SOCKSBean ->
                            buildSingBoxOutboundSocksBean(bean)

                        is ShadowsocksBean ->
                            buildSingBoxOutboundShadowsocksBean(bean)

                        is ShadowsocksRBean ->
                            buildSingBoxOutboundShadowsocksRBean(bean)

                        is WireGuardBean ->
                            buildSingBoxOutboundWireguardBean(bean)

                        is SSHBean ->
                            buildSingBoxOutboundSSHBean(bean)

                        is AnyTLSBean ->
                            buildSingBoxOutboundAnyTLSBean(bean)

                        is SnellBean ->
                            buildSingBoxOutboundSnellBean(bean)

                        is MieruBean ->
                            buildSingBoxOutboundMieruBean(bean)

                        is DirectBean ->
                            buildSingBoxOutboundDirectBean(bean)

                        is MASQUEBean ->
                            buildSingBoxEndpointMASQUEBean(bean)

                        is OpenVPNBean -> {
                            vpnWithPushDNS[tagOut] = "openvpn"
                            buildSingBoxEndpointOpenVPNBean(bean)
                        }

                        is OpenConnectBean -> {
                            vpnWithPushDNS[tagOut] = "openconnect"
                            buildSingBoxEndpointOpenConnectBean(bean)
                        }

                        is IKEv2Bean -> {
                            vpnWithPushDNS[tagOut] = "ikev2"
                            buildSingBoxEndpointIKEv2Bean(bean)
                        }

                        is TailscaleBean -> {
                            vpnWithPushDNS[tagOut] = "tailscale"
                            val extraRoutes = if (bean.advertiseFakeDNSRoutes == true && useFakeDns) {
                                listOf("198.18.0.0/15", "fc00::/18")
                            } else {
                                emptyList()
                            }
                            buildSingBoxEndpointTailscaleBean(bean, extraRoutes)
                        }

                        is TailcatBean ->
                            buildSingBoxOutboundTailcatBean(bean)

                        is NaiveBean ->
                            buildSingBoxOutboundNaiveBean(bean)

                        is TorBean ->
                            buildSingBoxOutboundTorBean(bean)

                        is ProxySetBean -> {
                            val tags = if (isProxySet) {
                                readableNames.toList().filterNot { it == tagOut }
                            } else {
                                // ProxySet nested inside a ChainBean: build its members as a sub-chain
                                val nestedTags = mutableListOf<String>()
                                for (member in bean.resolveMembers(proxyEntity.id)) {
                                    if (member.id == proxyEntity.id ||
                                        member.type == ProxyEntity.TYPE_PROXY_SET ||
                                        member.type == ProxyEntity.TYPE_CHAIN
                                    ) continue
                                    nestedTags.add(buildChain(member.id, member))
                                }
                                nestedTags
                            }
                            buildSingBoxOutboundProxySetBean(bean, tags)
                        }

                        else -> throw IllegalStateException("can't reach")
                    }

                    // internal mux
                    if (!muxApplied) {
                        val muxObj = proxyEntity.singMux()
                        if (muxObj != null && muxObj.enabled) {
                            muxApplied = true
                            currentOutbound._hack_config_map["multiplex"] = muxObj.asMap()
                        }
                    }
                }

                // internal & external
                currentOutbound.apply {
                    if (bean !is ProxySetBean) {
                        // udp over tcp
                        try {
                            val sUoT = bean.javaClass.getField("sUoT").get(bean)
                            val isSSWithShadowTLS = bean is ShadowsocksBean && (bean.plugin.startsWith("shadow-tls") || bean.plugin.startsWith("shadowtls"))
                            if ((sUoT is Boolean && sUoT) || isSSWithShadowTLS) {
                                val uotVer = try {
                                    bean.javaClass.getField("sUoTVersion").get(bean) as? Int ?: 2
                                } catch (_: Exception) {
                                    2
                                }
                                _hack_config_map["udp_over_tcp"] = mapOf("enabled" to true, "version" to uotVer)
                            }
                        } catch (_: Exception) {
                        }

                        // domain_resolver & force direct DNS for server domain
                        bean.apply {
                            if (!serverAddress.isNullOrBlank() && !serverAddress.isIpAddress()) {
                                domainListDNSDirectForce.add("full:$serverAddress")
                            }
                            if (this is HysteriaBean && enableRealm == true) {
                                if (!realmServerURL.isNullOrBlank()) {
                                    try {
                                        val host = java.net.URI(realmServerURL).host
                                        if (!host.isNullOrBlank() && !host.isIpAddress()) {
                                            domainListDNSDirectForce.add("full:$host")
                                        }
                                    } catch (_: Exception) {}
                                }
                                realmStunServers?.listByLineOrComma()?.forEach { stun ->
                                    val stunHost = stun.substringBefore(":")
                                    if (stunHost.isNotBlank() && !stunHost.isIpAddress()) {
                                        domainListDNSDirectForce.add("full:$stunHost")
                                    }
                                }
                            }
                        }
                        if (!forTest && defaultServerDomainStrategy.isNotBlank()) {
                            _hack_config_map["domain_resolver"] = mapOf(
                                "server" to "dns-direct",
                                "strategy" to defaultServerDomainStrategy
                            )
                        }

                        if (DataStore.tcpMultiPath) {
                            _hack_config_map["tcp_multi_path"] = true
                        }
                        if (DataStore.udpFragment) {
                            _hack_config_map["udp_fragment"] = true
                        }
                        if (DataStore.tcpFastOpen) {
                            _hack_config_map["tcp_fast_open"] = true
                        }
                    }

                    _hack_config_map["tag"] = tagOut
                    _hack_custom_config = bean.customOutboundJson
                }

                // External proxy need a dokodemo-door inbound to forward the traffic
                // For external proxy software, their traffic must goes to v2ray-core to use protected fd.
                if (bean !is ProxySetBean) {
                    bean.finalAddress = bean.serverAddress
                    bean.finalPort = bean.serverPort
                }
                if (bean.canMapping() && proxyEntity.needExternal()) {
                    // With ss protect, don't use mapping
                    var needExternal = true
                    if (index == profileList.lastIndex) {
                        val pluginId = when (bean) {
                            is HysteriaBean -> "hysteria-plugin"
                            else -> ""
                        }
                        if (Plugins.isUsingMatsuriExe(pluginId)) {
                            needExternal = false
                        } else if (Plugins.getPluginExternal(pluginId) != null) {
                            throw Exception("You are using an unsupported $pluginId, please download the correct plugin.")
                        }
                    }
                    if (needExternal) {
                        val mappingPort = mkPort()
                        bean.finalAddress = LOCALHOST
                        bean.finalPort = mappingPort

                        inbounds.add(Inbound_DirectOptions().apply {
                            type = "direct"
                            listen = LOCALHOST
                            listen_port = mappingPort
                            tag = "$chainTag-mapping-${proxyEntity.id}"

                            override_address = bean.serverAddress
                            override_port = bean.serverPort

                            pastInboundTag = tag

                            // no chain rule and not outbound, so need to set to direct
                            if (index == profileList.lastIndex) {
                                route.rules.add(Rule_DefaultOptions().apply {
                                    inbound = listOf(tag)
                                    outbound = TAG_DIRECT
                                })
                            }
                        })
                    }
                }

                outbounds.add(currentOutbound)
                chainOutbounds.add(currentOutbound)
                pastOutbound = currentOutbound
                pastEntity = proxyEntity

                if (bean is ShadowsocksBean && (bean.plugin.startsWith("shadow-tls") || bean.plugin.startsWith("shadowtls"))) {
                    val pluginType = bean.plugin.substringBefore(";")
                    val shadowtlsTag = "$tagOut-shadowtls"
                    currentOutbound._hack_config_map["detour"] = shadowtlsTag
                    currentOutbound._hack_config_map.remove("domain_resolver")
                    (currentOutbound as? Outbound_ShadowsocksOptions)?.detour = shadowtlsTag

                    val opts = PluginOptions(
                        pluginType,
                        if (bean.plugin.contains(";")) bean.plugin.substringAfter(";") else ""
                    )
                    val tlsHost = opts["host"] ?: opts["sni"] ?: opts["server_name"] ?: opts["servername"] ?: bean.serverAddress
                    val tlsPassword = opts["password"] ?: opts["passwd"] ?: opts["pwd"] ?: opts["secret"] ?: ""
                    val tlsVersion = opts["version"]?.toIntOrNull() ?: 3
                    val tlsFingerprint = opts["fingerprint"] ?: opts["client-fingerprint"] ?: opts["fp"]

                    val shadowtlsOutbound = Outbound_ShadowTLSOptions().apply {
                        type = "shadowtls"
                        tag = shadowtlsTag
                        server = bean.serverAddress
                        server_port = bean.serverPort
                        version = tlsVersion
                        password = tlsPassword
                        tls = OutboundTLSOptions().apply {
                            enabled = true
                            server_name = tlsHost
                            if (!tlsFingerprint.isNullOrBlank()) {
                                utls = OutboundUTLSOptions().apply {
                                    enabled = true
                                    fingerprint = tlsFingerprint
                                }
                            }
                        }
                        if (DataStore.tcpMultiPath) {
                            _hack_config_map["tcp_multi_path"] = true
                        }
                        if (DataStore.udpFragment) {
                            _hack_config_map["udp_fragment"] = true
                        }
                        if (DataStore.tcpFastOpen) {
                            _hack_config_map["tcp_fast_open"] = true
                        }
                        if (!forTest && defaultServerDomainStrategy.isNotBlank()) {
                            _hack_config_map["domain_resolver"] = mapOf(
                                "server" to "dns-direct",
                                "strategy" to defaultServerDomainStrategy
                            )
                        }
                    }
                    outbounds.add(shadowtlsOutbound)
                    chainOutbounds.add(shadowtlsOutbound)
                    pastOutbound = shadowtlsOutbound
                }
            }

            if (entity.type == ProxyEntity.TYPE_PROXY_SET && outbounds.size > outboundsStartIndex) {
                outbounds.add(
                    outboundsStartIndex,
                    outbounds.removeAt(outbounds.lastIndex),
                )
            }

            trafficMap[chainTagOut] = chainTrafficSet.toList()
            return chainTagOut
        }

        // build outbounds
        val mainTag = if (buildSelector) {
            val list = group.id.let { SagerDatabase.proxyDao.getByGroup(it) }.filter { it.type != 0 && (it.id == proxy.id || it.canRunOrInternal()) }
            list.forEach {
                tagMap[it.id] = buildChain(it.id, it)
            }
            outbounds.add(0, Outbound_SelectorOptions().apply {
                type = "selector"
                tag = TAG_PROXY
                default_ = tagMap[proxy.id]
                outbounds = tagMap.values.toList()
            })
            TAG_PROXY
        } else {
            buildChain(0, proxy)
        }
        route.final_ = mainTag
        // build outbounds from route item
        extraProxies.forEach { (key, p) ->
            tagMap[key] = buildChain(key, p)
        }

        // Clash mode global/direct route rules
        if (!forTest && (DataStore.enableClashAPI || DataStore.enableNativeDashboard)) {
            route.rules.add(Rule_DefaultOptions().apply {
                clash_mode = "Global"
                outbound = mainTag
            })
            route.rules.add(Rule_DefaultOptions().apply {
                clash_mode = "Direct"
                outbound = TAG_DIRECT
            })
        }

        // apply user rules
        for (rule in extraRules) {
            if (rule.packages.isNotEmpty()) {
                PackageCache.awaitLoadSync()
            }
            val uidList = rule.packages.map {
                if (!isVPN) {
                    Toast.makeText(
                        SagerNet.application,
                        SagerNet.application.getString(R.string.route_need_vpn, rule.displayName()),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                PackageCache[it]?.takeIf { uid -> uid >= 1000 }
            }.toHashSet().filterNotNull()
            val ruleSets = mutableListOf<RuleSet>()

            val ruleObj = Rule_DefaultOptions().apply {
                if (uidList.isNotEmpty()) {
                    PackageCache.awaitLoadSync()
                    user_id = uidList
                }
                var domainList: List<String>? = null
                if (rule.domains.isNotBlank()) {
                    domainList = rule.domains.listByLineOrComma()
                    makeSingBoxRule(domainList, false)
                }
                if (rule.ip.isNotBlank()) {
                    makeSingBoxRule(rule.ip.listByLineOrComma(), true)
                }
                if (rule.ruleset.isNotBlank()) {
                    if (rule_set == null) rule_set = mutableListOf()
                    rule.ruleset.listByLineOrComma().forEach {
                        if (it.isNotBlank()) rule_set.add(it)
                    }
                }

                if (rule_set != null) generateRuleSet(rule_set, ruleSets)

                if (rule.invert) {
                    invert = true
                }
                if (rule.networkType.isNotBlank()) {
                    network_type = listOf(rule.networkType)
                }
                if (rule.wifiSsid.isNotBlank()) {
                    wifi_ssid = rule.wifiSsid.listByLineOrComma()
                }
                if (rule.wifiBssid.isNotBlank()) {
                    wifi_bssid = rule.wifiBssid.listByLineOrComma()
                }
                if (rule.client.isNotBlank()) {
                    client = rule.client.listByLineOrComma()
                }
                if (rule.networkIsExpensive) {
                    network_is_expensive = true
                }
                if (rule.clashMode.isNotBlank()) {
                    clash_mode = rule.clashMode
                }

                if (rule.port.isNotBlank()) {
                    port = mutableListOf<Int>()
                    port_range = mutableListOf<String>()
                    rule.port.listByLineOrComma().map {
                        if (it.contains(":")) {
                            port_range.add(it)
                        } else {
                            it.toIntOrNull()?.apply { port.add(this) }
                        }
                    }
                }
                if (rule.sourcePort.isNotBlank()) {
                    source_port = mutableListOf<Int>()
                    source_port_range = mutableListOf<String>()
                    rule.sourcePort.listByLineOrComma().map {
                        if (it.contains(":")) {
                            source_port_range.add(it)
                        } else {
                            it.toIntOrNull()?.apply { source_port.add(this) }
                        }
                    }
                }
                if (rule.network.isNotBlank()) {
                    network = listOf(rule.network)
                }
                if (rule.source.isNotBlank()) {
                    source_ip_cidr = rule.source.listByLineOrComma()
                }
                if (rule.protocol.isNotBlank()) {
                    protocol = rule.protocol.listByLineOrComma()
                }

                fun makeDnsRuleObj(): DNSRule_DefaultOptions {
                    return DNSRule_DefaultOptions().apply {
                        if (uidList.isNotEmpty()) user_id = uidList
                        domainList?.let { makeSingBoxRule(it) }
                        if (rule.client.isNotBlank()) client = rule.client.listByLineOrComma()
                        if (rule.invert) invert = true
                        if (rule.ruleset.isNotBlank()) {
                            if (rule_set == null) rule_set = mutableListOf()
                            rule.ruleset.listByLineOrComma().forEach {
                                if (it.isNotBlank()) rule_set.add(it)
                            }
                        }
                        if (rule.clashMode.isNotBlank()) clash_mode = rule.clashMode
                        if (rule.wifiSsid.isNotBlank()) wifi_ssid = rule.wifiSsid.listByLineOrComma()
                        if (rule.wifiBssid.isNotBlank()) wifi_bssid = rule.wifiBssid.listByLineOrComma()
                        if (rule.networkType.isNotBlank()) network_type = listOf(rule.networkType)
                        if (rule.networkIsExpensive) network_is_expensive = true
                        if (rule.networkIsConstrained) network_is_constrained = true
                        if (rule.sourceIpIsPrivate) source_ip_is_private = true
                        if (rule.source.isNotBlank()) source_ip_cidr = rule.source.listByLineOrComma()
                        if (rule.sourcePort.isNotBlank()) {
                            val sp = mutableListOf<Int>()
                            val spr = mutableListOf<String>()
                            rule.sourcePort.listByLineOrComma().forEach {
                                if (it.contains(":")) spr.add(it) else it.toIntOrNull()?.let(sp::add)
                            }
                            if (sp.isNotEmpty()) source_port = sp
                            if (spr.isNotEmpty()) source_port_range = spr
                        }
                        if (rule.protocol.isNotBlank()) protocol = rule.protocol.listByLineOrComma()
                    }
                }

                when (rule.effectiveAction()) {
                    RuleEntity.ACTION_ROUTE -> {
                        when (rule.outbound) {
                            -1L -> {
                                userDNSRuleList += makeDnsRuleObj().apply {
                                    server = "dns-direct"
                                }
                            }

                            0L -> {
                                if (useFakeDns) userDNSRuleList += makeDnsRuleObj().apply {
                                    server = "dns-fake"
                                    inbound = listOf("tun-in")
                                    query_type = listOf("A", "AAAA")
                                }
                                userDNSRuleList += makeDnsRuleObj().apply {
                                    server = "dns-remote"
                                }
                            }

                            -2L -> {
                                userDNSRuleList += makeDnsRuleObj().apply {
                                    action = "reject"
                                    if (rule.rejectMethod.isNotBlank() && rule.rejectMethod != "default") {
                                        method = rule.rejectMethod
                                    }
                                    if (rule.rejectNoDrop && rule.rejectMethod != "drop") {
                                        no_drop = true
                                    }
                                }
                            }
                        }
                    }

                    RuleEntity.ACTION_REJECT -> {
                        userDNSRuleList += makeDnsRuleObj().apply {
                            action = "reject"
                            if (rule.rejectMethod.isNotBlank() && rule.rejectMethod != "default") {
                                method = rule.rejectMethod
                            }
                            if (rule.rejectNoDrop && rule.rejectMethod != "drop") {
                                no_drop = true
                            }
                        }
                    }
                }

                _hack_custom_config = rule.config
            }

            val resolvedOutbound = when (val outId = rule.outbound) {
                0L -> TAG_PROXY
                -1L -> TAG_BYPASS
                -2L -> TAG_BLOCK
                else -> if (outId == proxy.id) TAG_PROXY else tagMap[outId] ?: ""
            }
            when (applyRouteRuleAction(rule, ruleObj, resolvedOutbound)) {
                RouteActionApplyResult.APPLIED -> {
                    route.rules.add(ruleObj)
                    route.rule_set.addAll(ruleSets)
                }

                RouteActionApplyResult.MISSING_OUTBOUND -> {
                    Toast.makeText(
                        SagerNet.application,
                        "Warning: " + rule.displayName() + ": A non-existent outbound was specified.",
                        Toast.LENGTH_LONG
                    ).show()
                }

                RouteActionApplyResult.EMPTY_ROUTE_OPTIONS -> {
                    Toast.makeText(
                        SagerNet.application,
                        "Warning: " + rule.displayName() + ": Empty route-options action skipped.",
                        Toast.LENGTH_LONG
                    ).show()
                }

                RouteActionApplyResult.EMPTY_MATCHERS -> Unit
            }
        }

        // 对 rule_set tag 去重
        if (route.rule_set != null) {
            route.rule_set = route.rule_set.distinctBy { it.tag }
        }

        for (freedom in arrayOf(TAG_DIRECT, TAG_BYPASS)) outbounds.add(Outbound().apply {
            tag = freedom
            type = "direct"
        })

        // Bypass Lookup for the first profile
        bypassDNSBeans.forEach {
            var serverAddr = it.serverAddress

            if (it is ConfigBean) {
                var config = mutableMapOf<String, Any>()
                config = gson.fromJson(it.config, config.javaClass)
                config["server"]?.apply {
                    serverAddr = toString()
                }
            }

            if (!serverAddr.isNullOrBlank() && !serverAddr.isIpAddress()) {
                domainListDNSDirectForce.add("full:${serverAddr}")
            }

            if (it is HysteriaBean && it.enableRealm == true) {
                if (!it.realmServerURL.isNullOrBlank()) {
                    try {
                        val host = java.net.URI(it.realmServerURL).host
                        if (!host.isNullOrBlank() && !host.isIpAddress()) {
                            domainListDNSDirectForce.add("full:$host")
                        }
                    } catch (_: Exception) {}
                }
                it.realmStunServers?.listByLineOrComma()?.forEach { stun ->
                    val stunHost = stun.substringBefore(":")
                    if (stunHost.isNotBlank() && !stunHost.isIpAddress()) {
                        domainListDNSDirectForce.add("full:$stunHost")
                    }
                }
            }
        }

        remoteDns.forEach {
            var address = it
            if (address.contains("://")) {
                address = address.substringAfter("://")
            }
            "https://$address".toHttpUrlOrNull()?.apply {
                if (!host.isIpAddress()) {
                    domainListDNSDirectForce.add("full:$host")
                }
            }
        }

        dns.servers.add(SingBoxOptions.DNSServerOptions().apply {
            tag = "dns-local"
            type = "local"
        })

        directDNS.firstOrNull()?.let {
            dns.servers.add(
                buildDNSServer(
                    it,
                    tag = "dns-direct",
                    detour = null,
                    domainResolver = "dns-local",
                )
            )
        }

        remoteDns.firstOrNull()?.let {
            // Always use direct DNS for urlTest
            if (!forTest) {
                dns.servers.add(
                    buildDNSServer(
                        it,
                        tag = "dns-remote",
                        detour = mainTag,
                        domainResolver = "dns-direct",
                    )
                )
            }
        }

        dns.final_ = if (forTest) "dns-direct" else "dns-remote"
        dns.strategy = if (forTest) directDnsStrategy else remoteDnsStrategy

        // Clash mode DNS rules
        if (!forTest && (DataStore.enableClashAPI || DataStore.enableNativeDashboard)) {
            dns.rules.add(0, DNSRule_DefaultOptions().apply {
                clash_mode = "Global"
                server = "dns-remote"
            })
            dns.rules.add(0, DNSRule_DefaultOptions().apply {
                clash_mode = "Direct"
                server = "dns-direct"
            })
        }

        // VPN push DNS (Tailscale / OpenConnect / OpenVPN) must take priority over Clash mode rules (1:1 HUSI)
        if (!forTest) {
            for ((endpointTag, dnsType) in vpnWithPushDNS) {
                val dnsTag = "dns-$endpointTag"
                dns.servers.add(SingBoxOptions.DNSServerOptions().apply {
                    type = dnsType
                    tag = dnsTag
                    endpoint = endpointTag
                })
                dns.rules.add(0, DNSRule_DefaultOptions().apply {
                    preferred_by = listOf(dnsTag)
                    server = dnsTag
                })
            }
        }

        // dns object user rules
        if (enableDnsRouting) {
            userDNSRuleList.forEach {
                if (!it.checkEmpty()) dns.rules.add(it)
            }
        }

        if (forTest) {
            dns.rules = listOf()
        } else {
            // built-in DNS rules
            route.rules.add(0, Rule_DefaultOptions().apply {
                protocol = listOf("dns")
                action = "hijack-dns"
            })
            route.rules.add(0, Rule_DefaultOptions().apply {
                port = listOf(53)
                action = "hijack-dns"
            })
            val destinationStrategy = genDomainStrategy(DataStore.resolveDestination)
            if (!destinationStrategy.isNullOrEmpty()) {
                route.rules.add(0, Rule_DefaultOptions().apply {
                    action = "resolve"
                    strategy = destinationStrategy
                })
            }
            if (needSniff) {
                route.rules.add(0, Rule_DefaultOptions().apply {
                    action = "sniff"
                    sniffer = listOf("tls", "http", "quic", "dns", "stun", "bittorrent", "dtls", "ssh", "rdp", "ntp")
                })
            }
            if (DataStore.bypassLanInCore) {
                route.rules.add(Rule_DefaultOptions().apply {
                    outbound = TAG_BYPASS
                    ip_is_private = true
                })
            }
            // block mcast
            route.rules.add(Rule_DefaultOptions().apply {
                ip_cidr = listOf("224.0.0.0/3", "ff00::/8")
                source_ip_cidr = listOf("224.0.0.0/3", "ff00::/8")
                action = "reject"
            })
            // FakeDNS obj
            if (useFakeDns) {
                dns.servers.add(SingBoxOptions.DNSServerOptions().apply {
                    type = "fakeip"
                    tag = "dns-fake"
                    inet4_range = "198.18.0.0/15"
                    inet6_range = "fc00::/18"
                })
                dns.rules.add(DNSRule_DefaultOptions().apply {
                    inbound = listOf("tun-in")
                    query_type = listOf("A", "AAAA")
                    server = "dns-fake"
                    disable_cache = true
                })
            }
            // force bypass (always top DNS rule)
            if (domainListDNSDirectForce.isNotEmpty()) {
                dns.rules.add(0, DNSRule_DefaultOptions().apply {
                    makeSingBoxRule(domainListDNSDirectForce.toHashSet().toList())
                    server = "dns-direct"
                })
            }
            // FakeIP exclude filter rules
            if (useFakeDns && DataStore.fakeDnsExclude.isNotBlank()) {
                val fakeExcludes = DataStore.fakeDnsExclude.listByLineOrComma()
                val (remoteExcludes, directExcludes) = fakeExcludes.partition { it.startsWith("remote:") }
                if (directExcludes.isNotEmpty()) {
                    dns.rules.add(0, DNSRule_DefaultOptions().apply {
                        makeSingBoxRule(directExcludes.map { it.removePrefix("direct:") })
                        server = "dns-direct"
                    })
                }
                if (remoteExcludes.isNotEmpty()) {
                    dns.rules.add(0, DNSRule_DefaultOptions().apply {
                        makeSingBoxRule(remoteExcludes.map { it.removePrefix("remote:") })
                        server = "dns-remote"
                    })
                }
            }
        }

        val endpointTypes = arrayOf("wireguard", "masque-client", "openvpn-client", "openconnect", "ikev2-client", "tailscale")
        val (epList, obList) = outbounds.partition {
            it is SingBoxOptions.Endpoint ||
            endpointTypes.contains((it as? Outbound)?.type) ||
            endpointTypes.contains(it._hack_config_map["type"])
        }
        if (epList.isNotEmpty()) {
            // Do not set on_demand=true when forTest=true (matches HUSI: on_demand fails fast before endpoint is ready)
            if (!forTest && buildSelector) {
                val activeTag = tagMap[proxy.id]
                val activeChainTags = mutableSetOf<String>()
                if (activeTag != null) {
                    activeChainTags.add(activeTag)
                    val outboundsByTag = outbounds.associateBy {
                        (it as? Outbound)?.tag ?: it._hack_config_map["tag"] as? String
                    }
                    val queue = ArrayDeque<String>()
                    queue.add(activeTag)
                    while (queue.isNotEmpty()) {
                        val cur = outboundsByTag[queue.removeFirst()] ?: continue
                        val detour = cur._hack_config_map["detour"] as? String
                        if (!detour.isNullOrEmpty() && activeChainTags.add(detour)) {
                            queue.add(detour)
                        }
                    }
                }
                for (ep in epList) {
                    val epTag = (ep as? Outbound)?.tag ?: ep._hack_config_map["tag"] as? String
                    if (epTag != null && epTag !in activeChainTags) {
                        ep._hack_config_map["on_demand"] = true
                    }
                }
            }
            endpoints = epList.toMutableList()
        }
        outbounds = obList.toMutableList()

        // Services: OOM killer & Native Dashboard (sing-box API)
        val serviceList = mutableListOf<SingBoxOptions.SingBoxOption>()
        serviceList.add(SingBoxOptions.Service_OOMKillerOptions().apply {
            type = "oom-killer"
        })
        services = serviceList

        if (!forTest) _hack_custom_config = DataStore.globalCustomConfig
    }.let {
        val configMap = it.asMap()
        if (!forTest && DataStore.enableNativeDashboard) {
            val preferredPort = if (DataStore.nativeDashboardPort > 0) DataStore.nativeDashboardPort else 9095
            val exclude = buildSet {
                if (selectedClashPort > 0) add(selectedClashPort)
                if (DataStore.mixedPort > 0) add(DataStore.mixedPort)
            }
            val port = pickAvailableLocalTcpPort(preferredPort, excludePorts = exclude)
            if (port > 0) {
                DataStore.activeDashboardPort = port
                if (port != preferredPort) {
                    Logs.w("Port 127.0.0.1:$preferredPort is already in use; using 127.0.0.1:$port for native dashboard API")
                }
                val apiService = mapOf(
                    "type" to "api",
                    "listen" to "127.0.0.1",
                    "listen_port" to port,
                    "access_control_allow_origin" to listOf("*"),
                    "access_control_allow_private_network" to true
                )
                @Suppress("UNCHECKED_CAST")
                val currentServices = (configMap["services"] as? MutableList<Any>) ?: mutableListOf()
                currentServices.add(apiService)
                configMap["services"] = currentServices
            } else {
                DataStore.activeDashboardPort = 0
                Logs.w("No available local port for native dashboard API; skipping to allow VPN startup")
            }
        }
        Util.mergeJSON(configMap, proxy.requireBean().customConfigJson)
        ConfigBuildResult(
            gson.toJson(configMap),
            externalIndexMap,
            proxy.id,
            trafficMap,
            tagMap,
            if (buildSelector) group.id else -1L,
            proxy.type == ProxyEntity.TYPE_PROXY_SET
        )
    }

}

internal enum class RouteActionApplyResult {
    APPLIED,
    EMPTY_MATCHERS,
    MISSING_OUTBOUND,
    EMPTY_ROUTE_OPTIONS,
}

internal fun applyRouteRuleAction(
    rule: RuleEntity,
    ruleObj: Rule_DefaultOptions,
    resolvedOutbound: String,
): RouteActionApplyResult {
    val effectiveAction = rule.effectiveAction()
    val hasMatchersOrCustom = !ruleObj.checkEmpty()

    return when (effectiveAction) {
        RuleEntity.ACTION_ROUTE -> {
            if (!hasMatchersOrCustom) return RouteActionApplyResult.EMPTY_MATCHERS
            if (resolvedOutbound.isBlank()) return RouteActionApplyResult.MISSING_OUTBOUND
            if (resolvedOutbound == TAG_BLOCK) {
                ruleObj.outbound = null
                ruleObj.action = RuleEntity.ACTION_REJECT
                if (rule.rejectMethod.isNotBlank()) {
                    ruleObj.method = rule.rejectMethod
                }
            } else {
                ruleObj.outbound = resolvedOutbound
            }
            RouteActionApplyResult.APPLIED
        }

        RuleEntity.ACTION_REJECT -> {
            if (!hasMatchersOrCustom) return RouteActionApplyResult.EMPTY_MATCHERS
            ruleObj.outbound = null
            ruleObj.action = RuleEntity.ACTION_REJECT
            if (rule.rejectMethod.isNotBlank()) {
                ruleObj.method = rule.rejectMethod
            }
            RouteActionApplyResult.APPLIED
        }

        RuleEntity.ACTION_HIJACK_DNS -> {
            if (!hasMatchersOrCustom) return RouteActionApplyResult.EMPTY_MATCHERS
            ruleObj.outbound = null
            ruleObj.action = RuleEntity.ACTION_HIJACK_DNS
            RouteActionApplyResult.APPLIED
        }

        RuleEntity.ACTION_ROUTE_OPTIONS -> {
            val hasCustom = !ruleObj._hack_custom_config.isNullOrBlank()
            if (!rule.hasRouteOptions() && !hasCustom) {
                return RouteActionApplyResult.EMPTY_ROUTE_OPTIONS
            }
            ruleObj.outbound = null
            ruleObj.action = RuleEntity.ACTION_ROUTE_OPTIONS
            ruleObj.override_address = rule.overrideAddress.trim().takeIf { it.isNotBlank() }
            ruleObj.override_port = rule.overridePort.takeIf { it in 1..65535 }
            if (rule.tlsFragment) {
                ruleObj.tls_fragment = true
                ruleObj.tls_fragment_fallback_delay = rule.tlsFragmentFallbackDelay.trim().takeIf { it.isNotBlank() }
            } else if (rule.tlsRecordFragment) {
                ruleObj.tls_record_fragment = true
            }
            RouteActionApplyResult.APPLIED
        }

        RuleEntity.ACTION_SNIFF -> {
            ruleObj.outbound = null
            ruleObj.action = RuleEntity.ACTION_SNIFF
            ruleObj.sniffer = rule.sniffers.filter { it.isNotBlank() }.sorted().takeIf { it.isNotEmpty() }
            ruleObj.timeout = rule.sniffTimeout.trim().takeIf { it.isNotBlank() }
            RouteActionApplyResult.APPLIED
        }

        RuleEntity.ACTION_RESOLVE -> {
            ruleObj.outbound = null
            ruleObj.action = RuleEntity.ACTION_RESOLVE
            ruleObj.strategy = rule.resolveStrategy.trim().takeIf { it.isNotBlank() }
            if (rule.resolveDisableCache) {
                ruleObj.disable_cache = true
            }
            ruleObj.rewrite_ttl = rule.resolveRewriteTTL.takeIf { it >= 0 }
            ruleObj.client_subnet = rule.resolveClientSubnet.trim().takeIf { it.isNotBlank() }
            RouteActionApplyResult.APPLIED
        }

        else -> {
            if (!hasMatchersOrCustom) return RouteActionApplyResult.EMPTY_MATCHERS
            ruleObj.outbound = null
            ruleObj.action = effectiveAction
            RouteActionApplyResult.APPLIED
        }
    }
}

internal fun isLocalTcpPortAvailable(port: Int, bindHost: String = "127.0.0.1"): Boolean {
    if (port !in 1..65535) return false
    return try {
        java.net.ServerSocket().use { socket ->
            socket.reuseAddress = false
            socket.bind(java.net.InetSocketAddress(bindHost, port))
            true
        }
    } catch (_: Exception) {
        false
    }
}

internal fun pickAvailableLocalTcpPort(
    preferredPort: Int,
    bindHost: String = "127.0.0.1",
    excludePorts: Set<Int> = emptySet(),
): Int {
    if (preferredPort in 1..65535 && preferredPort !in excludePorts && isLocalTcpPortAvailable(preferredPort, bindHost)) {
        return preferredPort
    }
    for (offset in 1..16) {
        val candidate = preferredPort + offset
        if (candidate in 1..65535 && candidate !in excludePorts && isLocalTcpPortAvailable(candidate, bindHost)) {
            return candidate
        }
    }
    return try {
        java.net.ServerSocket().use { socket ->
            socket.reuseAddress = true
            socket.bind(java.net.InetSocketAddress(bindHost, 0))
            val assigned = socket.localPort
            if (assigned > 0 && assigned !in excludePorts) assigned else 0
        }
    } catch (_: Exception) {
        0
    }
}
