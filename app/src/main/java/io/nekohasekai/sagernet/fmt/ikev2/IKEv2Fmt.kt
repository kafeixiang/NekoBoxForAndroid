package io.nekohasekai.sagernet.fmt.ikev2

import io.nekohasekai.sagernet.ktx.blankAsNull
import moe.matsuri.nb4a.SingBoxOptions

fun buildSingBoxEndpointIKEv2Bean(bean: IKEv2Bean): SingBoxOptions.Endpoint_IKEv2ClientOptions {
    return SingBoxOptions.Endpoint_IKEv2ClientOptions().apply {
        type = "ikev2-client"
        server = bean.serverAddress
        server_port = bean.serverPort?.takeIf { it > 0 }
        local_id = bean.localId.blankAsNull()
        remote_id = bean.remoteId.blankAsNull()
        transport = bean.transport.blankAsNull()
        if (bean.transport != IKEv2Bean.TRANSPORT_TCP) {
            nat_traversal_port = bean.natTraversalPort?.takeIf { it > 0 }
            if (bean.tcpFallback == true) {
                tcp_fallback = true
                tcp_fallback_port = bean.tcpFallbackPort?.takeIf { it > 0 }
            }
        }
        mtu = bean.mtu?.takeIf { it > 0 }
        post_quantum = bean.postQuantum.blankAsNull()

        when (bean.authType ?: IKEv2Bean.AUTH_PSK) {
            IKEv2Bean.AUTH_PSK -> {
                pre_shared_key = bean.preSharedKey.blankAsNull()
            }

            IKEv2Bean.AUTH_PASSWORD -> {
                username = bean.username.blankAsNull()
                password = bean.password.blankAsNull()
                certificate = bean.certificate.blankAsNull()?.let { mutableListOf(it) }
            }

            IKEv2Bean.AUTH_CERT -> {
                certificate = bean.certificate.blankAsNull()?.let { mutableListOf(it) }
                client_certificate = bean.clientCertificate.blankAsNull()?.let { mutableListOf(it) }
                client_key = bean.clientKey.blankAsNull()?.let { mutableListOf(it) }
            }

            IKEv2Bean.AUTH_EAP_TLS -> {
                certificate = bean.certificate.blankAsNull()?.let { mutableListOf(it) }
                eap_tls = SingBoxOptions.IKEv2ClientEAPTLSOptions().apply {
                    identity = bean.eapTlsIdentity.blankAsNull()
                    server_name = bean.eapTlsServerName.blankAsNull()
                    certificate = bean.eapTlsCertificate.blankAsNull()?.let { mutableListOf(it) }
                    client_certificate = bean.eapTlsClientCertificate
                        .blankAsNull()
                        ?.let { mutableListOf(it) }
                    client_key = bean.eapTlsClientKey.blankAsNull()?.let { mutableListOf(it) }
                }
            }
        }
    }
}

private fun ikev2AnyToStringList(value: Any?): List<String> = when (value) {
    is List<*> -> value.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
    is String -> if (value.isNotBlank()) listOf(value) else emptyList()
    else -> emptyList()
}

fun parseIKEv2Endpoint(map: Map<String, Any?>): IKEv2Bean = IKEv2Bean().apply {
    name = map["tag"]?.toString().orEmpty()
    serverAddress = map["server"]?.toString().orEmpty()
    serverPort = map["server_port"]?.toString()?.toIntOrNull() ?: IKEv2Bean.DEFAULT_PORT
    localId = map["local_id"]?.toString().orEmpty()
    remoteId = map["remote_id"]?.toString().orEmpty()
    transport = map["transport"]?.toString().orEmpty()
    natTraversalPort = map["nat_traversal_port"]?.toString()?.toIntOrNull() ?: 0
    tcpFallback = map["tcp_fallback"]?.toString().toBoolean()
    tcpFallbackPort = map["tcp_fallback_port"]?.toString()?.toIntOrNull() ?: 0
    mtu = map["mtu"]?.toString()?.toIntOrNull() ?: 0
    postQuantum = map["post_quantum"]?.toString().orEmpty()

    preSharedKey = map["pre_shared_key"]?.toString().orEmpty()
    username = map["username"]?.toString().orEmpty()
    password = map["password"]?.toString().orEmpty()
    certificate = ikev2AnyToStringList(map["certificate"]).joinToString("\n")
    clientCertificate = ikev2AnyToStringList(map["client_certificate"]).joinToString("\n")
    clientKey = ikev2AnyToStringList(map["client_key"]).joinToString("\n")

    val eapTls = map["eap_tls"] as? Map<*, *>
    if (eapTls != null) {
        eapTlsIdentity = eapTls["identity"]?.toString().orEmpty()
        eapTlsServerName = eapTls["server_name"]?.toString().orEmpty()
        eapTlsCertificate = ikev2AnyToStringList(eapTls["certificate"]).joinToString("\n")
        eapTlsClientCertificate = ikev2AnyToStringList(eapTls["client_certificate"]).joinToString("\n")
        eapTlsClientKey = ikev2AnyToStringList(eapTls["client_key"]).joinToString("\n")
    }

    authType = when {
        eapTls != null -> IKEv2Bean.AUTH_EAP_TLS
        clientCertificate.isNotEmpty() || clientKey.isNotEmpty() -> IKEv2Bean.AUTH_CERT
        username.isNotEmpty() || password.isNotEmpty() -> IKEv2Bean.AUTH_PASSWORD
        else -> IKEv2Bean.AUTH_PSK
    }
    initializeDefaultValues()
}
