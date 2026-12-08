package io.nekohasekai.sagernet

import com.google.gson.Gson
import io.nekohasekai.sagernet.database.RuleEntity
import io.nekohasekai.sagernet.fmt.RouteActionApplyResult
import io.nekohasekai.sagernet.fmt.TAG_BLOCK
import io.nekohasekai.sagernet.fmt.TAG_BYPASS
import io.nekohasekai.sagernet.fmt.TAG_PROXY
import io.nekohasekai.sagernet.fmt.applyRouteRuleAction
import moe.matsuri.nb4a.SingBoxOptions.Rule_DefaultOptions
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteActionTest {

    @Test
    fun routeAction_legacyRouteAndBlockBackwardCompatible() {
        val proxyRule = RuleEntity(domains = "example.com", outbound = 0L)
        val proxyObj = Rule_DefaultOptions().apply { domain_suffix = listOf("example.com") }
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(proxyRule, proxyObj, TAG_PROXY))
        assertEquals(TAG_PROXY, proxyObj.outbound)
        assertNull(proxyObj.action)

        val legacyBlockRule = RuleEntity(
            domains = "ads.example.com",
            outbound = -2L,
            rejectMethod = "reply",
            rejectNoDrop = true, // retired GUI field must not act as a ghost switch
        )
        val blockObj = Rule_DefaultOptions().apply { domain_suffix = listOf("ads.example.com") }
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(legacyBlockRule, blockObj, TAG_BLOCK))
        assertNull(blockObj.outbound)
        assertEquals("reject", blockObj.action)
        assertEquals("reply", blockObj.method)
        assertNull(blockObj.no_drop)

        val missingOutboundObj = Rule_DefaultOptions().apply { domain_suffix = listOf("example.com") }
        assertEquals(RouteActionApplyResult.MISSING_OUTBOUND, applyRouteRuleAction(proxyRule, missingOutboundObj, ""))

        val emptyMatcherObj = Rule_DefaultOptions()
        assertEquals(RouteActionApplyResult.EMPTY_MATCHERS, applyRouteRuleAction(proxyRule, emptyMatcherObj, TAG_BYPASS))
    }

    @Test
    fun routeAction_rejectSupportsMethodAndIgnoresEmptyMatchers() {
        val dropRule = RuleEntity(
            action = RuleEntity.ACTION_REJECT,
            rejectMethod = "drop",
            rejectNoDrop = true,
        )
        val dropObj = Rule_DefaultOptions().apply { domain_suffix = listOf("tracker.test") }
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(dropRule, dropObj, TAG_PROXY))
        assertNull(dropObj.outbound)
        assertEquals("reject", dropObj.action)
        assertEquals("drop", dropObj.method)
        assertNull(dropObj.no_drop)
        assertEquals("action: reject (drop)", dropRule.displayAction())

        val emptyDropObj = Rule_DefaultOptions()
        assertEquals(RouteActionApplyResult.EMPTY_MATCHERS, applyRouteRuleAction(dropRule, emptyDropObj, TAG_PROXY))
    }

    @Test
    fun routeAction_routeOptionsAlignsWithHusiAndIgnoresRetiredFields() {
        val retiredOnlyRule = RuleEntity(
            action = RuleEntity.ACTION_ROUTE_OPTIONS,
            networkStrategy = "fallback",
            udpConnect = true,
        )
        assertFalse(retiredOnlyRule.hasRouteOptions())
        assertEquals(
            RouteActionApplyResult.EMPTY_ROUTE_OPTIONS,
            applyRouteRuleAction(retiredOnlyRule, Rule_DefaultOptions(), TAG_PROXY),
        )

        val optsRule = RuleEntity(
            action = RuleEntity.ACTION_ROUTE_OPTIONS,
            overrideAddress = "1.1.1.1",
            overridePort = 443,
            tlsFragment = true,
            tlsFragmentFallbackDelay = "500ms",
            tlsRecordFragment = true, // mutually exclusive with tlsFragment
            networkStrategy = "fallback", // retired GUI field must be ignored
            udpConnect = true, // retired GUI field must be ignored
        )
        assertTrue(optsRule.hasRouteOptions())
        val optsObj = Rule_DefaultOptions()
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(optsRule, optsObj, TAG_PROXY))
        assertNull(optsObj.outbound)
        assertEquals("route-options", optsObj.action)
        assertEquals("1.1.1.1", optsObj.override_address)
        assertEquals(443, optsObj.override_port)
        assertEquals(true, optsObj.tls_fragment)
        assertEquals("500ms", optsObj.tls_fragment_fallback_delay)
        assertNull(optsObj.tls_record_fragment)
        assertNull(optsObj.network_strategy)
        assertNull(optsObj.udp_connect)

        val json = JSONObject(Gson().toJson(optsObj))
        assertEquals("route-options", json.getString("action"))
        assertEquals("1.1.1.1", json.getString("override_address"))
        assertEquals(443, json.getInt("override_port"))
        assertTrue(json.getBoolean("tls_fragment"))
        assertEquals("500ms", json.getString("tls_fragment_fallback_delay"))
        assertFalse(json.has("tls_record_fragment"))
        assertFalse(json.has("network_strategy"))
        assertFalse(json.has("udp_connect"))
        assertEquals("action: route-options", optsRule.displayAction())
    }

    @Test
    fun routeAction_hijackDnsSniffAndResolveAlignWithHusi() {
        val hijackRule = RuleEntity(action = RuleEntity.ACTION_HIJACK_DNS)
        assertEquals(
            RouteActionApplyResult.EMPTY_MATCHERS,
            applyRouteRuleAction(hijackRule, Rule_DefaultOptions(), TAG_PROXY),
        )
        val hijackObj = Rule_DefaultOptions().apply { protocol = listOf("dns") }
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(hijackRule, hijackObj, TAG_PROXY))
        assertEquals("hijack-dns", hijackObj.action)
        assertNull(hijackObj.outbound)
        assertEquals("action: hijack-dns", hijackRule.displayAction())

        val sniffRule = RuleEntity(
            action = RuleEntity.ACTION_SNIFF,
            sniffers = setOf("tls", "http", "quic"),
            sniffTimeout = "300ms",
        )
        val sniffObj = Rule_DefaultOptions()
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(sniffRule, sniffObj, TAG_PROXY))
        assertEquals("sniff", sniffObj.action)
        assertEquals(listOf("http", "quic", "tls"), sniffObj.sniffer)
        assertEquals("300ms", sniffObj.timeout)
        assertEquals("action: sniff", sniffRule.displayAction())
        assertTrue(sniffRule.mkSummary().contains("sniffer: http, quic, tls"))

        val resolveRule = RuleEntity(
            action = RuleEntity.ACTION_RESOLVE,
            resolveServer = "dns-direct", // retired GUI field must be ignored
            resolveStrategy = "prefer_ipv4",
            resolveTimeout = "5s", // retired GUI field must be ignored
            resolveDisableCache = true,
            resolveDisableOptimisticCache = true, // retired GUI field must be ignored
            resolveRewriteTTL = 60,
            resolveClientSubnet = "1.2.3.0/24",
        )
        val resolveObj = Rule_DefaultOptions()
        assertEquals(RouteActionApplyResult.APPLIED, applyRouteRuleAction(resolveRule, resolveObj, TAG_PROXY))
        assertEquals("resolve", resolveObj.action)
        assertNull(resolveObj.server)
        assertEquals("prefer_ipv4", resolveObj.strategy)
        assertNull(resolveObj.timeout)
        assertEquals(true, resolveObj.disable_cache)
        assertNull(resolveObj.disable_optimistic_cache)
        assertEquals(60, resolveObj.rewrite_ttl)
        assertEquals("1.2.3.0/24", resolveObj.client_subnet)
        assertEquals("action: resolve", resolveRule.displayAction())
        assertTrue(resolveRule.mkSummary().contains("strategy: prefer_ipv4"))
    }
}
