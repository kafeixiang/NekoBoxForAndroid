package io.nekohasekai.sagernet

const val CONNECTION_TEST_URL = "http://cp.cloudflare.com/"

object Key {

    const val DB_PUBLIC = "configuration.db"
    const val DB_PROFILE = "sager_net.db"

    const val PERSIST_ACROSS_REBOOT = "isAutoConnect"

    const val APP_EXPERT = "isExpert"
    const val APP_THEME = "appTheme"
    const val NIGHT_THEME = "nightTheme"
    const val SERVICE_MODE = "serviceMode"
    const val MODE_VPN = "vpn"
    const val MODE_PROXY = "proxy"

    const val GLOBAL_CUSTOM_CONFIG = "globalCustomConfig"

    const val REMOTE_DNS = "remoteDns"
    const val DIRECT_DNS = "directDns"
    const val ENABLE_DNS_ROUTING = "enableDnsRouting"
    const val ENABLE_FAKEDNS = "enableFakeDns"

    const val IPV6_MODE = "ipv6Mode"

    const val PROXY_APPS = "proxyApps"
    const val BYPASS_MODE = "bypassMode"
    const val INDIVIDUAL = "individual"
    const val METERED_NETWORK = "meteredNetwork"

    const val TRAFFIC_SNIFFING = "trafficSniffing"
    const val RESOLVE_DESTINATION = "resolveDestination"

    const val BYPASS_LAN = "bypassLan"
    const val BYPASS_LAN_IN_CORE = "bypassLanInCore"

    const val MIXED_PORT = "mixedPort"
    const val ALLOW_ACCESS = "allowAccess"
    const val SPEED_INTERVAL = "speedInterval"
    const val SHOW_DIRECT_SPEED = "showDirectSpeed"

    const val APPEND_HTTP_PROXY = "appendHttpProxy"

    const val CONNECTION_TEST_URL = "connectionTestURL"

    const val NETWORK_CHANGE_RESET_CONNECTIONS = "networkChangeResetConnections"
    const val WAKE_RESET_CONNECTIONS = "wakeResetConnections"
    const val RULES_PROVIDER = "rulesProvider"
    const val RULES_GEOSITE_URL = "rulesGeositeUrl"
    const val RULES_GEOIP_URL = "rulesGeoipUrl"
    const val LOG_LEVEL = "logLevel"
    const val LOG_BUF_SIZE = "logBufSize"
    const val MTU = "mtu"
    const val ALWAYS_SHOW_ADDRESS = "alwaysShowAddress"

    // Protocol Settings
    const val GLOBAL_ALLOW_INSECURE = "globalAllowInsecure"
    const val PROVIDER_NAIVE = "providerNaive"
    const val PROVIDER_HYSTERIA = "providerHysteria"
    const val PROVIDER_MIERU = "providerMieru"

    const val ACQUIRE_WAKE_LOCK = "acquireWakeLock"
    const val HIDE_FROM_RECENT_APPS = "hideFromRecentApps"
    const val SHOW_BOTTOM_BAR = "showBottomBar"
    const val CONFIRM_PROFILE_DELETE = "confirmProfileDelete"
    const val GROUP_LAYOUT_MODE = "groupLayoutMode"

    const val ALLOW_INSECURE_ON_REQUEST = "allowInsecureOnRequest"

    const val TUN_IMPLEMENTATION = "tunImplementation"
    const val PROFILE_TRAFFIC_STATISTICS = "profileTrafficStatistics"

    const val PROFILE_DIRTY = "profileDirty"
    const val PROFILE_ID = "profileId"
    const val PROFILE_NAME = "profileName"
    const val PROFILE_GROUP = "profileGroup"
    const val PROFILE_CURRENT = "profileCurrent"

    const val SERVER_ADDRESS = "serverAddress"
    const val SERVER_PORT = "serverPort"
    const val SERVER_USERNAME = "serverUsername"
    const val SERVER_PASSWORD = "serverPassword"
    const val SERVER_METHOD = "serverMethod"
    const val SERVER_PASSWORD1 = "serverPassword1"

