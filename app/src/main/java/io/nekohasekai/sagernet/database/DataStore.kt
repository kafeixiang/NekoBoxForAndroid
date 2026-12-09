package io.nekohasekai.sagernet.database

import android.os.Binder
import androidx.preference.PreferenceDataStore
import io.nekohasekai.sagernet.CONNECTION_TEST_URL
import io.nekohasekai.sagernet.GroupType
import io.nekohasekai.sagernet.IPv6Mode
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.ProtocolProvider
import io.nekohasekai.sagernet.TunImplementation
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.VpnService
import io.nekohasekai.sagernet.database.preference.OnPreferenceDataStoreChangeListener
import io.nekohasekai.sagernet.database.preference.PublicDatabase
import io.nekohasekai.sagernet.database.preference.RoomPreferenceDataStore
import io.nekohasekai.sagernet.ktx.boolean
import io.nekohasekai.sagernet.ktx.int
import io.nekohasekai.sagernet.ktx.long
import io.nekohasekai.sagernet.ktx.parsePort
import io.nekohasekai.sagernet.ktx.string
import io.nekohasekai.sagernet.ktx.stringSet
import io.nekohasekai.sagernet.ktx.stringToInt
import io.nekohasekai.sagernet.ktx.stringToIntIfExists
import io.nekohasekai.sagernet.ktx.stringToLong
import moe.matsuri.nb4a.TempDatabase

object DataStore : OnPreferenceDataStoreChangeListener {

    // share service state in main & bg process
    @Volatile
    var serviceState = BaseService.State.Idle

    val configurationStore = RoomPreferenceDataStore(PublicDatabase.kvPairDao)
    val profileCacheStore = RoomPreferenceDataStore(TempDatabase.profileCacheDao)

    // last used, but may not be running
    var currentProfile by configurationStore.long(Key.PROFILE_CURRENT)

    var selectedProxy by configurationStore.long(Key.PROFILE_ID)
    var selectedGroup by configurationStore.long(Key.PROFILE_GROUP) { currentGroupId() } // "ungrouped" group id = 1

    // only in bg process
    var vpnService: VpnService? = null
    var baseService: BaseService.Interface? = null

    // main

    var runningTest = false

    fun currentGroupId(): Long {
        val currentSelected = configurationStore.getLong(Key.PROFILE_GROUP, -1)
        if (currentSelected > 0L) return currentSelected
        val groups = SagerDatabase.groupDao.allGroups()
        if (groups.isNotEmpty()) {
            val groupId = groups[0].id
            selectedGroup = groupId
            return groupId
        }
        val groupId = SagerDatabase.groupDao.createGroup(ProxyGroup(ungrouped = true))
        selectedGroup = groupId
        return groupId
    }

    fun currentGroup(): ProxyGroup {
        var group: ProxyGroup? = null
        val currentSelected = configurationStore.getLong(Key.PROFILE_GROUP, -1)
        if (currentSelected > 0L) {
            group = SagerDatabase.groupDao.getById(currentSelected)
        }
        if (group != null) return group
        val groups = SagerDatabase.groupDao.allGroups()
        if (groups.isEmpty()) {
            group = ProxyGroup(ungrouped = true).apply {
                id = SagerDatabase.groupDao.createGroup(this)
            }
        } else {
            group = groups[0]
        }
        selectedGroup = group.id
        return group
    }

    fun selectedGroupForImport(): Long {
        val current = currentGroup()
        if (current.type == GroupType.BASIC) return current.id
        val groups = SagerDatabase.groupDao.allGroups()
        return groups.find { it.type == GroupType.BASIC }!!.id
    }

    var appTLSVersion by configurationStore.string(Key.APP_TLS_VERSION)
    var enableClashAPI by configurationStore.boolean(Key.ENABLE_CLASH_API)
    var clashMode by configurationStore.string(Key.CLASH_MODE) { "Rule" }
    var showBottomBar by configurationStore.boolean(Key.SHOW_BOTTOM_BAR)
    var confirmProfileDelete by configurationStore.boolean(Key.CONFIRM_PROFILE_DELETE) { true }
    var groupLayoutMode by configurationStore.stringToInt(Key.GROUP_LAYOUT_MODE) { 0 }

