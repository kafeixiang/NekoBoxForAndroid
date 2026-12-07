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
) : Parcelable {

    companion object {
        const val MODE_DIRECT = "direct"
        const val MODE_GLOBAL = "global"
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
        if (protocol.isNotBlank()) summary += "protocol: $protocol\n"
        if (ipIsPrivate) summary += "dst: private\n"
        if (sourceIpIsPrivate) summary += "src: private\n"
        if (rejectMethod.isNotBlank()) summary += "reject: $rejectMethod\n"
        if (ipVersion == 4) summary += "ip: v4\n"
        if (ipVersion == 6) summary += "ip: v6\n"
        if (client.isNotBlank()) summary += "client: $client\n"
        if (networkIsExpensive) summary += "[expensive net]\n"
        if (networkIsConstrained) summary += "[constrained net]\n"
        if (tcpPrefix.isNotBlank()) summary += "tcp prefix: $tcpPrefix\n"
        if (clashMode.isNotBlank()) summary += "clashMode: $clashMode\n"
        if (invert) summary += "[invert]\n"
        if (packages.isNotEmpty()) summary += app.getString(
            R.string.apps_message, packages.size
        ) + "\n"
        val lines = summary.trim().split("\n")
        return if (lines.size > 3) {
            lines.subList(0, 3).joinToString("\n", postfix = "\n...")
        } else {
            summary.trim()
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