    const val PROTOCOL_VERSION = "protocolVersion"

    const val SERVER_PROTOCOL = "serverProtocol"
    const val SERVER_OBFS = "serverObfs"

    const val SERVER_PROTOCOL_PARAM = "serverProtocolParam"
    const val SERVER_OBFS_PARAM = "serverObfsParam"

    const val SERVER_NETWORK = "serverNetwork"
    const val SERVER_HOST = "serverHost"
    const val SERVER_PATH = "serverPath"
    const val SERVER_SNI = "serverSNI"
    const val SERVER_ENCRYPTION = "serverEncryption"
    const val SERVER_ALPN = "serverALPN"
    const val SERVER_CERTIFICATES = "serverCertificates"
    const val SERVER_UTLS_FINGERPRINT = "serverUtlsFingerprint"
    const val SERVER_MTU = "serverMTU"

    const val SERVER_CONFIG = "serverConfig"
    const val SERVER_CUSTOM = "serverCustom"
    const val SERVER_CUSTOM_OUTBOUND = "serverCustomOutbound"

    const val SERVER_SECURITY_CATEGORY = "serverSecurityCategory"
    const val SERVER_TLS_CAMOUFLAGE_CATEGORY = "serverTlsCamouflageCategory"
    const val SERVER_ECH_CATEORY = "serverECHCategory"
    const val SERVER_WS_CATEGORY = "serverWsCategory"
    const val SERVER_SS_CATEGORY = "serverSsCategory"
    const val SERVER_HEADERS = "serverHeaders"
    const val SERVER_ALLOW_INSECURE = "serverAllowInsecure"
    const val SERVER_QUIC = "serverQuic"
    const val SERVER_HEALTH_CHECK = "serverHealthCheck"

    const val SERVER_AUTH_TYPE = "serverAuthType"
    const val SERVER_UPLOAD_SPEED = "serverUploadSpeed"
    const val SERVER_DOWNLOAD_SPEED = "serverDownloadSpeed"
    const val SERVER_STREAM_RECEIVE_WINDOW = "serverStreamReceiveWindow"
    const val SERVER_CONNECTION_RECEIVE_WINDOW = "serverConnectionReceiveWindow"
    const val SERVER_DISABLE_MTU_DISCOVERY = "serverDisableMtuDiscovery"
    const val SERVER_HOP_INTERVAL = "hopInterval"
    const val SERVER_HOP_INTERVAL_MAX = "hopIntervalMax"

    const val SERVER_PRIVATE_KEY = "serverPrivateKey"
    const val SERVER_INSECURE_CONCURRENCY = "serverInsecureConcurrency"

    const val SERVER_UDP_RELAY_MODE = "serverUDPRelayMode"
    const val SERVER_CONGESTION_CONTROLLER = "serverCongestionController"
    const val SERVER_DISABLE_SNI = "serverDisableSNI"
    const val SERVER_REDUCE_RTT = "serverReduceRTT"
    const val SERVER_UDP_OVER_STREAM = "serverUDPOverStream"
    const val SERVER_TUIC_HEARTBEAT = "serverTuicHeartbeat"
    const val SERVER_SUNNY_QUIC = "serverSunnyQuic"

