package io.nekohasekai.sagernet.database

import android.os.Parcelable
import androidx.room.*
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ktx.app
import kotlinx.parcelize.Parcelize

@Entity(tableName = "rules")
@Parcelize
@TypeConverters(StringCollectionConverter::class)
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) var id: Long = 0L,
    var name: String = "",
    @ColumnInfo(defaultValue = "")
    var config: String = "",
    var userOrder: Long = 0L,
    var enabled: Boolean = false,
    var domains: String = "",
    var ip: String = "",
    var port: String = "",
    var sourcePort: String = "",
    var network: String = "",
    var source: String = "",
    var protocol: String = "",
    @ColumnInfo(defaultValue = "")
    var ruleset: String = "",
    var outbound: Long = 0,
    var packages: Set<String> = emptySet(),
    @ColumnInfo(defaultValue = "0")
    var invert: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    var ipIsPrivate: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    var sourceIpIsPrivate: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var networkType: String = "",
    @ColumnInfo(defaultValue = "")
    var wifiSsid: String = "",
    @ColumnInfo(defaultValue = "")
    var wifiBssid: String = "",
    @ColumnInfo(defaultValue = "0")
    var ruleSetIpCIDRMatchSource: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var rejectMethod: String = "",
    @ColumnInfo(defaultValue = "0")
    var ipVersion: Int = 0,
    @ColumnInfo(defaultValue = "")
    var client: String = "",
    @ColumnInfo(defaultValue = "0")
    var networkIsExpensive: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    var networkIsConstrained: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var tcpPrefix: String = "",
    @ColumnInfo(defaultValue = "")
    var clashMode: String = "",
    @ColumnInfo(defaultValue = "")
    var action: String = "",
    @ColumnInfo(defaultValue = "0")
    var rejectNoDrop: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var overrideAddress: String = "",
    @ColumnInfo(defaultValue = "0")
    var overridePort: Int = 0,
    @ColumnInfo(defaultValue = "")
    var networkStrategy: String = "",
    @ColumnInfo(defaultValue = "")
    var fallbackDelay: String = "",
    @ColumnInfo(defaultValue = "0")
    var udpDisableDomainUnmapping: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    var udpConnect: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var udpTimeout: String = "",
    @ColumnInfo(defaultValue = "0")
    var tlsFragment: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var tlsFragmentFallbackDelay: String = "",
    @ColumnInfo(defaultValue = "0")
    var tlsRecordFragment: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var sniffTimeout: String = "",
    @ColumnInfo(defaultValue = "")
    var sniffers: Set<String> = emptySet(),
    @ColumnInfo(defaultValue = "")
    var resolveServer: String = "",
    @ColumnInfo(defaultValue = "")
    var resolveStrategy: String = "",
    @ColumnInfo(defaultValue = "")
    var resolveTimeout: String = "",
    @ColumnInfo(defaultValue = "0")
    var resolveDisableCache: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    var resolveDisableOptimisticCache: Boolean = false,
    @ColumnInfo(defaultValue = "-1")
    var resolveRewriteTTL: Int = -1,
    @ColumnInfo(defaultValue = "")
    var resolveClientSubnet: String = "",
    @ColumnInfo(defaultValue = "")
    var tlsFragmentMethod: String = "",
    @ColumnInfo(defaultValue = "0")
    var resolveRouteOnly: Boolean = false,
    @ColumnInfo(defaultValue = "")
    var gatewayMacAddress: String = "",
) : Parcelable {

    companion object {
        const val MODE_DIRECT = "direct"
        const val MODE_GLOBAL = "global"

        const val ACTION_ROUTE = "route"
        const val ACTION_ROUTE_OPTIONS = "route-options"
        const val ACTION_REJECT = "reject"
        const val ACTION_HIJACK_DNS = "hijack-dns"
        const val ACTION_SNIFF = "sniff"
        const val ACTION_RESOLVE = "resolve"
    }

    fun effectiveAction(): String {
        return action.ifBlank { ACTION_ROUTE }
    }

    fun effectiveTlsFragment(): String {
        val method = tlsFragmentMethod.trim()
        if (method.isNotEmpty()) return method
        return when {
            tlsFragment -> "segment"
            tlsRecordFragment -> "record"
            else -> ""
        }
    }

    fun hasRouteOptions(): Boolean {
        return overrideAddress.isNotBlank() ||
            overridePort > 0 ||
            effectiveTlsFragment().isNotEmpty()
    }

    fun displayName(): String {
        return name.takeIf { it.isNotBlank() } ?: "Rule $id"
    }

    fun mkSummary(): String {
        var summary = ""
        if (config.isNotBlank()) summary += "[config]\n"
        if (domains.isNotBlank()) summary += "$domains\n"
        if (ip.isNotBlank()) summary += "$ip\n"
        if (ruleset.isNotBlank()) summary += "rule-set: $ruleset\n"
        if (source.isNotBlank()) summary += "src ip: $source\n"
        if (sourcePort.isNotBlank()) summary += "src port: $sourcePort\n"
        if (port.isNotBlank()) summary += "dst port: $port\n"
        if (network.isNotBlank()) summary += "network: $network\n"
        if (networkType.isNotBlank()) summary += "net type: $networkType\n"
        if (wifiSsid.isNotBlank()) summary += "ssid: $wifiSsid\n"
        if (wifiBssid.isNotBlank()) summary += "bssid: $wifiBssid\n"
        if (gatewayMacAddress.isNotBlank()) summary += "gateway mac: $gatewayMacAddress\n"
        if (protocol.isNotBlank()) summary += "protocol: $protocol\n"
        if (client.isNotBlank()) summary += "client: $client\n"
        if (networkIsExpensive) summary += "[expensive net]\n"
        if (clashMode.isNotBlank()) summary += "clashMode: $clashMode\n"
        if (invert) summary += "[invert]\n"
        if (packages.isNotEmpty()) summary += app.getString(
            R.string.apps_message, packages.size
        ) + "\n"
        when (effectiveAction()) {
            ACTION_ROUTE -> {
                if (outbound == -2L && rejectMethod.isNotBlank()) {
                    summary += "reject: $rejectMethod\n"
                }
            }

            ACTION_REJECT -> {
                if (rejectMethod.isNotBlank()) summary += "method: $rejectMethod\n"
            }

            ACTION_ROUTE_OPTIONS -> {
                if (overrideAddress.isNotBlank()) summary += "override: $overrideAddress\n"
                if (overridePort > 0) summary += "override port: $overridePort\n"
                when (val frag = effectiveTlsFragment()) {
                    "segment" -> {
                        summary += if (tlsFragmentFallbackDelay.isNotBlank()) {
                            "TLS fragment: segment ($tlsFragmentFallbackDelay)\n"
                        } else {
                            "TLS fragment: segment\n"
                        }
                    }
                    "disorder" -> summary += "TLS fragment: disorder\n"
                    "record" -> summary += "TLS fragment: record\n"
                    else -> if (frag.isNotEmpty()) summary += "TLS fragment: $frag\n"
                }
            }

            ACTION_SNIFF -> {
                if (sniffers.isNotEmpty()) summary += "sniffer: ${sniffers.sorted().joinToString(", ")}\n"
                if (sniffTimeout.isNotBlank()) summary += "timeout: $sniffTimeout\n"
            }

            ACTION_RESOLVE -> {
                if (resolveRouteOnly) summary += "route only\n"
                if (resolveStrategy.isNotBlank()) summary += "strategy: $resolveStrategy\n"
                if (resolveDisableCache) summary += "disable cache\n"
                if (resolveRewriteTTL >= 0) summary += "rewrite TTL: $resolveRewriteTTL\n"
                if (resolveClientSubnet.isNotBlank()) summary += "client subnet: $resolveClientSubnet\n"
            }
        }
        val lines = summary.trim().split("\n").filter { it.isNotBlank() }
        return if (lines.size > 3) {
            lines.subList(0, 3).joinToString("\n", postfix = "\n...")
        } else {
            lines.joinToString("\n")
        }
    }

    fun displayOutbound(): String {
        return when (outbound) {
            0L -> app.getString(R.string.route_proxy)
            -1L -> app.getString(R.string.route_bypass)
            -2L -> app.getString(R.string.route_block)
            else -> ProfileManager.getProfile(outbound)?.displayName()
                ?: app.getString(R.string.error_title)
        }
    }

    fun displayAction(): String {
        return when (effectiveAction()) {
            ACTION_ROUTE -> displayOutbound()
            ACTION_ROUTE_OPTIONS -> "action: $ACTION_ROUTE_OPTIONS"
            ACTION_REJECT -> if (rejectMethod.isNotBlank()) {
                "action: $ACTION_REJECT ($rejectMethod)"
            } else {
                "action: $ACTION_REJECT"
            }
            ACTION_HIJACK_DNS -> "action: $ACTION_HIJACK_DNS"
            ACTION_SNIFF -> "action: $ACTION_SNIFF"
            ACTION_RESOLVE -> "action: $ACTION_RESOLVE"
            else -> "action: $action"
        }
    }

    @androidx.room.Dao
    interface Dao {

        @Query("SELECT * from rules WHERE (packages != '') AND enabled = 1")
        fun checkVpnNeeded(): List<RuleEntity>

        @Query("SELECT * FROM rules ORDER BY userOrder")
        fun allRules(): List<RuleEntity>

        @Query("SELECT * FROM rules WHERE enabled = :enabled ORDER BY userOrder")
        fun enabledRules(enabled: Boolean = true): List<RuleEntity>

        @Query("SELECT MAX(userOrder) + 1 FROM rules")
        fun nextOrder(): Long?

        @Query("SELECT * FROM rules WHERE id = :ruleId")
        fun getById(ruleId: Long): RuleEntity?

        @Query("DELETE FROM rules WHERE id = :ruleId")
        fun deleteById(ruleId: Long): Int

        @Delete
        fun deleteRule(rule: RuleEntity)

        @Delete
        fun deleteRules(rules: List<RuleEntity>)

        @Insert
        fun createRule(rule: RuleEntity): Long

        @Update
        fun updateRule(rule: RuleEntity)

        @Update
        fun updateRules(rules: List<RuleEntity>)

        @Query("DELETE FROM rules")
        fun reset()

        @Insert
        fun insert(rules: List<RuleEntity>)

    }


}