package io.nekohasekai.sagernet.ui

import io.nekohasekai.sagernet.api.ConnectionItem
import io.nekohasekai.sagernet.database.RuleEntity
import io.nekohasekai.sagernet.fmt.trusttunnel.splitAddress

enum class ConnectionField {
    NETWORK,
    SOURCE,
    DESTINATION,
    HOST,
    PROTOCOL,
    PROCESS,
}

fun createRouteDraft(
    fields: Set<ConnectionField>,
    connection: ConnectionItem,
    resolvedPackageName: String? = null,
): RuleEntity {
    var domains = ""
    var ip = ""
    var port = ""
    var source = ""
    var sourcePort = ""
    var network = ""
    var protocol = ""
    var packages = emptySet<String>()

    for (field in fields) {
        when (field) {
            ConnectionField.HOST -> {
                if (connection.host.isNotBlank()) {
                    domains = "full:${connection.host}"
                }
            }

            ConnectionField.DESTINATION -> {
                val dst = connection.effectiveDst
                val split = splitAddress(dst)
                if (split != null) {
                    ip = split.first
                    port = split.second
                } else if (connection.destinationIP.isNotBlank()) {
                    ip = connection.destinationIP
                    port = connection.destinationPort
                }
            }

            ConnectionField.SOURCE -> {
                val src = connection.effectiveSrc
                val split = splitAddress(src)
                if (split != null) {
                    source = split.first
                    sourcePort = split.second
                } else if (connection.sourceIP.isNotBlank()) {
                    source = connection.sourceIP
                    sourcePort = connection.sourcePort
                }
            }

            ConnectionField.NETWORK -> {
                val net = connection.network.trim().lowercase()
                if (net.isNotBlank()) {
                    network = net
                }
            }

            ConnectionField.PROTOCOL -> {
                if (connection.protocol.isNotBlank()) {
                    protocol = connection.protocol.trim()
                }
            }

            ConnectionField.PROCESS -> {
                val list = connection.effectiveProcesses.ifEmpty {
                    listOfNotNull(resolvedPackageName?.takeIf { it.isNotBlank() })
                }
                if (list.isNotEmpty()) {
                    packages = list.toSet()
                }
            }
        }
    }

    return RuleEntity(
        name = connection.id,
        domains = domains,
        ip = ip,
        port = port,
        source = source,
        sourcePort = sourcePort,
        network = network,
        protocol = protocol,
        packages = packages,
    )
}