    const val SERVER_USER_ID = "serverUserId"
    const val SERVER_PINNED_CERT_CHAIN_SHA256 = "serverPinnedCertChainSha256"
    const val SERVER_HYSTERIA_BBR_PROFILE = "serverHysteriaBbrProfile"
    const val SERVER_HYSTERIA_DISABLE_CHROME_PARROT = "serverHysteriaDisableChromeParrot"
    const val SERVER_HYSTERIA_BRUTAL_DEBUG = "serverHysteriaBrutalDebug"
    const val SERVER_HYSTERIA_OBFS_TYPE = "serverHysteriaObfsType"
    const val SERVER_HYSTERIA_GECKO_MIN = "serverHysteriaGeckoMin"
    const val SERVER_HYSTERIA_GECKO_MAX = "serverHysteriaGeckoMax"
    const val SERVER_MUX = "serverMux"
    const val SERVER_MUX_CONCURRENCY = "serverMuxConcurrency"
    const val SERVER_TCP_FAST_OPEN = "serverTcpFastOpen"
    const val SERVER_QUIC_CONGESTION_CONTROL = "serverQuicCongestionControl"
    const val SERVER_CERT_PUBLIC_KEY_SHA256 = "serverCertPublicKeySha256"
    const val SERVER_TLS_FRAGMENT = "serverTlsFragment"
    const val SERVER_TLS_FRAGMENT_FALLBACK_DELAY = "serverTlsFragmentFallbackDelay"
    const val SERVER_HYSTERIA_REALM_ENABLED = "serverHysteriaRealmEnabled"
    const val SERVER_HYSTERIA_REALM_SERVER_URL = "serverHysteriaRealmServerURL"
    const val SERVER_HYSTERIA_REALM_TOKEN = "serverHysteriaRealmToken"
    const val SERVER_HYSTERIA_REALM_ID = "serverHysteriaRealmId"
    const val SERVER_HYSTERIA_REALM_STUN_SERVERS = "serverHysteriaRealmStunServers"
    const val SERVER_HYSTERIA_REALM_IP_VERSION = "serverHysteriaRealmIPVersion"
    const val SERVER_HYSTERIA_REALM_PORT_MAPPING = "serverHysteriaRealmPortMapping"
    const val SERVER_HYSTERIA_REALM_PORT_MAPPING_TIMEOUT = "serverHysteriaRealmPortMappingTimeout"
    const val SERVER_HYSTERIA_REALM_PORT_MAPPING_LIFETIME = "serverHysteriaRealmPortMappingLifetime"

    const val SERVER_MANAGEMENT = "serverManagement"
    const val SERVER_INTERRUPT_EXIST_CONNECTIONS = "serverInterruptExistConnections"
    const val SERVER_TEST_URL = "serverTestURL"
    const val SERVER_TEST_INTERVAL = "serverTestInterval"
    const val SERVER_IDLE_TIMEOUT = "serverIdleTimeout"
    const val SERVER_TOLERANCE = "serverTolerance"
    const val SERVER_TYPE = "serverType"
    const val SERVER_GROUP = "serverGroup"
    const val SERVER_GROUP_FILTER_NOT_REGEX = "serverGroupFilterNotRegex"
    const val SERVER_PROXIES = "serverProxies"

