package io.nekohasekai.sagernet.database

import android.content.Context
import android.content.Intent
import androidx.room.*
import com.esotericsoftware.kryo.io.ByteBufferInput
import com.esotericsoftware.kryo.io.ByteBufferOutput
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.fmt.*
import io.nekohasekai.sagernet.fmt.http.HttpBean
import io.nekohasekai.sagernet.fmt.http.toUri
import io.nekohasekai.sagernet.fmt.hysteria.*
import io.nekohasekai.sagernet.fmt.internal.ChainBean
import io.nekohasekai.sagernet.fmt.internal.ProxySetBean
import io.nekohasekai.sagernet.fmt.mieru.MieruBean
import io.nekohasekai.sagernet.fmt.mieru.buildMieruConfig
import io.nekohasekai.sagernet.fmt.mieru.canUseSingBox
import io.nekohasekai.sagernet.fmt.naive.NaiveBean
import io.nekohasekai.sagernet.fmt.naive.buildNaiveConfig
import io.nekohasekai.sagernet.fmt.naive.canUseSingBox
import io.nekohasekai.sagernet.fmt.naive.toUri
import io.nekohasekai.sagernet.fmt.shadowsocks.*
import io.nekohasekai.sagernet.fmt.shadowsocksr.ShadowsocksRBean
import io.nekohasekai.sagernet.fmt.shadowsocksr.toUri
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSBean
import io.nekohasekai.sagernet.fmt.snell.SnellBean
import io.nekohasekai.sagernet.fmt.snell.toUri
import io.nekohasekai.sagernet.fmt.direct.DirectBean
import io.nekohasekai.sagernet.fmt.direct.toUri
import io.nekohasekai.sagernet.fmt.ikev2.IKEv2Bean
import io.nekohasekai.sagernet.fmt.sstp.SSTPBean
import io.nekohasekai.sagernet.fmt.netbird.NetBirdBean
import io.nekohasekai.sagernet.fmt.netbird.toUri
import io.nekohasekai.sagernet.fmt.masque.MASQUEBean
import io.nekohasekai.sagernet.fmt.masque.toUri
import io.nekohasekai.sagernet.fmt.openconnect.toUri
import io.nekohasekai.sagernet.fmt.openvpn.OpenVPNBean
import io.nekohasekai.sagernet.fmt.openconnect.OpenConnectBean
import io.nekohasekai.sagernet.fmt.tailscale.TailscaleBean
import io.nekohasekai.sagernet.fmt.tailscale.TailcatBean
import io.nekohasekai.sagernet.fmt.tailscale.toUri
import io.nekohasekai.sagernet.fmt.tor.TorBean
import io.nekohasekai.sagernet.fmt.tor.toUri
import io.nekohasekai.sagernet.fmt.socks.SOCKSBean
import io.nekohasekai.sagernet.fmt.socks.toUri
import io.nekohasekai.sagernet.fmt.ssh.SSHBean
import io.nekohasekai.sagernet.fmt.trojan.TrojanBean
import io.nekohasekai.sagernet.fmt.trojan_go.TrojanGoBean
import io.nekohasekai.sagernet.fmt.trojan_go.buildTrojanGoConfig
import io.nekohasekai.sagernet.fmt.trojan_go.toUri
import io.nekohasekai.sagernet.fmt.tuic.TuicBean
import io.nekohasekai.sagernet.fmt.tuic.toUri
import io.nekohasekai.sagernet.fmt.juicity.JuicityBean
import io.nekohasekai.sagernet.fmt.juicity.buildJuicityConfig
import io.nekohasekai.sagernet.fmt.juicity.canUseSingBox
import io.nekohasekai.sagernet.fmt.juicity.toUri
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelBean
import io.nekohasekai.sagernet.fmt.trusttunnel.toUri
import io.nekohasekai.sagernet.fmt.shadowquic.ShadowQUICBean
import io.nekohasekai.sagernet.fmt.shadowquic.toUri
import io.nekohasekai.sagernet.fmt.v2ray.*
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.fmt.wireguard.toUri
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ui.profile.*
import moe.matsuri.nb4a.SingBoxOptions.BrutalOptions
import moe.matsuri.nb4a.SingBoxOptions.MultiplexOptions
import moe.matsuri.nb4a.plugin.Plugins
import moe.matsuri.nb4a.proxy.anytls.AnyTLSBean
import moe.matsuri.nb4a.proxy.anytls.AnyTLSSettingsActivity
import moe.matsuri.nb4a.proxy.anytls.toUri
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.proxy.config.ConfigSettingActivity
import moe.matsuri.nb4a.proxy.neko.*
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSSettingsActivity
import moe.matsuri.nb4a.proxy.shadowtls.toUri

