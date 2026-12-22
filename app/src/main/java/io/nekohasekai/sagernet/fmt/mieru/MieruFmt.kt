/******************************************************************************
 * Copyright (C) 2022 by nekohasekai <contact-git@sekai.icu>                  *
 *                                                                            *
 * This program is free software: you can redistribute it and/or modify       *
 * it under the terms of the GNU General Public License as published by       *
 * the Free Software Foundation, either version 3 of the License, or          *
 *  (at your option) any later version.                                       *
 *                                                                            *
 * This program is distributed in the hope that it will be useful,            *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of             *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the              *
 * GNU General Public License for more details.                               *
 *                                                                            *
 * You should have received a copy of the GNU General Public License          *
 * along with this program. If not, see <http://www.gnu.org/licenses/>.       *
 *                                                                            *
 ******************************************************************************/

package io.nekohasekai.sagernet.fmt.mieru

import io.nekohasekai.sagernet.ProtocolProvider
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.toStringPretty
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.plugin.Plugins
import org.json.JSONArray
import org.json.JSONObject

fun MieruBean.canUseSingBox(): Boolean {
    val provider = try {
        DataStore.providerMieru
    } catch (_: Throwable) {
        ProtocolProvider.CORE
    }
    if (provider == ProtocolProvider.PLUGIN && Plugins.getPluginExternal("mieru-plugin") != null) return false
    return true
}

private fun normalizeMieruMultiplexing(value: String?): String? {
    val trimmed = value?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed == "MULTIPLEXING_DEFAULT") return null
    return if (trimmed == "MULTIPLEXING_MEDIUM") "MULTIPLEXING_MIDDLE" else trimmed
}

fun buildSingBoxOutboundMieruBean(bean: MieruBean): SingBoxOptions.Outbound_MieruOptions {
    return SingBoxOptions.Outbound_MieruOptions().apply {
        type = "mieru"
        server = bean.serverAddress
        if (!bean.serverPorts.isNullOrBlank()) {
            val ports = bean.serverPorts.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (ports.size == 1 && !ports[0].contains("-")) {
                server_port = ports[0].toIntOrNull() ?: bean.serverPort
            } else {
                server_ports = ports.map {
                    if (it.contains("-")) it else "$it-$it"
                }
            }
        } else {
            server_port = bean.serverPort
        }
        val normalizedTransport = bean.protocol?.uppercase() ?: "TCP"
        transport = normalizedTransport
        username = bean.username
        password = bean.password
        if (normalizedTransport == "UDP" && (bean.mtu ?: 0) > 0) {
            mtu = bean.mtu
        }
        normalizeMieruMultiplexing(bean.multiplexing)?.let {
            multiplexing = it
        }
        if (!bean.handshakeMode.isNullOrBlank() && bean.handshakeMode != "HANDSHAKE_DEFAULT") {
            handshake_mode = bean.handshakeMode
        }
        if (!bean.trafficPattern.isNullOrBlank()) {
            traffic_pattern = bean.trafficPattern.trim()
        }
    }
}

fun MieruBean.buildMieruConfig(port: Int): String {
    val proto = protocol?.uppercase() ?: "TCP"
    val portBindings = JSONArray().apply {
        val ports = serverPorts?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        if (ports.isNotEmpty()) {
            for (entry in ports) {
                put(JSONObject().apply {
                    if (entry.contains("-")) {
                        put("portRange", entry)
                    } else {
                        put("port", entry.toIntOrNull() ?: finalPort)
                    }
                    put("protocol", proto)
                })
            }
        } else {
            put(JSONObject().apply {
                put("port", finalPort)
                put("protocol", proto)
            })
        }
    }
    val serverInfo = JSONArray().apply {
        put(JSONObject().apply {
            put("ipAddress", finalAddress)
            put("portBindings", portBindings)
        })
    }
    val profile = JSONObject().apply {
        put("profileName", "default")
        put("user", JSONObject().apply {
            put("name", username)
            put("password", password)
        })
        put("servers", serverInfo)
        if (proto == "UDP" && (mtu ?: 0) > 0) {
            put("mtu", mtu)
        }
        normalizeMieruMultiplexing(multiplexing)?.let { level ->
            put("multiplexing", JSONObject().apply {
                put("level", level)
            })
        }
        if (!handshakeMode.isNullOrBlank() && handshakeMode != "HANDSHAKE_DEFAULT") {
            put("handshakeMode", handshakeMode)
        }
        val tp = trafficPattern?.trim().orEmpty()
        if (tp.startsWith("{")) {
            runCatching {
                val obj = JSONObject(tp)
                put("trafficPattern", obj.optJSONObject("trafficPattern") ?: obj)
            }
        }
    }
    return JSONObject().apply {
        put("activeProfile", "default")
        put("socks5Port", port)
        // TODO: follow NekoBox logging level.
        put("loggingLevel", "INFO")
        put("profiles", JSONArray().apply { put(profile) })
    }.toStringPretty()
}