    const val ROUTE_NAME = "routeName"
    const val ROUTE_DOMAIN = "routeDomain"
    const val ROUTE_IP = "routeIP"
    const val ROUTE_PORT = "routePort"
    const val ROUTE_SOURCE_PORT = "routeSourcePort"
    const val ROUTE_NETWORK = "routeNetwork"
    const val ROUTE_SOURCE = "routeSource"
    const val ROUTE_PROTOCOL = "routeProtocol"
    const val ROUTE_RULESET = "routeRuleSet"
    const val ROUTE_INVERT = "routeInvert"
    const val ROUTE_IP_IS_PRIVATE = "routeIpIsPrivate"
    const val ROUTE_SOURCE_IP_IS_PRIVATE = "routeSourceIpIsPrivate"
    const val ROUTE_NETWORK_TYPE = "routeNetworkType"
    const val ROUTE_WIFI_SSID = "routeWifiSSID"
    const val ROUTE_WIFI_BSSID = "routeWifiBSSID"
    const val ROUTE_GATEWAY_MAC_ADDRESS = "routeGatewayMacAddress"
    const val ROUTE_RULESET_MATCH_SOURCE = "routeRuleSetMatchSource"
    const val ROUTE_REJECT_METHOD = "routeRejectMethod"
    const val ROUTE_REJECT_NO_DROP = "routeRejectNoDrop"
    const val ROUTE_ACTION = "routeAction"
    const val ROUTE_OVERRIDE_ADDRESS = "routeOverrideAddress"
    const val ROUTE_OVERRIDE_PORT = "routeOverridePort"
    const val ROUTE_NETWORK_STRATEGY = "routeNetworkStrategy"
    const val ROUTE_FALLBACK_DELAY = "routeFallbackDelay"
    const val ROUTE_UDP_DISABLE_DOMAIN_UNMAPPING = "routeUdpDisableDomainUnmapping"
    const val ROUTE_UDP_CONNECT = "routeUdpConnect"
    const val ROUTE_UDP_TIMEOUT = "routeUdpTimeout"
    const val ROUTE_TLS_FRAGMENT = "routeTlsFragment"
    const val ROUTE_TLS_FRAGMENT_METHOD = "routeTlsFragmentMethod"
    const val ROUTE_TLS_FRAGMENT_FALLBACK_DELAY = "routeTlsFragmentFallbackDelay"
    const val ROUTE_TLS_RECORD_FRAGMENT = "routeTlsRecordFragment"
    const val ROUTE_SNIFF_TIMEOUT = "routeSniffTimeout"
    const val ROUTE_SNIFFERS = "routeSniffers"
    const val ROUTE_RESOLVE_SERVER = "routeResolveServer"
    const val ROUTE_RESOLVE_ROUTE_ONLY = "routeResolveRouteOnly"
    const val ROUTE_RESOLVE_STRATEGY = "routeResolveStrategy"
    const val ROUTE_RESOLVE_TIMEOUT = "routeResolveTimeout"
    const val ROUTE_RESOLVE_DISABLE_CACHE = "routeResolveDisableCache"
    const val ROUTE_RESOLVE_DISABLE_OPTIMISTIC_CACHE = "routeResolveDisableOptimisticCache"
    const val ROUTE_RESOLVE_REWRITE_TTL = "routeResolveRewriteTTL"
    const val ROUTE_RESOLVE_CLIENT_SUBNET = "routeResolveClientSubnet"
    const val ROUTE_IP_VERSION = "routeIpVersion"
    const val ROUTE_CLIENT = "routeClient"
    const val ROUTE_NETWORK_IS_EXPENSIVE = "routeNetworkIsExpensive"
    const val ROUTE_NETWORK_IS_CONSTRAINED = "routeNetworkIsConstrained"
    const val ROUTE_TCP_PREFIX = "routeTcpPrefix"
    const val ROUTE_CLASH_MODE = "routeClashMode"
    const val ROUTE_OUTBOUND = "routeOutbound"
    const val ROUTE_PACKAGES = "routePackages"

    const val ENABLE_TLS_FRAGMENT = "enableTLSFragment"
    const val TLS_RECORD_FRAGMENT = "tlsRecordFragment"
    const val OVERRIDE_ANDROID_VPN = "overrideAndroidVpn"
    const val TCP_MULTI_PATH = "tcpMultiPath"
    const val UDP_FRAGMENT = "udpFragment"
    const val TCP_FAST_OPEN = "tcpFastOpen"

    const val STORE_CACHE_FILE = "storeCacheFile"
    const val OPTIMISTIC_DNS = "optimisticDns"
    const val FAKE_DNS_EXCLUDE = "fakeDnsExclude"
    const val DNS_CLIENT_SUBNET = "dnsClientSubnet"
    const val DNS_CACHE_CAPACITY = "dnsCacheCapacity"
    const val DNS_DISABLE_CACHE = "dnsDisableCache"
    const val DNS_DISABLE_EXPIRE = "dnsDisableExpire"
    const val DNS_INDEPENDENT_CACHE = "dnsIndependentCache"
    const val DNS_REVERSE_MAPPING = "dnsReverseMapping"