    var allowInsecureOnRequest by configurationStore.boolean(Key.ALLOW_INSECURE_ON_REQUEST)
    var networkChangeResetConnections by configurationStore.boolean(Key.NETWORK_CHANGE_RESET_CONNECTIONS) { true }
    var wakeResetConnections by configurationStore.boolean(Key.WAKE_RESET_CONNECTIONS)

    var providerNaive by configurationStore.stringToInt(Key.PROVIDER_NAIVE) { ProtocolProvider.CORE }
    var providerHysteria by configurationStore.stringToInt(Key.PROVIDER_HYSTERIA) { ProtocolProvider.CORE }
    var providerMieru by configurationStore.stringToInt(Key.PROVIDER_MIERU) { ProtocolProvider.CORE }

    //

    var isExpert by configurationStore.boolean(Key.APP_EXPERT)
    var appTheme by configurationStore.int(Key.APP_THEME)
    var nightTheme by configurationStore.stringToInt(Key.NIGHT_THEME)
    var serviceMode by configurationStore.string(Key.SERVICE_MODE) { Key.MODE_VPN }

    var trafficSniffing by configurationStore.stringToInt(Key.TRAFFIC_SNIFFING) { 1 }
    var resolveDestination by configurationStore.boolean(Key.RESOLVE_DESTINATION)

    var mtu by configurationStore.stringToInt(Key.MTU) { 9000 }

    var bypassLan by configurationStore.boolean(Key.BYPASS_LAN)
    var bypassLanInCore by configurationStore.boolean(Key.BYPASS_LAN_IN_CORE)

    var allowAccess by configurationStore.boolean(Key.ALLOW_ACCESS)
    var speedInterval by configurationStore.stringToInt(Key.SPEED_INTERVAL)
    var showGroupInNotification by configurationStore.boolean("showGroupInNotification")

    var globalCustomConfig by configurationStore.string(Key.GLOBAL_CUSTOM_CONFIG) { "" }

    var remoteDns by configurationStore.string(Key.REMOTE_DNS) { "https://dns.google/dns-query" }
    var directDns by configurationStore.string(Key.DIRECT_DNS) { "https://223.5.5.5/dns-query" }
    var enableDnsRouting by configurationStore.boolean(Key.ENABLE_DNS_ROUTING) { true }
    var enableFakeDns by configurationStore.boolean(Key.ENABLE_FAKEDNS) { true }

    var rulesProvider by configurationStore.stringToInt(Key.RULES_PROVIDER)
    var rulesGeositeUrl by configurationStore.string(Key.RULES_GEOSITE_URL) { "https://github.com/SagerNet/sing-geosite/releases/latest/download/geosite.db" }
    var rulesGeoipUrl by configurationStore.string(Key.RULES_GEOIP_URL) { "https://github.com/SagerNet/sing-geoip/releases/latest/download/geoip.db" }
    var logLevel by configurationStore.stringToInt(Key.LOG_LEVEL)
    var logBufSize by configurationStore.int(Key.LOG_BUF_SIZE) { 0 }
    var acquireWakeLock by configurationStore.boolean(Key.ACQUIRE_WAKE_LOCK)
    var hideFromRecentApps by configurationStore.boolean(Key.HIDE_FROM_RECENT_APPS)

    // hopefully hashCode = mHandle doesn't change, currently this is true from KitKat to Nougat
    private val userIndex by lazy { Binder.getCallingUserHandle().hashCode() }
    var mixedPort: Int
        get() = getLocalPort(Key.MIXED_PORT, 2080)
        set(value) = saveLocalPort(Key.MIXED_PORT, value)

    fun initGlobal() {
        if (configurationStore.getString(Key.MIXED_PORT) == null) {
            mixedPort = mixedPort
        }
    }


    private fun getLocalPort(key: String, default: Int): Int {
        return parsePort(configurationStore.getString(key), default + userIndex)
    }

    private fun saveLocalPort(key: String, value: Int) {
        configurationStore.putString(key, "$value")
    }

    var ipv6Mode by configurationStore.stringToInt(Key.IPV6_MODE) { IPv6Mode.DISABLE }

    var meteredNetwork by configurationStore.boolean(Key.METERED_NETWORK)
    var proxyApps by configurationStore.boolean(Key.PROXY_APPS)
    var bypass by configurationStore.boolean(Key.BYPASS_MODE) { true }
    var individual by configurationStore.string(Key.INDIVIDUAL)
    var showDirectSpeed by configurationStore.boolean(Key.SHOW_DIRECT_SPEED) { true }

