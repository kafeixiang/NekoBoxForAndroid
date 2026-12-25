package io.nekohasekai.sagernet.utils

import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProfileManager
import io.nekohasekai.sagernet.database.ProxyEntity
import java.util.concurrent.ConcurrentHashMap

object OutboundNameResolver {
    private val tagCache = ConcurrentHashMap<String, Pair<String, String>>()

    fun resolve(tag: String): Pair<String, String> {
        if (tag.isBlank()) return "" to ""
        val cached = tagCache[tag]
        if (cached != null) return cached

        // Check for tag = "g-13", "13", or "prefix-13"
        val id = when {
            tag.startsWith("g-") -> tag.removePrefix("g-").toLongOrNull()
            tag.contains('-') -> tag.substringAfterLast('-').toLongOrNull()
            else -> tag.toLongOrNull()
        }

        if (id != null && id > 0) {
            try {
                val profile = ProfileManager.getProfile(id)
                if (profile != null) {
                    val name = profile.displayName()
                    val type = getProtocolTypeName(profile)
                    val res = name to type
                    tagCache[tag] = res
                    return res
                }
            } catch (_: Exception) {}
        }

        // Special tag: "proxy"
        if (tag.equals("proxy", ignoreCase = true)) {
            val selectedId = DataStore.selectedProxy
            if (selectedId > 0) {
                try {
                    val profile = ProfileManager.getProfile(selectedId)
                    if (profile != null) {
                        val res = profile.displayName() to getProtocolTypeName(profile)
                        tagCache[tag] = res
                        return res
                    }
                } catch (_: Exception) {}
            }
            return "代理" to "Proxy"
        }

        // Special tag: "direct"
        if (tag.equals("direct", ignoreCase = true)) {
            return "直连" to "Direct"
        }

        // Special tag: "block"
        if (tag.equals("block", ignoreCase = true)) {
            return "阻止" to "Block"
        }

        // Special tag: "dns-out"
        if (tag.equals("dns-out", ignoreCase = true)) {
            return "DNS" to "DNS"
        }

        val res = tag to "节点"
        tagCache[tag] = res
        return res
    }

    private fun getProtocolTypeName(profile: ProxyEntity): String {
        return try {
            when (profile.type) {
                0 -> "SOCKS"
                1 -> "HTTP"
                2 -> "SS"
                3 -> "SSR"
                4 -> "VMess"
                5 -> "Trojan"
                14 -> "VLESS"
                15 -> "Hysteria"
                16 -> "Hysteria2"
                17 -> "TUIC"
                18 -> "WireGuard"
                20 -> "SSH"
                ProxyEntity.TYPE_TAILSCALE -> "Tailscale"
                ProxyEntity.TYPE_OPENCONNECT -> "OpenConnect"
                ProxyEntity.TYPE_OPENVPN -> "OpenVPN"
                ProxyEntity.TYPE_IKEV2 -> "IKEv2"
                ProxyEntity.TYPE_SSTP -> "SSTP"
                ProxyEntity.TYPE_NETBIRD -> "NetBird"
                ProxyEntity.TYPE_MASQUE -> "MASQUE"
                ProxyEntity.TYPE_TAILCAT -> "Tailcat"
                else -> "Proxy"
            }
        } catch (_: Exception) {
            "Proxy"
        }
    }

    fun getDisplayName(tag: String): String = resolve(tag).first
    fun getProtocolType(tag: String): String = resolve(tag).second

    fun clear() {
        tagCache.clear()
    }
}