    const val STRICT_ROUTE = "strictRoute"
    const val TUN_UDP_TIMEOUT = "tunUdpTimeout"
    const val TUN_UDP_MAPPING = "tunUdpMapping"
    const val TUN_UDP_FILTERING = "tunUdpFiltering"
    const val TUN_EXCLUDE_MPTCP = "tunExcludeMptcp"
    const val ENABLE_NTP = "enableNTP"
    const val NTP_SERVER = "ntpServer"
    const val DEFAULT_NETWORK_STRATEGY = "defaultNetworkStrategy"
    const val DEFAULT_FALLBACK_DELAY = "defaultFallbackDelay"

    const val WIREGUARD_WORKERS = "wireguardWorkers"
    const val WIREGUARD_PERSISTENT_KEEPALIVE = "wireguardPersistentKeepalive"

    const val GROUP_NAME = "groupName"
    const val GROUP_TYPE = "groupType"
    const val GROUP_ORDER = "groupOrder"
    const val GROUP_IS_SELECTOR = "groupIsSelector"
    const val GROUP_FRONT_PROXY = "groupFrontProxy"
    const val GROUP_LANDING_PROXY = "groupLandingProxy"

    const val GROUP_SUBSCRIPTION = "groupSubscription"
    const val SUBSCRIPTION_LINK = "subscriptionLink"
    const val SUBSCRIPTION_FORCE_RESOLVE = "subscriptionForceResolve"
    const val SUBSCRIPTION_DEDUPLICATION = "subscriptionDeduplication"
    const val SUBSCRIPTION_UPDATE = "subscriptionUpdate"
    const val SUBSCRIPTION_UPDATE_WHEN_CONNECTED_ONLY = "subscriptionUpdateWhenConnectedOnly"
    const val SUBSCRIPTION_USER_AGENT = "subscriptionUserAgent"
    const val SUBSCRIPTION_AUTO_UPDATE = "subscriptionAutoUpdate"
    const val SUBSCRIPTION_AUTO_UPDATE_DELAY = "subscriptionAutoUpdateDelay"
    const val SUBSCRIPTION_FILTER_MODE = "subscriptionFilterMode"
    const val SUBSCRIPTION_FILTER_REGEX = "subscriptionFilterRegex"

    //

    const val APP_TLS_VERSION = "appTLSVersion"
    const val ENABLE_CLASH_API = "enableClashAPI"
    const val CLASH_MODE = "clashMode"
    const val ENABLE_NATIVE_DASHBOARD = "enableNativeDashboard"
    const val NATIVE_DASHBOARD_PORT = "nativeDashboardPort"

    const val WEBDAV_SERVER = "webdavServer"
    const val WEBDAV_USERNAME = "webdavUsername"
    const val WEBDAV_PASSWORD = "webdavPassword"
    const val WEBDAV_PATH = "webdavPath"
}

object TunImplementation {
    const val SING_TUN = 0
    const val SYSTEM = 1
    const val GVISOR = 2
    const val MIXED = 3
}

object IPv6Mode {
    const val DISABLE = 0
    const val ENABLE = 1
    const val PREFER = 2
    const val ONLY = 3
}

object ProtocolProvider {
    const val CORE = 0
    const val PLUGIN = 1
}

object GroupType {
    const val BASIC = 0
    const val SUBSCRIPTION = 1
}

object GroupOrder {
    const val ORIGIN = 0
    const val BY_NAME = 1
    const val BY_DELAY = 2
}

object SubscriptionFilterMode {
    const val DISABLED = 0
    const val INCLUDE = 1
    const val EXCLUDE = 2
}

object Action {
    const val SERVICE = "io.nekohasekai.sagernet.SERVICE"
    const val CLOSE = "io.nekohasekai.sagernet.CLOSE"
    const val RELOAD = "io.nekohasekai.sagernet.RELOAD"

    // const val SWITCH_WAKE_LOCK = "io.nekohasekai.sagernet.SWITCH_WAKELOCK"
    const val RESET_UPSTREAM_CONNECTIONS = "moe.nb4a.RESET_UPSTREAM_CONNECTIONS"
}