    val persistAcrossReboot by configurationStore.boolean(Key.PERSIST_ACROSS_REBOOT) { false }

    var appendHttpProxy by configurationStore.boolean(Key.APPEND_HTTP_PROXY)
    var connectionTestURL by configurationStore.string(Key.CONNECTION_TEST_URL) { CONNECTION_TEST_URL }
    var connectionTestConcurrent by configurationStore.int("connectionTestConcurrent") { 5 }
    var alwaysShowAddress by configurationStore.boolean(Key.ALWAYS_SHOW_ADDRESS)

    var tunImplementation by configurationStore.stringToInt(Key.TUN_IMPLEMENTATION) { TunImplementation.SING_TUN }
    var profileTrafficStatistics by configurationStore.boolean(Key.PROFILE_TRAFFIC_STATISTICS) { true }

    var yacdURL by configurationStore.string("yacdURL") { "http://127.0.0.1:9090/ui" }
    var enableNativeDashboard by configurationStore.boolean(Key.ENABLE_NATIVE_DASHBOARD) { true }
    var nativeDashboardPort by configurationStore.stringToInt(Key.NATIVE_DASHBOARD_PORT) { 9095 }
    var activeDashboardPort by configurationStore.int("activeDashboardPort") { 0 }
    var activeClashPort by configurationStore.int("activeClashPort") { 0 }
    var nativeDashboardURL by configurationStore.string("nativeDashboardURL") { "http://127.0.0.1:9095/#/setup?hostname=127.0.0.1&port=9095&type=sing-box" }
    var dashboardHiddenWidgets by configurationStore.string("dashboardHiddenWidgets") { "" }

    fun effectiveDashboardPort(): Int = activeDashboardPort.takeIf { it > 0 } ?: nativeDashboardPort
    fun effectiveClashPort(): Int = activeClashPort.takeIf { it > 0 } ?: 9090

    // Auto-switch timeout settings
    var enableAutoSwitchTimeout by configurationStore.boolean(Key.ENABLE_AUTO_SWITCH_TIMEOUT) { false }
    var autoSwitchTimeoutDuration by configurationStore.stringToInt(Key.AUTO_SWITCH_TIMEOUT_DURATION) { 10 }

    // protocol

    var globalAllowInsecure by configurationStore.boolean(Key.GLOBAL_ALLOW_INSECURE) { false }

    // old cache, DO NOT ADD

    var dirty by profileCacheStore.boolean(Key.PROFILE_DIRTY)
    var editingId by profileCacheStore.long(Key.PROFILE_ID)
    var editingGroup by profileCacheStore.long(Key.PROFILE_GROUP)
    var profileName by profileCacheStore.string(Key.PROFILE_NAME)
    var serverAddress by profileCacheStore.string(Key.SERVER_ADDRESS)
    var serverPort by profileCacheStore.stringToInt(Key.SERVER_PORT)
    var serverPorts by profileCacheStore.string("serverPorts")
    var serverUsername by profileCacheStore.string(Key.SERVER_USERNAME)
    var serverPassword by profileCacheStore.string(Key.SERVER_PASSWORD)
    var serverPassword1 by profileCacheStore.string(Key.SERVER_PASSWORD1)
    var serverMethod by profileCacheStore.string(Key.SERVER_METHOD)

    var sharedStorage by profileCacheStore.string("sharedStorage")

    var serverProtocol by profileCacheStore.string(Key.SERVER_PROTOCOL)
    var serverObfs by profileCacheStore.string(Key.SERVER_OBFS)
    var serverProtocolParam by profileCacheStore.string(Key.SERVER_PROTOCOL_PARAM)
    var serverObfsParam by profileCacheStore.string(Key.SERVER_OBFS_PARAM)