@Entity(
    tableName = "proxy_entities", indices = [Index("groupId", name = "groupId")]
)
data class ProxyEntity(
    @PrimaryKey(autoGenerate = true) var id: Long = 0L,
    var groupId: Long = 0L,
    var type: Int = 0,
    var userOrder: Long = 0L,
    var tx: Long = 0L,
    var rx: Long = 0L,
    var status: Int = 0,
    var ping: Int = 0,
    var uuid: String = "",
    var error: String? = null,
    var socksBean: SOCKSBean? = null,
    var httpBean: HttpBean? = null,
    var ssBean: ShadowsocksBean? = null,
    var ssrBean: ShadowsocksRBean? = null,
    var vmessBean: VMessBean? = null,
    var trojanBean: TrojanBean? = null,
    var trojanGoBean: TrojanGoBean? = null,
    var mieruBean: MieruBean? = null,
    var naiveBean: NaiveBean? = null,
    var hysteriaBean: HysteriaBean? = null,
    var tuicBean: TuicBean? = null,
    var juicityBean: JuicityBean? = null,
    var trustTunnelBean: TrustTunnelBean? = null,
    var shadowquicBean: ShadowQUICBean? = null,
    var proxySetBean: ProxySetBean? = null,
    var sshBean: SSHBean? = null,
    var wgBean: WireGuardBean? = null,
    var shadowTLSBean: ShadowTLSBean? = null,
    var anyTLSBean: AnyTLSBean? = null,
    var chainBean: ChainBean? = null,
    var nekoBean: NekoBean? = null,
    var configBean: ConfigBean? = null,
    var snellBean: SnellBean? = null,
    var directBean: DirectBean? = null,
    var masqueBean: MASQUEBean? = null,
    var openvpnBean: OpenVPNBean? = null,
    var openconnectBean: OpenConnectBean? = null,
    var ikev2Bean: IKEv2Bean? = null,
    var sstpBean: SSTPBean? = null,
    var netbirdBean: NetBirdBean? = null,
    var tailscaleBean: TailscaleBean? = null,
    var tailcatBean: TailcatBean? = null,
    var torBean: TorBean? = null,
) : Serializable() {

    companion object {
        const val TYPE_SOCKS = 0
        const val TYPE_HTTP = 1
        const val TYPE_SS = 2
        const val TYPE_SSR = 3
        const val TYPE_VMESS = 4
        const val TYPE_TROJAN = 6

        const val TYPE_SSH = 17
        const val TYPE_WG = 18

        const val TYPE_TROJAN_GO = 7
        const val TYPE_NAIVE = 9
        const val TYPE_HYSTERIA = 15
        const val TYPE_SHADOWTLS = 19
        const val TYPE_TUIC = 20
        const val TYPE_MIERU = 21
        const val TYPE_ANYTLS = 22
        const val TYPE_JUICITY = 23
        const val TYPE_SNELL = 24
        const val TYPE_DIRECT = 25
        const val TYPE_MASQUE = 26
        const val TYPE_OPENVPN = 27
        const val TYPE_OPENCONNECT = 28
        const val TYPE_TAILSCALE = 29
        const val TYPE_TOR = 30
        const val TYPE_TRUST_TUNNEL = 31
        const val TYPE_TAILCAT = 32
        const val TYPE_SHADOWQUIC = 33
        const val TYPE_PROXY_SET = 34
        const val TYPE_IKEV2 = 35
        const val TYPE_SSTP = 36
        const val TYPE_NETBIRD = 37

        const val TYPE_CONFIG = 998
        const val TYPE_NEKO = 999

        const val TYPE_CHAIN = 8

        val chainName by lazy { runCatching { app.getString(R.string.proxy_chain) }.getOrDefault("Chain") }
        val proxySetName by lazy { runCatching { app.getString(R.string.proxy_set) }.getOrDefault("Proxy Set") }

        @JvmField
        val CREATOR = object : CREATOR<ProxyEntity>() {

            override fun newInstance(): ProxyEntity {
                return ProxyEntity()
            }

            override fun newArray(size: Int): Array<ProxyEntity?> {
                return arrayOfNulls(size)
            }
        }
    }

    @Ignore
    @Transient
    var dirty: Boolean = false

    override fun initializeDefaultValues() {
    }

    override fun serializeToBuffer(output: ByteBufferOutput) {
        output.writeInt(0)

        output.writeLong(id)
        output.writeLong(groupId)
        output.writeInt(type)
        output.writeLong(userOrder)
        output.writeLong(tx)
        output.writeLong(rx)
        output.writeInt(status)
        output.writeInt(ping)
        output.writeString(uuid)
        output.writeString(error)

        val data = KryoConverters.serialize(requireBean())
        output.writeVarInt(data.size, true)
        output.writeBytes(data)

        output.writeBoolean(dirty)
    }

    override fun deserializeFromBuffer(input: ByteBufferInput) {
        val version = input.readInt()

        id = input.readLong()
        groupId = input.readLong()
        type = input.readInt()
        userOrder = input.readLong()
        tx = input.readLong()
        rx = input.readLong()
        status = input.readInt()
        ping = input.readInt()
        uuid = input.readString()
        error = input.readString()
        putByteArray(input.readBytes(input.readVarInt(true)))

        dirty = input.readBoolean()
    }


    fun putByteArray(byteArray: ByteArray) {
        when (type) {
            TYPE_SOCKS -> socksBean = KryoConverters.socksDeserialize(byteArray)
            TYPE_HTTP -> httpBean = KryoConverters.httpDeserialize(byteArray)
            TYPE_SS -> ssBean = KryoConverters.shadowsocksDeserialize(byteArray)
            TYPE_SSR -> ssrBean = KryoConverters.shadowsocksrDeserialize(byteArray)
            TYPE_VMESS -> vmessBean = KryoConverters.vmessDeserialize(byteArray)
            TYPE_TROJAN -> trojanBean = KryoConverters.trojanDeserialize(byteArray)
            TYPE_TROJAN_GO -> trojanGoBean = KryoConverters.trojanGoDeserialize(byteArray)
            TYPE_MIERU -> mieruBean = KryoConverters.mieruDeserialize(byteArray)
            TYPE_NAIVE -> naiveBean = KryoConverters.naiveDeserialize(byteArray)
            TYPE_HYSTERIA -> hysteriaBean = KryoConverters.hysteriaDeserialize(byteArray)
            TYPE_SSH -> sshBean = KryoConverters.sshDeserialize(byteArray)
            TYPE_WG -> wgBean = KryoConverters.wireguardDeserialize(byteArray)
            TYPE_TUIC -> tuicBean = KryoConverters.tuicDeserialize(byteArray)
            TYPE_JUICITY -> juicityBean = KryoConverters.juicityDeserialize(byteArray)
            TYPE_SHADOWTLS -> shadowTLSBean = KryoConverters.shadowTLSDeserialize(byteArray)
            TYPE_ANYTLS -> anyTLSBean = KryoConverters.anyTLSDeserialize(byteArray)
            TYPE_CHAIN -> chainBean = KryoConverters.chainDeserialize(byteArray)
            TYPE_NEKO -> nekoBean = KryoConverters.nekoDeserialize(byteArray)
            TYPE_CONFIG -> configBean = KryoConverters.configDeserialize(byteArray)
            TYPE_SNELL -> snellBean = KryoConverters.snellDeserialize(byteArray)
            TYPE_DIRECT -> directBean = KryoConverters.directDeserialize(byteArray)
            TYPE_MASQUE -> masqueBean = KryoConverters.masqueDeserialize(byteArray)
            TYPE_OPENVPN -> openvpnBean = KryoConverters.openvpnDeserialize(byteArray)
            TYPE_OPENCONNECT -> openconnectBean = KryoConverters.openconnectDeserialize(byteArray)
            TYPE_IKEV2 -> ikev2Bean = KryoConverters.ikev2Deserialize(byteArray)
            TYPE_SSTP -> sstpBean = KryoConverters.sstpDeserialize(byteArray)
            TYPE_NETBIRD -> netbirdBean = KryoConverters.netbirdDeserialize(byteArray)
            TYPE_TAILSCALE -> tailscaleBean = KryoConverters.tailscaleDeserialize(byteArray)
            TYPE_TOR -> torBean = KryoConverters.torDeserialize(byteArray)
            TYPE_TRUST_TUNNEL -> trustTunnelBean = KryoConverters.trustTunnelDeserialize(byteArray)
            TYPE_TAILCAT -> tailcatBean = KryoConverters.tailcatDeserialize(byteArray)
            TYPE_SHADOWQUIC -> shadowquicBean = KryoConverters.shadowquicDeserialize(byteArray)
            TYPE_PROXY_SET -> proxySetBean = KryoConverters.proxySetDeserialize(byteArray)
        }
    }

    fun displayType(): String = when (type) {
        TYPE_SOCKS -> socksBean!!.protocolName()
        TYPE_HTTP -> if (httpBean!!.isTLS()) "HTTPS" else "HTTP"
        TYPE_SS -> "Shadowsocks"
        TYPE_SSR -> "ShadowsocksR"
        TYPE_VMESS -> if (vmessBean!!.isVLESS) "VLESS" else "VMess"
        TYPE_TROJAN -> "Trojan"
        TYPE_TROJAN_GO -> "Trojan-Go"
        TYPE_MIERU -> "Mieru"
        TYPE_NAIVE -> "Naïve"
        TYPE_HYSTERIA -> "Hysteria" + hysteriaBean!!.protocolVersion
        TYPE_SSH -> "SSH"
        TYPE_WG -> "WireGuard"
        TYPE_TUIC -> "TUIC"
        TYPE_JUICITY -> "Juicity"
        TYPE_SHADOWTLS -> "ShadowTLS"
        TYPE_ANYTLS -> "AnyTLS"
        TYPE_CHAIN -> chainName
        TYPE_PROXY_SET -> proxySetBean?.displayType() ?: proxySetName
        TYPE_NEKO -> nekoBean!!.displayType()
        TYPE_CONFIG -> configBean!!.displayType()
        TYPE_SNELL -> "Snell"
        TYPE_DIRECT -> "Direct"
        TYPE_MASQUE -> "MASQUE"
        TYPE_OPENVPN -> "OpenVPN"
        TYPE_OPENCONNECT -> "OpenConnect"
        TYPE_IKEV2 -> "IKEv2"
        TYPE_SSTP -> "SSTP"
        TYPE_NETBIRD -> "NetBird"
        TYPE_TAILSCALE -> "Tailscale"
        TYPE_TOR -> "Tor"
        TYPE_TRUST_TUNNEL -> "TrustTunnel"
        TYPE_TAILCAT -> "Tailcat"
        TYPE_SHADOWQUIC -> "ShadowQUIC"
        else -> "Undefined type $type"
    }

    /**
     * Rich, concise protocol summary for UI cards (e.g. "VLESS/WS/TLS",
     * "VLESS/TCP/REALITY/Vision", "Hysteria2/UDP/Obfs", "Shadowsocks/ShadowTLS"),
     * keeping [displayType] clean for deduplication.
     */
    fun displayDetailedType(): String = when (type) {
        TYPE_VMESS -> formatV2RayDetailedType(if (vmessBean?.isVLESS == true) "VLESS" else "VMess", vmessBean)
        TYPE_TROJAN -> formatV2RayDetailedType("Trojan", trojanBean)
        TYPE_TROJAN_GO -> formatTrojanGoDetailedType(trojanGoBean)
        TYPE_SS -> formatShadowsocksDetailedType(ssBean)
        TYPE_SSR -> formatShadowsocksRDetailedType(ssrBean)
        TYPE_HYSTERIA -> formatHysteriaDetailedType(hysteriaBean)
        TYPE_TUIC -> formatTuicDetailedType(tuicBean)
        TYPE_SOCKS -> joinTypeParts(
            socksBean?.protocolName() ?: "SOCKS",
            if (socksBean?.sUoT == true) "UoT" else null,
        )
        TYPE_HTTP -> if (httpBean?.isTLS() == true) "HTTPS" else "HTTP"
        TYPE_NAIVE -> joinTypeParts(
            "Naïve",
            naiveBean?.proto?.takeIf { it.isNotBlank() }?.uppercase() ?: "HTTPS",
            if (naiveBean?.sUoT == true) "UoT" else null,
        )
        TYPE_MIERU -> joinTypeParts(
            "Mieru",
            mieruBean?.protocol?.takeIf { it.isNotBlank() }?.uppercase() ?: "TCP",
        )
        TYPE_TRUST_TUNNEL -> joinTypeParts(
            "TrustTunnel",
            if (trustTunnelBean?.quic == true) "QUIC" else "H2",
        )
        TYPE_SHADOWQUIC -> joinTypeParts(
            if (shadowquicBean?.sunnyQuic == true) "SunnyQUIC" else "ShadowQUIC",
            "QUIC",
            shadowquicBean?.congestionControl?.takeIf { it.isNotBlank() }?.uppercase(),
            if (shadowquicBean?.udpOverStream == true) "UoS" else null,
        )
        TYPE_ANYTLS -> joinTypeParts(
            "AnyTLS",
            when {
                !anyTLSBean?.realityPubKey.isNullOrBlank() -> "REALITY"
                !anyTLSBean?.echConfig.isNullOrBlank() -> "TLS+ECH"
                else -> "TLS"
            },
        )
        TYPE_SHADOWTLS -> joinTypeParts(
            "ShadowTLS",
            shadowTLSBean?.version?.takeIf { it > 0 }?.let { "v$it" },
        )
        TYPE_SNELL -> {
            val base = snellBean?.version?.takeIf { it > 0 }?.let { "Snell v$it" } ?: "Snell"
            joinTypeParts(
                base,
                snellBean?.obfsMode?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) && !it.equals("off", ignoreCase = true) }?.uppercase(),
                snellBean?.network?.takeIf { it.isNotBlank() }?.uppercase(),
            )
        }
        TYPE_OPENVPN -> joinTypeParts(
            "OpenVPN",
            openvpnBean?.network?.takeIf { it.isNotBlank() }?.uppercase(),
        )
        TYPE_SSTP -> joinTypeParts(
            "SSTP",
            if (sstpBean?.mppe == true) "MPPE" else null,
        )
        TYPE_NETBIRD -> joinTypeParts(
            "NetBird",
            netbirdBean?.postQuantum?.takeIf { it.isNotBlank() }?.let { "PQ" },
        )
        TYPE_IKEV2 -> joinTypeParts(
            "IKEv2",
            when (ikev2Bean?.transport) {
                IKEv2Bean.TRANSPORT_UDP -> "UDP"
                IKEv2Bean.TRANSPORT_UDP_ENCAPSULATION -> "UDP-Encap"
                IKEv2Bean.TRANSPORT_TCP -> "TCP"
                else -> null
            },
        )
        TYPE_WG -> "WireGuard/UDP"
        TYPE_JUICITY -> "Juicity/QUIC"
        TYPE_MASQUE -> when {
            masqueBean?.warp == true -> "MASQUE/WARP"
            masqueBean?.httpVersion == 2 -> "MASQUE/H2"
            masqueBean?.httpVersion == 1 -> "MASQUE/H1"
            else -> "MASQUE/QUIC"
        }
        TYPE_SSH -> "SSH/TCP"
        TYPE_CHAIN -> {
            val count = chainBean?.proxies?.size ?: 0
            if (count > 0) "$chainName ($count)" else chainName
        }
        else -> displayType()
    }

    private fun joinTypeParts(base: String, vararg parts: String?): String {
        val extras = parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        return if (extras.isEmpty()) base else "$base/${extras.joinToString("/")}"
    }

    private fun formatV2RayDetailedType(base: String, bean: StandardV2RayBean?): String {
        if (bean == null) return base
        val transport = when (bean.type?.trim()?.lowercase()) {
            "ws" -> "WS"
            "grpc" -> "gRPC"
            "http", "h2" -> "H2"
            "kcp", "mkcp" -> "mKCP"
            "quic" -> "QUIC"
            "xhttp", "splithttp" -> {
                val mode = bean.xhttpMode?.trim()?.lowercase()
                if (!mode.isNullOrEmpty() && mode != "auto") "XHTTP($mode)" else "XHTTP"
            }
            "httpupgrade" -> "HTTPUpgrade"
            "tcp", "", null -> "TCP"
            else -> bean.type.trim().uppercase()
        }
        val security = when {
            !bean.realityPubKey.isNullOrBlank() -> "REALITY"
            bean.security.equals("tls", ignoreCase = true) -> if (bean.enableECH == true) "TLS+ECH" else "TLS"
            bean is VMessBean && bean.isVLESS && !bean.vlessEncryption.isNullOrBlank() && !bean.vlessEncryption.equals("none", ignoreCase = true) -> "Enc"
            else -> null
        }
        val flow = if (bean is VMessBean && bean.isVLESS) {
            when (bean.encryption?.trim()?.lowercase()) {
                "xtls-rprx-vision-udp443" -> "Vision+UDP443"
                "xtls-rprx-vision" -> "Vision"
                "", "none", null -> null
                else -> bean.encryption.trim()
            }
        } else {
            null
        }
        val packet = when (bean.packetEncoding) {
            1 -> "UDP"
            2 -> "XUDP"
            else -> null
        }
        val mux = if (bean.enableMux == true) "Mux" else null
        return joinTypeParts(base, transport, security, flow, packet, mux)
    }

    private fun formatShadowsocksDetailedType(bean: ShadowsocksBean?): String {
        if (bean == null) return "Shadowsocks"
        val pluginName = bean.plugin?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() }?.let {
            when (it.lowercase()) {
                "obfs-local", "simple-obfs" -> "Obfs"
                "v2ray-plugin" -> "V2Ray"
                "shadow-tls" -> "ShadowTLS"
                else -> it
            }
        }
        return joinTypeParts(
            "Shadowsocks",
            pluginName,
            if (bean.sUoT == true) "UoT" else null,
            if (bean.enableMux == true) "Mux" else null,
        )
    }

    private fun formatShadowsocksRDetailedType(bean: ShadowsocksRBean?): String {
        if (bean == null) return "ShadowsocksR"
        val obfs = bean.obfs?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "plain" }?.let {
            when {
                it.startsWith("tls") -> "TLS"
                it.startsWith("http") -> "HTTP"
                else -> it
            }
        }
        return joinTypeParts("ShadowsocksR", obfs)
    }

    private fun formatTrojanGoDetailedType(bean: TrojanGoBean?): String {
        if (bean == null) return "Trojan-Go"
        val transport = when (bean.type?.trim()?.lowercase()) {
            "ws" -> "WS"
            "original", "", null -> "TCP"
            else -> bean.type.trim().uppercase()
        }
        return joinTypeParts(
            "Trojan-Go",
            transport,
            if (bean.mux == true) "Mux" else null,
        )
    }

    private fun formatHysteriaDetailedType(bean: HysteriaBean?): String {
        if (bean == null) return "Hysteria"
        val version = bean.protocolVersion ?: 2
        val base = "Hysteria$version"
        if (version == 1) {
            val proto = when (bean.protocol) {
                HysteriaBean.PROTOCOL_FAKETCP -> "FakeTCP"
                HysteriaBean.PROTOCOL_WECHAT_VIDEO -> "WeChat"
                else -> "UDP"
            }
            return joinTypeParts(base, proto)
        }
        val obfs = if (!bean.obfuscation.isNullOrBlank()) "Obfs" else null
        val hopping = if (!bean.serverPorts.isNullOrBlank()) "Hopping" else null
        val realm = if (bean.enableRealm == true) "Realm" else null
        return joinTypeParts(base, "UDP", obfs, hopping, realm)
    }

    private fun formatTuicDetailedType(bean: TuicBean?): String {
        if (bean == null) return "TUIC"
        val base = bean.protocolVersion?.takeIf { it > 0 }?.let { "TUIC v$it" } ?: "TUIC"
        val cc = bean.congestionController?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()
        val udp = bean.udpRelayMode?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()?.takeIf { it != "QUIC" }
        return joinTypeParts(base, "QUIC", cc, udp)
    }

    fun displayName() = requireBean().displayName()
    fun displayAddress() = requireBean().displayAddress()

    fun requireBean(): AbstractBean {
        return when (type) {
            TYPE_SOCKS -> socksBean
            TYPE_HTTP -> httpBean
            TYPE_SS -> ssBean
            TYPE_SSR -> ssrBean
            TYPE_VMESS -> vmessBean
            TYPE_TROJAN -> trojanBean
            TYPE_TROJAN_GO -> trojanGoBean
            TYPE_MIERU -> mieruBean
            TYPE_NAIVE -> naiveBean
            TYPE_HYSTERIA -> hysteriaBean
            TYPE_SSH -> sshBean
            TYPE_WG -> wgBean
            TYPE_TUIC -> tuicBean
            TYPE_JUICITY -> juicityBean
            TYPE_SHADOWTLS -> shadowTLSBean
            TYPE_ANYTLS -> anyTLSBean
            TYPE_CHAIN -> chainBean
            TYPE_NEKO -> nekoBean
            TYPE_CONFIG -> configBean
            TYPE_SNELL -> snellBean
            TYPE_DIRECT -> directBean
            TYPE_MASQUE -> masqueBean
            TYPE_OPENVPN -> openvpnBean
            TYPE_OPENCONNECT -> openconnectBean
            TYPE_IKEV2 -> ikev2Bean
            TYPE_SSTP -> sstpBean
            TYPE_NETBIRD -> netbirdBean
            TYPE_TAILSCALE -> tailscaleBean
            TYPE_TOR -> torBean
            TYPE_TRUST_TUNNEL -> trustTunnelBean
            TYPE_TAILCAT -> tailcatBean
            TYPE_SHADOWQUIC -> shadowquicBean
            TYPE_PROXY_SET -> proxySetBean
            else -> error("Undefined type $type")
        } ?: error("Null ${displayType()} profile")
    }

    fun haveLink(): Boolean {
        return when (type) {
            TYPE_CHAIN, TYPE_PROXY_SET -> false
            else -> true
        }
    }

    fun haveStandardLink(): Boolean {
        return when (requireBean()) {
            is SSHBean,
            is MieruBean,
            is NekoBean,
            is ConfigBean,
            is DirectBean,
            is OpenVPNBean,
            is IKEv2Bean,
            is SSTPBean,
            is ProxySetBean -> false
            else -> true
        }
    }

    fun toStdLink(compact: Boolean = false): String = with(requireBean()) {
        when (this) {
            is SOCKSBean -> toUri()
            is HttpBean -> toUri()
            is ShadowsocksBean -> toUri()
            is ShadowsocksRBean -> toUri()
            is VMessBean -> toUriVMessVLESSTrojan(false)
            is TrojanBean -> toUriVMessVLESSTrojan(true)
            is TrojanGoBean -> toUri()
            is NaiveBean -> toUri()
            is HysteriaBean -> toUri()
            is TuicBean -> toUri()
            is JuicityBean -> toUri()
            is TrustTunnelBean -> toUri()
            is ShadowQUICBean -> toUri()
            is AnyTLSBean -> toUri()
            is SnellBean -> toUri()
            is DirectBean -> toUri()
            is MASQUEBean -> toUri()
            is OpenConnectBean -> toUri()
            is TailscaleBean -> toUri()
            is NetBirdBean -> toUri()
            is TailcatBean -> toUri()
            is TorBean -> toUri()
            is WireGuardBean -> toUri()
            is ShadowTLSBean -> toUri()
            is NekoBean -> ""
            else -> toUniversalLink()
        }
    }

    fun exportConfig(): Pair<String, String> {
        var name = "${requireBean().displayName()}.json"

        return with(requireBean()) {
            StringBuilder().apply {
                val config = buildConfig(this@ProxyEntity, forExport = true)
                append(config.config)

                if (!config.externalIndex.all { it.chain.isEmpty() }) {
                    name = "profiles.txt"
                }

                for ((chain) in config.externalIndex) {
                    chain.entries.forEachIndexed { index, (port, profile) ->
                        when (val bean = profile.requireBean()) {
                            is TrojanGoBean -> {
                                append("\n\n")
                                append(bean.buildTrojanGoConfig(port))
                            }

                            is MieruBean -> {
                                append("\n\n")
                                append(bean.buildMieruConfig(port))
                            }

                            is NaiveBean -> {
                                append("\n\n")
                                append(bean.buildNaiveConfig(port))
                            }

                            is HysteriaBean -> {
                                append("\n\n")
                                if (bean.protocolVersion == 2) {
                                    append(bean.buildHysteria2Config(port, null))
                                } else {
                                    append(bean.buildHysteria1Config(port, null))
                                }
                            }

                            is JuicityBean -> {
                                append("\n\n")
                                append(bean.buildJuicityConfig(port))
                            }
                        }
                    }
                }
            }.toString()
        } to name
    }

    fun needExternal(): Boolean {
        return when (type) {
            TYPE_MIERU -> !mieruBean!!.canUseSingBox()
            TYPE_NAIVE -> !naiveBean!!.canUseSingBox()
            TYPE_HYSTERIA -> !hysteriaBean!!.canUseSingBox()
            TYPE_NEKO -> true
            else -> false
        }
    }

    fun canRunOrInternal(): Boolean {
        if (!needExternal()) return true
        val pluginId = when (type) {
            TYPE_MIERU -> "mieru-plugin"
            TYPE_NAIVE -> "naive-plugin"
            TYPE_HYSTERIA -> "hysteria-plugin"
            TYPE_NEKO -> nekoBean?.plgId ?: ""
            else -> ""
        }
        if (pluginId.isBlank()) return false
        return Plugins.getPluginExternal(pluginId) != null
    }

    private fun buildMultiplexOptions(
        enableMux: Boolean?,
        muxPadding: Boolean?,
        muxType: Int?,
        muxMode: Int?,
        muxMaxConnections: Int?,
        muxMinStreams: Int?,
        muxConcurrency: Int?,
        muxBrutal: Boolean?,
        muxBrutalUpMbps: Int?,
        muxBrutalDownMbps: Int?,
    ) = MultiplexOptions().apply {
        enabled = enableMux
        padding = muxPadding
        protocol = when (muxType) {
            1 -> "smux"
            2 -> "yamux"
            else -> "h2mux"
        }
        // muxMode 0: max_streams mode, 1: connections mode
        if (muxMode == 1) {
            max_connections = muxMaxConnections
            min_streams = muxMinStreams
        } else {
            max_streams = muxConcurrency
        }
        if (muxBrutal == true) {
            brutal = BrutalOptions().apply {
                enabled = true
                up_mbps = muxBrutalUpMbps
                down_mbps = muxBrutalDownMbps
            }
        }
    }

    fun singMux(): MultiplexOptions? {
        return when (type) {
            TYPE_VMESS -> vmessBean!!.let {
                buildMultiplexOptions(
                    it.enableMux, it.muxPadding, it.muxType, it.muxMode,
                    it.muxMaxConnections, it.muxMinStreams, it.muxConcurrency,
                    it.muxBrutal, it.muxBrutalUpMbps, it.muxBrutalDownMbps,
                )
            }

            TYPE_TROJAN -> trojanBean!!.let {
                buildMultiplexOptions(
                    it.enableMux, it.muxPadding, it.muxType, it.muxMode,
                    it.muxMaxConnections, it.muxMinStreams, it.muxConcurrency,
                    it.muxBrutal, it.muxBrutalUpMbps, it.muxBrutalDownMbps,
                )
            }

            TYPE_SS -> ssBean!!.let {
                buildMultiplexOptions(
                    it.enableMux, it.muxPadding, it.muxType, it.muxMode,
                    it.muxMaxConnections, it.muxMinStreams, it.muxConcurrency,
                    it.muxBrutal, it.muxBrutalUpMbps, it.muxBrutalDownMbps,
                )
            }

            else -> null
        }
    }

    fun putBean(bean: AbstractBean): ProxyEntity {
        socksBean = null
        httpBean = null
        ssBean = null
        ssrBean = null
        vmessBean = null
        trojanBean = null
        trojanGoBean = null
        mieruBean = null
        naiveBean = null
        hysteriaBean = null
        sshBean = null
        wgBean = null
        tuicBean = null
        juicityBean = null
        shadowTLSBean = null
        anyTLSBean = null
        snellBean = null
        chainBean = null
        configBean = null
        nekoBean = null
        directBean = null
        masqueBean = null
        openvpnBean = null
        openconnectBean = null
        ikev2Bean = null
        sstpBean = null
        netbirdBean = null
        tailscaleBean = null
        tailcatBean = null
        torBean = null
        trustTunnelBean = null
        shadowquicBean = null
        proxySetBean = null

        when (bean) {
            is SOCKSBean -> {
                type = TYPE_SOCKS
                socksBean = bean
            }

            is HttpBean -> {
                type = TYPE_HTTP
                httpBean = bean
            }

            is ShadowsocksBean -> {
                type = TYPE_SS
                ssBean = bean
            }

            is ShadowsocksRBean -> {
                type = TYPE_SSR
                ssrBean = bean
            }

            is VMessBean -> {
                type = TYPE_VMESS
                vmessBean = bean
            }

            is TrojanBean -> {
                type = TYPE_TROJAN
                trojanBean = bean
            }

            is TrojanGoBean -> {
                type = TYPE_TROJAN_GO
                trojanGoBean = bean
            }

            is MieruBean -> {
                type = TYPE_MIERU
                mieruBean = bean
            }

            is NaiveBean -> {
                type = TYPE_NAIVE
                naiveBean = bean
            }

            is HysteriaBean -> {
                type = TYPE_HYSTERIA
                hysteriaBean = bean
            }

            is SSHBean -> {
                type = TYPE_SSH
                sshBean = bean
            }

            is WireGuardBean -> {
                type = TYPE_WG
                wgBean = bean
            }

            is TuicBean -> {
                type = TYPE_TUIC
                tuicBean = bean
            }

            is JuicityBean -> {
                type = TYPE_JUICITY
                juicityBean = bean
            }

            is TrustTunnelBean -> {
                type = TYPE_TRUST_TUNNEL
                trustTunnelBean = bean
            }

            is ShadowQUICBean -> {
                type = TYPE_SHADOWQUIC
                shadowquicBean = bean
            }

            is ShadowTLSBean -> {
                type = TYPE_SHADOWTLS
                shadowTLSBean = bean
            }

            is AnyTLSBean -> {
                type = TYPE_ANYTLS
                anyTLSBean = bean
            }

            is SnellBean -> {
                type = TYPE_SNELL
                snellBean = bean
            }

            is ChainBean -> {
                type = TYPE_CHAIN
                chainBean = bean
            }

            is ProxySetBean -> {
                type = TYPE_PROXY_SET
                proxySetBean = bean
            }

            is NekoBean -> {
                type = TYPE_NEKO
                nekoBean = bean
            }

            is ConfigBean -> {
                type = TYPE_CONFIG
                configBean = bean
            }

            is DirectBean -> {
                type = TYPE_DIRECT
                directBean = bean
            }

            is MASQUEBean -> {
                type = TYPE_MASQUE
                masqueBean = bean
            }

            is OpenVPNBean -> {
                type = TYPE_OPENVPN
                openvpnBean = bean
            }

            is OpenConnectBean -> {
                type = TYPE_OPENCONNECT
                openconnectBean = bean
            }

            is IKEv2Bean -> {
                type = TYPE_IKEV2
                ikev2Bean = bean
            }

            is SSTPBean -> {
                type = TYPE_SSTP
                sstpBean = bean
            }

            is NetBirdBean -> {
                type = TYPE_NETBIRD
                netbirdBean = bean
            }

            is TailscaleBean -> {
                type = TYPE_TAILSCALE
                tailscaleBean = bean
            }

            is TailcatBean -> {
                type = TYPE_TAILCAT
                tailcatBean = bean
            }

            is TorBean -> {
                type = TYPE_TOR
                torBean = bean
            }

            else -> error("Undefined type $type")
        }
        return this
    }

    fun settingIntent(ctx: Context, isSubscription: Boolean): Intent {
        return Intent(
            ctx, when (type) {
                TYPE_SOCKS -> SocksSettingsActivity::class.java
                TYPE_HTTP -> HttpSettingsActivity::class.java
                TYPE_SS -> ShadowsocksSettingsActivity::class.java
                TYPE_SSR -> ShadowsocksRSettingsActivity::class.java
                TYPE_VMESS -> VMessSettingsActivity::class.java
                TYPE_TROJAN -> TrojanSettingsActivity::class.java
                TYPE_TROJAN_GO -> TrojanGoSettingsActivity::class.java
                TYPE_MIERU -> MieruSettingsActivity::class.java
                TYPE_NAIVE -> NaiveSettingsActivity::class.java
                TYPE_HYSTERIA -> HysteriaSettingsActivity::class.java
                TYPE_SSH -> SSHSettingsActivity::class.java
                TYPE_WG -> WireGuardSettingsActivity::class.java
                TYPE_TUIC -> TuicSettingsActivity::class.java
                TYPE_JUICITY -> JuicitySettingsActivity::class.java
                TYPE_SHADOWTLS -> ShadowTLSSettingsActivity::class.java
                TYPE_ANYTLS -> AnyTLSSettingsActivity::class.java
                TYPE_CHAIN -> ChainSettingsActivity::class.java
                TYPE_PROXY_SET -> ProxySetSettingsActivity::class.java
                TYPE_CONFIG -> ConfigSettingActivity::class.java
                TYPE_SNELL -> SnellSettingsActivity::class.java
                TYPE_DIRECT -> DirectSettingsActivity::class.java
                TYPE_MASQUE -> MASQUESettingsActivity::class.java
                TYPE_OPENVPN -> OpenVPNSettingsActivity::class.java
                TYPE_OPENCONNECT -> OpenConnectSettingsActivity::class.java
                TYPE_IKEV2 -> IKEv2SettingsActivity::class.java
                TYPE_SSTP -> SSTPSettingsActivity::class.java
                TYPE_NETBIRD -> NetBirdSettingsActivity::class.java
                TYPE_TAILSCALE -> TailscaleSettingsActivity::class.java
                TYPE_TOR -> TorSettingsActivity::class.java
                TYPE_TRUST_TUNNEL -> TrustTunnelSettingsActivity::class.java
                TYPE_TAILCAT -> TailcatSettingsActivity::class.java
                TYPE_SHADOWQUIC -> ShadowQUICSettingsActivity::class.java
                else -> throw IllegalArgumentException()
            }
        ).apply {
            putExtra(ProfileSettingsActivity.EXTRA_PROFILE_ID, id)
            putExtra(ProfileSettingsActivity.EXTRA_IS_SUBSCRIPTION, isSubscription)
        }
    }

    @androidx.room.Dao
    interface Dao {

        @Query("select * from proxy_entities")
        fun getAll(): List<ProxyEntity>

        @Query("SELECT id FROM proxy_entities WHERE groupId = :groupId ORDER BY userOrder")
        fun getIdsByGroup(groupId: Long): List<Long>

        @Query("SELECT * FROM proxy_entities WHERE groupId = :groupId ORDER BY userOrder")
        fun getByGroup(groupId: Long): List<ProxyEntity>

        @Query("SELECT * FROM proxy_entities WHERE id in (:proxyIds)")
        fun getEntities(proxyIds: List<Long>): List<ProxyEntity>

        @Query("SELECT COUNT(*) FROM proxy_entities WHERE groupId = :groupId")
        fun countByGroup(groupId: Long): Long

        @Query("SELECT  MAX(userOrder) + 1 FROM proxy_entities WHERE groupId = :groupId")
        fun nextOrder(groupId: Long): Long?

        @Query("SELECT * FROM proxy_entities WHERE id = :proxyId")
        fun getById(proxyId: Long): ProxyEntity?

        @Query("DELETE FROM proxy_entities WHERE id IN (:proxyId)")
        fun deleteById(proxyId: Long): Int

        @Query("DELETE FROM proxy_entities WHERE groupId = :groupId")
        fun deleteByGroup(groupId: Long)

        @Query("DELETE FROM proxy_entities WHERE groupId in (:groupId)")
        fun deleteByGroup(groupId: LongArray)

        @Delete
        fun deleteProxy(proxy: ProxyEntity): Int

        @Delete
        fun deleteProxy(proxies: List<ProxyEntity>): Int

        @Update
        fun updateProxy(proxy: ProxyEntity): Int

        @Update
        fun updateProxy(proxies: List<ProxyEntity>): Int

        @Query("UPDATE proxy_entities SET rx = :rx, tx = :tx WHERE id = :proxyId")
        fun updateTraffic(proxyId: Long, rx: Long, tx: Long): Int

        @Insert
        fun addProxy(proxy: ProxyEntity): Long

        @Insert
        fun insert(proxies: List<ProxyEntity>)

        @Query("DELETE FROM proxy_entities WHERE groupId = :groupId")
        fun deleteAll(groupId: Long): Int

        @Query("DELETE FROM proxy_entities")
        fun reset()

    }

    override fun describeContents(): Int {
        return 0
    }
}
