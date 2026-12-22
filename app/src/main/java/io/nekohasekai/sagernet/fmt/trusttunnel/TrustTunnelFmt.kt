package io.nekohasekai.sagernet.fmt.trusttunnel

import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.v2ray.normalizeCertSha256Pins
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.SingBoxOptions.Outbound_TrustTunnelOptions
import moe.matsuri.nb4a.utils.listByLineOrComma
import okio.ByteString

fun parseTrustTunnel(link: String): TrustTunnelBean {
    val url = TrustTunnelLink.parse(link)
    val (host, port) = checkNotNull(splitAddress(url.addresses.first()))
    return TrustTunnelBean().apply {
        initializeDefaultValues()
        serverAddress = host
        serverPort = checkNotNull(port.toIntOrNull())
        sni = url.customSni
        username = url.username
        password = url.password
        allowInsecure = url.skipVerification
        certificates = if (url.certificate.size > 0) certificateChainToPem(url.certificate) else ""
        quic = url.http3
        utlsFingerprint = url.tlsProfile.toUtlsFingerprint()
        name = url.name
    }
}

fun TrustTunnelBean.toUri(): String {
    val host = sni?.takeIf { it.isNotBlank() } ?: serverAddress
    return TrustTunnelLink(
        hostname = host,
        addresses = listOf(joinAddress(serverAddress, serverPort)),
        customSni = sni ?: "",
        username = username ?: "",
        password = password ?: "",
        skipVerification = allowInsecure == true,
        certificate = certificates?.takeIf { it.isNotBlank() }?.let(::pemToCertificateChain) ?: ByteString.EMPTY,
        http3 = quic == true,
        tlsProfile = utlsFingerprint?.toTlsProfile(),
        name = name ?: "",
    ).build()
}

fun buildSingBoxOutboundTrustTunnelBean(bean: TrustTunnelBean): Outbound_TrustTunnelOptions {
    return Outbound_TrustTunnelOptions().apply {
        type = "trusttunnel"
        server = bean.serverAddress
        server_port = bean.serverPort
        username = bean.username
        password = bean.password
        if (bean.healthCheck == true) health_check = true
        if (bean.quic == true) {
            quic = true
            quic_congestion_control = bean.quicCongestionControl.takeIf { !it.isNullOrBlank() }
        }

        tls = SingBoxOptions.OutboundTLSOptions().apply {
            enabled = true
            if (!bean.sni.isNullOrBlank()) {
                server_name = bean.sni
            }
            if (bean.allowInsecure == true || (try { DataStore.globalAllowInsecure } catch (_: Throwable) { false })) {
                insecure = true
            }
            if (!bean.alpn.isNullOrBlank()) {
                alpn = bean.alpn.listByLineOrComma()
            }
            if (!bean.certificates.isNullOrBlank()) {
                certificate = bean.certificates
            }
            if (!bean.certificateSha256.isNullOrBlank()) {
                certificate_sha256 = normalizeCertSha256Pins(bean.certificateSha256).takeIf { it.isNotEmpty() }
            }
            if (!bean.certPublicKeySha256.isNullOrBlank()) {
                certificate_public_key_sha256 = normalizeCertSha256Pins(bean.certPublicKeySha256).takeIf { it.isNotEmpty() }
            }
            if (!bean.utlsFingerprint.isNullOrBlank()) {
                utls = SingBoxOptions.OutboundUTLSOptions().apply {
                    enabled = true
                    fingerprint = bean.utlsFingerprint
                }
            }
            if (bean.quic != true) {
                val fragMethod = bean.tlsFragment?.trim()?.takeIf { it.isNotEmpty() }
                if (fragMethod != null) {
                    fragment = fragMethod
                    if (fragMethod == "segment") {
                        fragment_fallback_delay = bean.tlsFragmentFallbackDelay?.trim()?.takeIf { it.isNotEmpty() }
                    }
                }
            }
        }
    }
}

private const val FINGERPRINT_CHROME = "chrome"
private const val FINGERPRINT_SAFARI = "safari"
private const val FINGERPRINT_FIREFOX = "firefox"
private const val FINGERPRINT_ANDROID = "android"

private fun TrustTunnelTlsProfile?.toUtlsFingerprint(): String = when (this) {
    TrustTunnelTlsProfile.CHROME, TrustTunnelTlsProfile.CHROME_CANARY -> FINGERPRINT_CHROME
    TrustTunnelTlsProfile.SAFARI -> FINGERPRINT_SAFARI
    TrustTunnelTlsProfile.FIREFOX -> FINGERPRINT_FIREFOX
    TrustTunnelTlsProfile.OKHTTP -> FINGERPRINT_ANDROID
    TrustTunnelTlsProfile.OPENSSL, TrustTunnelTlsProfile.BORINGSSL, null -> ""
}

private fun String.toTlsProfile(): TrustTunnelTlsProfile? = when (this) {
    FINGERPRINT_CHROME -> TrustTunnelTlsProfile.CHROME
    FINGERPRINT_SAFARI -> TrustTunnelTlsProfile.SAFARI
    FINGERPRINT_FIREFOX -> TrustTunnelTlsProfile.FIREFOX
    FINGERPRINT_ANDROID -> TrustTunnelTlsProfile.OKHTTP
    else -> null
}