    var serverNetwork by profileCacheStore.string(Key.SERVER_NETWORK)
    var serverHost by profileCacheStore.string(Key.SERVER_HOST)
    var serverPath by profileCacheStore.string(Key.SERVER_PATH)
    var serverSNI by profileCacheStore.string(Key.SERVER_SNI)
    var serverEncryption by profileCacheStore.string(Key.SERVER_ENCRYPTION)
    var serverALPN by profileCacheStore.string(Key.SERVER_ALPN)
    var serverCertificates by profileCacheStore.string(Key.SERVER_CERTIFICATES)
    var serverUtlsFingerprint by profileCacheStore.string(Key.SERVER_UTLS_FINGERPRINT)
    var serverMTU by profileCacheStore.stringToInt(Key.SERVER_MTU)
    var serverHeaders by profileCacheStore.string(Key.SERVER_HEADERS)
    var serverAllowInsecure by profileCacheStore.boolean(Key.SERVER_ALLOW_INSECURE)
    var serverQuic by profileCacheStore.boolean(Key.SERVER_QUIC)
    var serverHealthCheck by profileCacheStore.boolean(Key.SERVER_HEALTH_CHECK)

    var serverAuthType by profileCacheStore.stringToInt(Key.SERVER_AUTH_TYPE)
    var serverUploadSpeed by profileCacheStore.stringToInt(Key.SERVER_UPLOAD_SPEED)
    var serverDownloadSpeed by profileCacheStore.stringToInt(Key.SERVER_DOWNLOAD_SPEED)
    var serverStreamReceiveWindow by profileCacheStore.stringToIntIfExists(Key.SERVER_STREAM_RECEIVE_WINDOW)
    var serverConnectionReceiveWindow by profileCacheStore.stringToIntIfExists(Key.SERVER_CONNECTION_RECEIVE_WINDOW)
    var serverDisableMtuDiscovery by profileCacheStore.boolean(Key.SERVER_DISABLE_MTU_DISCOVERY)
    var serverHopInterval by profileCacheStore.stringToInt(Key.SERVER_HOP_INTERVAL) { 10 }
    var serverHopIntervalMax by profileCacheStore.stringToInt(Key.SERVER_HOP_INTERVAL_MAX) { 0 }

    var protocolVersion by profileCacheStore.stringToInt(Key.PROTOCOL_VERSION) { 2 } // default is SOCKS5

    var serverProtocolInt by profileCacheStore.stringToInt(Key.SERVER_PROTOCOL)
    var serverPrivateKey by profileCacheStore.string(Key.SERVER_PRIVATE_KEY)
    var serverInsecureConcurrency by profileCacheStore.stringToInt(Key.SERVER_INSECURE_CONCURRENCY)

    var serverUDPRelayMode by profileCacheStore.string(Key.SERVER_UDP_RELAY_MODE)
    var serverCongestionController by profileCacheStore.string(Key.SERVER_CONGESTION_CONTROLLER)
    var serverDisableSNI by profileCacheStore.boolean(Key.SERVER_DISABLE_SNI)
    var serverReduceRTT by profileCacheStore.boolean(Key.SERVER_REDUCE_RTT)
    var serverUDPOverStream by profileCacheStore.boolean(Key.SERVER_UDP_OVER_STREAM)
    var serverTuicHeartbeat by profileCacheStore.stringToInt(Key.SERVER_TUIC_HEARTBEAT) { 10 }
    var serverSunnyQuic by profileCacheStore.boolean(Key.SERVER_SUNNY_QUIC)

