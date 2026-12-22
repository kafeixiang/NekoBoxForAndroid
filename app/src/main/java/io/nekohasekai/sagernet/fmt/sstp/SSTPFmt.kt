package io.nekohasekai.sagernet.fmt.sstp

import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.anyToStringList
import io.nekohasekai.sagernet.fmt.v2ray.normalizeCertSha256Pins
import io.nekohasekai.sagernet.ktx.blankAsNull
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.listByLineOrComma

fun buildSingBoxEndpointSSTPBean(bean: SSTPBean): SingBoxOptions.Endpoint_SSTPClientOptions {
    val methods = bean.parsedAuthMethods()
    return SingBoxOptions.Endpoint_SSTPClientOptions().apply {
        type = "sstp-client"
        server = bean.serverAddress
        server_port = bean.serverPort?.takeIf { it > 0 } ?: SSTPBean.DEFAULT_PORT
        host = bean.host.blankAsNull()
        mtu = bean.mtu?.takeIf { it > 0 }
        if (methods.isNotEmpty()) {
            auth_methods = methods.toMutableList()
        }
        if (SSTPBean.needsCredentials(methods)) {
            username = bean.username.blankAsNull()
            password = bean.password.blankAsNull()
        }
        if (SSTPBean.needsEapIdentity(methods)) {
            identity = bean.identity.blankAsNull()
        }
        if (bean.mppe == true) {
            mppe = true
        }
        if (bean.shouldShowEapTls() && bean.hasEapTlsFields()) {
            eap_tls = SingBoxOptions.SSTPClientEAPTLSOptions().apply {
                server_name = bean.eapTlsServerName.blankAsNull()
                if (bean.eapTlsInsecure == true) insecure = true
                certificate = bean.eapTlsCertificate.blankAsNull()?.let { mutableListOf(it) }
                client_certificate = bean.eapTlsClientCertificate.blankAsNull()?.let { mutableListOf(it) }
                client_key = bean.eapTlsClientKey.blankAsNull()?.let { mutableListOf(it) }
            }
        }
        tls = SingBoxOptions.OutboundTLSOptions().apply {
            enabled = true
            server_name = bean.serverName.blankAsNull()
            alpn = bean.alpn.blankAsNull()?.listByLineOrComma()?.toMutableList()
            certificate = bean.certificates.blankAsNull()
            if (!bean.certificateSha256.isNullOrBlank()) {
                certificate_sha256 = normalizeCertSha256Pins(bean.certificateSha256).takeIf { it.isNotEmpty() }
            }
            if (!bean.certPublicKeySha256.isNullOrBlank()) {
                certificate_public_key_sha256 = normalizeCertSha256Pins(bean.certPublicKeySha256).takeIf { it.isNotEmpty() }
            }
            if (bean.allowInsecure == true || (try { DataStore.globalAllowInsecure } catch (_: Throwable) { false })) {
                insecure = true
            }
            if (bean.disableSNI == true) {
                disable_sni = true
            }
            bean.utlsFingerprint.blankAsNull()?.let {
                utls = SingBoxOptions.OutboundUTLSOptions().apply {
                    enabled = true
                    fingerprint = it
                }
            }
            val fragMethod = bean.tlsFragment.blankAsNull()
            if (fragMethod != null) {
                fragment = fragMethod
                if (fragMethod == "segment") {
                    fragment_fallback_delay = bean.tlsFragmentFallbackDelay.blankAsNull()
                }
            }
            if (!bean.tlsSpoof.isNullOrBlank()) {
                spoof = bean.tlsSpoof.trim()
                spoof_method = bean.tlsSpoofMethod.blankAsNull() ?: "wrong-sequence"
            }
            if (bean.ech == true) {
                ech = SingBoxOptions.OutboundECHOptions().apply {
                    enabled = true
                    if (!bean.echConfig.isNullOrBlank()) {
                        config = bean.echConfig.lines().filter { it.isNotBlank() }
                    }
                    query_server_name = bean.echQueryServerName.blankAsNull()
                }
            }
            client_certificate = bean.clientCert.blankAsNull()?.let { mutableListOf(it) }
            client_key = bean.clientKey.blankAsNull()?.let { mutableListOf(it) }
        }
    }
}

fun parseSSTPEndpoint(map: Map<String, Any?>): SSTPBean = SSTPBean().apply {
    name = map["tag"]?.toString().orEmpty()
    serverAddress = map["server"]?.toString().orEmpty()
    serverPort = map["server_port"]?.toString()?.toIntOrNull() ?: SSTPBean.DEFAULT_PORT
    host = map["host"]?.toString().orEmpty()
    mtu = map["mtu"]?.toString()?.toIntOrNull() ?: 0
    authMethods = anyToStringList(map["auth_methods"]).joinToString(",")
    username = map["username"]?.toString().orEmpty()
    password = map["password"]?.toString().orEmpty()
    identity = map["identity"]?.toString().orEmpty()
    mppe = map["mppe"]?.toString().toBoolean()

    (map["eap_tls"] as? Map<*, *>)?.let { eapTls ->
        eapTlsServerName = eapTls["server_name"]?.toString().orEmpty()
        eapTlsInsecure = eapTls["insecure"]?.toString().toBoolean()
        eapTlsCertificate = anyToStringList(eapTls["certificate"]).joinToString("\n")
        eapTlsClientCertificate = anyToStringList(eapTls["client_certificate"]).joinToString("\n")
        eapTlsClientKey = anyToStringList(eapTls["client_key"]).joinToString("\n")
    }

    (map["tls"] as? Map<*, *>)?.let { tlsMap ->
        serverName = tlsMap["server_name"]?.toString().orEmpty()
        alpn = anyToStringList(tlsMap["alpn"]).joinToString(",")
        certificates = anyToStringList(tlsMap["certificate"]).joinToString("\n")
        certificateSha256 = anyToStringList(tlsMap["certificate_sha256"]).joinToString("\n")
        certPublicKeySha256 = anyToStringList(tlsMap["certificate_public_key_sha256"]).joinToString("\n")
        allowInsecure = tlsMap["insecure"]?.toString().toBoolean()
        disableSNI = tlsMap["disable_sni"]?.toString().toBoolean()
        (tlsMap["utls"] as? Map<*, *>)?.let { utlsMap ->
            if (utlsMap["enabled"]?.toString().toBoolean()) {
                utlsFingerprint = utlsMap["fingerprint"]?.toString().orEmpty()
            }
        }
        val rawFrag = tlsMap["fragment"]
        tlsFragment = when (rawFrag) {
            is Boolean -> if (rawFrag) "segment" else ""
            is String -> rawFrag
            else -> if (tlsMap["record_fragment"]?.toString().toBoolean()) "record" else ""
        }
        tlsMap["fragment_fallback_delay"]?.toString()?.takeIf { it.isNotBlank() }?.let {
            tlsFragmentFallbackDelay = it
        }
        tlsSpoof = tlsMap["spoof"]?.toString().orEmpty()
        tlsMap["spoof_method"]?.toString()?.takeIf { it.isNotBlank() }?.let {
            tlsSpoofMethod = it
        }
        (tlsMap["ech"] as? Map<*, *>)?.let { echMap ->
            ech = echMap["enabled"]?.toString().toBoolean()
            echConfig = anyToStringList(echMap["config"]).joinToString("\n")
            echQueryServerName = echMap["query_server_name"]?.toString().orEmpty()
        }
        clientCert = anyToStringList(tlsMap["client_certificate"]).joinToString("\n")
        clientKey = anyToStringList(tlsMap["client_key"]).joinToString("\n")
    }

    initializeDefaultValues()
}