    var serverUserId by profileCacheStore.string(Key.SERVER_USER_ID)
    var serverPinnedCertChainSha256 by profileCacheStore.string(Key.SERVER_PINNED_CERT_CHAIN_SHA256)
    var serverHysteriaBbrProfile by profileCacheStore.string(Key.SERVER_HYSTERIA_BBR_PROFILE)
    var serverHysteriaDisableChromeParrot by profileCacheStore.boolean(Key.SERVER_HYSTERIA_DISABLE_CHROME_PARROT)
    var serverHysteriaBrutalDebug by profileCacheStore.boolean(Key.SERVER_HYSTERIA_BRUTAL_DEBUG)
    var serverHysteriaObfsType by profileCacheStore.string(Key.SERVER_HYSTERIA_OBFS_TYPE)
    var serverHysteriaGeckoMin by profileCacheStore.stringToInt(Key.SERVER_HYSTERIA_GECKO_MIN) { 0 }
    var serverHysteriaGeckoMax by profileCacheStore.stringToInt(Key.SERVER_HYSTERIA_GECKO_MAX) { 0 }
    var serverMux by profileCacheStore.boolean(Key.SERVER_MUX)
    var serverMuxConcurrency by profileCacheStore.stringToInt(Key.SERVER_MUX_CONCURRENCY) { 8 }
    var serverTcpFastOpen by profileCacheStore.boolean(Key.SERVER_TCP_FAST_OPEN)
    var serverQuicCongestionControl by profileCacheStore.string(Key.SERVER_QUIC_CONGESTION_CONTROL) { "bbr" }
    var serverCertPublicKeySha256 by profileCacheStore.string(Key.SERVER_CERT_PUBLIC_KEY_SHA256)
    var serverHysteriaRealmEnabled by profileCacheStore.boolean(Key.SERVER_HYSTERIA_REALM_ENABLED)
    var serverHysteriaRealmServerURL by profileCacheStore.string(Key.SERVER_HYSTERIA_REALM_SERVER_URL)
    var serverHysteriaRealmToken by profileCacheStore.string(Key.SERVER_HYSTERIA_REALM_TOKEN)
    var serverHysteriaRealmId by profileCacheStore.string(Key.SERVER_HYSTERIA_REALM_ID)
    var serverHysteriaRealmStunServers by profileCacheStore.string(Key.SERVER_HYSTERIA_REALM_STUN_SERVERS)
    var serverHysteriaRealmIPVersion by profileCacheStore.stringToInt(Key.SERVER_HYSTERIA_REALM_IP_VERSION) { 0 }
    var serverHysteriaRealmPortMapping by profileCacheStore.boolean(Key.SERVER_HYSTERIA_REALM_PORT_MAPPING)
    var serverHysteriaRealmPortMappingTimeout by profileCacheStore.stringToInt(Key.SERVER_HYSTERIA_REALM_PORT_MAPPING_TIMEOUT) { 10 }
    var serverHysteriaRealmPortMappingLifetime by profileCacheStore.stringToInt(Key.SERVER_HYSTERIA_REALM_PORT_MAPPING_LIFETIME) { 600 }

    var routeName by profileCacheStore.string(Key.ROUTE_NAME)
    var routeDomain by profileCacheStore.string(Key.ROUTE_DOMAIN)
    var routeIP by profileCacheStore.string(Key.ROUTE_IP)
    var routePort by profileCacheStore.string(Key.ROUTE_PORT)
    var routeSourcePort by profileCacheStore.string(Key.ROUTE_SOURCE_PORT)
    var routeNetwork by profileCacheStore.string(Key.ROUTE_NETWORK)
    var routeSource by profileCacheStore.string(Key.ROUTE_SOURCE)
    var routeProtocol by profileCacheStore.string(Key.ROUTE_PROTOCOL)
    var routeRuleSet by profileCacheStore.string(Key.ROUTE_RULESET)
    var routeInvert by profileCacheStore.boolean(Key.ROUTE_INVERT)
    var routeIpIsPrivate by profileCacheStore.boolean(Key.ROUTE_IP_IS_PRIVATE)
    var routeSourceIpIsPrivate by profileCacheStore.boolean(Key.ROUTE_SOURCE_IP_IS_PRIVATE)
    var routeNetworkType by profileCacheStore.string(Key.ROUTE_NETWORK_TYPE)
    var routeWifiSSID by profileCacheStore.string(Key.ROUTE_WIFI_SSID)
    var routeWifiBSSID by profileCacheStore.string(Key.ROUTE_WIFI_BSSID)
    var routeRuleSetMatchSource by profileCacheStore.boolean(Key.ROUTE_RULESET_MATCH_SOURCE)
    var routeRejectMethod by profileCacheStore.string(Key.ROUTE_REJECT_METHOD)
    var routeRejectNoDrop by profileCacheStore.boolean(Key.ROUTE_REJECT_NO_DROP)
    var routeAction by profileCacheStore.string(Key.ROUTE_ACTION)
    var routeOverrideAddress by profileCacheStore.string(Key.ROUTE_OVERRIDE_ADDRESS)
    var routeOverridePort by profileCacheStore.stringToIntIfExists(Key.ROUTE_OVERRIDE_PORT)
    var routeNetworkStrategy by profileCacheStore.string(Key.ROUTE_NETWORK_STRATEGY)
    var routeFallbackDelay by profileCacheStore.string(Key.ROUTE_FALLBACK_DELAY)
    var routeUdpDisableDomainUnmapping by profileCacheStore.boolean(Key.ROUTE_UDP_DISABLE_DOMAIN_UNMAPPING)
    var routeUdpConnect by profileCacheStore.boolean(Key.ROUTE_UDP_CONNECT)
    var routeUdpTimeout by profileCacheStore.string(Key.ROUTE_UDP_TIMEOUT)
    var routeTlsFragment by profileCacheStore.boolean(Key.ROUTE_TLS_FRAGMENT)
    var routeTlsFragmentFallbackDelay by profileCacheStore.string(Key.ROUTE_TLS_FRAGMENT_FALLBACK_DELAY)
    var routeTlsRecordFragment by profileCacheStore.boolean(Key.ROUTE_TLS_RECORD_FRAGMENT)
    var routeSniffTimeout by profileCacheStore.string(Key.ROUTE_SNIFF_TIMEOUT)
    var routeSniffers by profileCacheStore.stringSet(Key.ROUTE_SNIFFERS)
    var routeResolveServer by profileCacheStore.string(Key.ROUTE_RESOLVE_SERVER)
    var routeResolveStrategy by profileCacheStore.string(Key.ROUTE_RESOLVE_STRATEGY)
    var routeResolveTimeout by profileCacheStore.string(Key.ROUTE_RESOLVE_TIMEOUT)
    var routeResolveDisableCache by profileCacheStore.boolean(Key.ROUTE_RESOLVE_DISABLE_CACHE)
    var routeResolveDisableOptimisticCache by profileCacheStore.boolean(Key.ROUTE_RESOLVE_DISABLE_OPTIMISTIC_CACHE)
    var routeResolveRewriteTTL by profileCacheStore.string(Key.ROUTE_RESOLVE_REWRITE_TTL)
    var routeResolveClientSubnet by profileCacheStore.string(Key.ROUTE_RESOLVE_CLIENT_SUBNET)
    var routeIpVersion by profileCacheStore.stringToInt(Key.ROUTE_IP_VERSION)
    var routeClient by profileCacheStore.string(Key.ROUTE_CLIENT)
    var routeNetworkIsExpensive by profileCacheStore.boolean(Key.ROUTE_NETWORK_IS_EXPENSIVE)
    var routeNetworkIsConstrained by profileCacheStore.boolean(Key.ROUTE_NETWORK_IS_CONSTRAINED)
    var routeTcpPrefix by profileCacheStore.string(Key.ROUTE_TCP_PREFIX)
    var routeClashMode by profileCacheStore.string(Key.ROUTE_CLASH_MODE)
    var routeOutbound by profileCacheStore.stringToInt(Key.ROUTE_OUTBOUND)
    var routeOutboundRule by profileCacheStore.long(Key.ROUTE_OUTBOUND + "Long")
    var routePackages by profileCacheStore.string(Key.ROUTE_PACKAGES)

    var frontProxy by profileCacheStore.long(Key.GROUP_FRONT_PROXY + "Long")
    var landingProxy by profileCacheStore.long(Key.GROUP_LANDING_PROXY + "Long")
    var frontProxyTmp by profileCacheStore.stringToInt(Key.GROUP_FRONT_PROXY)
    var landingProxyTmp by profileCacheStore.stringToInt(Key.GROUP_LANDING_PROXY)

    var serverConfig by profileCacheStore.string(Key.SERVER_CONFIG)
    var serverCustom by profileCacheStore.string(Key.SERVER_CUSTOM)
    var serverCustomOutbound by profileCacheStore.string(Key.SERVER_CUSTOM_OUTBOUND)

    var serverManagement by profileCacheStore.stringToInt(Key.SERVER_MANAGEMENT)
    var serverInterruptExistConnections by profileCacheStore.boolean(Key.SERVER_INTERRUPT_EXIST_CONNECTIONS) { true }
    var serverTestURL by profileCacheStore.string(Key.SERVER_TEST_URL) { CONNECTION_TEST_URL }
    var serverTestInterval by profileCacheStore.string(Key.SERVER_TEST_INTERVAL) { "3m" }
    var serverIdleTimeout by profileCacheStore.string(Key.SERVER_IDLE_TIMEOUT) { "30m" }
    var serverTolerance by profileCacheStore.stringToInt(Key.SERVER_TOLERANCE) { 50 }
    var serverType by profileCacheStore.stringToInt(Key.SERVER_TYPE)
    var serverGroup by profileCacheStore.stringToLong(Key.SERVER_GROUP)
    var serverGroupFilterNotRegex by profileCacheStore.string(Key.SERVER_GROUP_FILTER_NOT_REGEX)
    var serverProxies by profileCacheStore.string(Key.SERVER_PROXIES)

    var groupName by profileCacheStore.string(Key.GROUP_NAME)
    var groupType by profileCacheStore.stringToInt(Key.GROUP_TYPE)
    var groupOrder by profileCacheStore.stringToInt(Key.GROUP_ORDER)
    var groupIsSelector by profileCacheStore.boolean(Key.GROUP_IS_SELECTOR)

    var subscriptionLink by profileCacheStore.string(Key.SUBSCRIPTION_LINK)
    var subscriptionForceResolve by profileCacheStore.boolean(Key.SUBSCRIPTION_FORCE_RESOLVE)
    var subscriptionDeduplication by profileCacheStore.boolean(Key.SUBSCRIPTION_DEDUPLICATION)
    var subscriptionUpdateWhenConnectedOnly by profileCacheStore.boolean(Key.SUBSCRIPTION_UPDATE_WHEN_CONNECTED_ONLY)
    var subscriptionUserAgent by profileCacheStore.string(Key.SUBSCRIPTION_USER_AGENT)
    var subscriptionAutoUpdate by profileCacheStore.boolean(Key.SUBSCRIPTION_AUTO_UPDATE)
    var subscriptionAutoUpdateDelay by profileCacheStore.stringToInt(Key.SUBSCRIPTION_AUTO_UPDATE_DELAY) { 360 }
    var subscriptionFilterMode by profileCacheStore.stringToInt(Key.SUBSCRIPTION_FILTER_MODE) { 0 }
    var subscriptionFilterRegex by profileCacheStore.string(Key.SUBSCRIPTION_FILTER_REGEX)

    var rulesFirstCreate by profileCacheStore.boolean("rulesFirstCreate")

    // Retired global GUI switches (husi parity): return fixed safe defaults to avoid ghost state
    val enableTLSFragment: Boolean get() = false
    val tlsRecordFragment: Boolean get() = false
    val overrideAndroidVpn: Boolean get() = false
    val tcpMultiPath: Boolean get() = false
    val udpFragment: Boolean get() = false
    val tcpFastOpen: Boolean get() = false

    val storeCacheFile: Boolean get() = true
    var optimisticDns by configurationStore.boolean(Key.OPTIMISTIC_DNS)
    val fakeDnsExclude: String get() = ""
    val dnsClientSubnet: String get() = ""
    val dnsCacheCapacity: Int get() = 1024
    val dnsDisableCache: Boolean get() = false
    val dnsDisableExpire: Boolean get() = false
    val dnsIndependentCache: Boolean get() = false
    val dnsReverseMapping: Boolean get() = false

    val strictRoute: Boolean get() = false
    val tunUdpTimeout: Int get() = 300
    val tunUdpMapping: String get() = ""
    val tunUdpFiltering: String get() = ""
    val tunExcludeMptcp: Boolean get() = false
    var enableNTP by configurationStore.boolean(Key.ENABLE_NTP)
    var ntpServer by configurationStore.string(Key.NTP_SERVER) { "time.apple.com" }
    var defaultNetworkStrategy by configurationStore.string(Key.DEFAULT_NETWORK_STRATEGY)
    var defaultFallbackDelay by configurationStore.stringToInt(Key.DEFAULT_FALLBACK_DELAY) { 300 }

    var webdavServer: String?
        get() = configurationStore.getString("webdavServer")
        set(value) = configurationStore.putString("webdavServer", value)

    var webdavUsername: String?
        get() = configurationStore.getString("webdavUsername")
        set(value) = configurationStore.putString("webdavUsername", value)

    var webdavPassword: String?
        get() = configurationStore.getString("webdavPassword")
        set(value) = configurationStore.putString("webdavPassword", value)

    var webdavPath: String?
        get() = configurationStore.getString("webdavPath") ?: "NekoBox"  // 设置默认值
        set(value) = configurationStore.putString("webdavPath", value)

    override fun onPreferenceDataStoreChanged(store: PreferenceDataStore, key: String) {
    }
}

