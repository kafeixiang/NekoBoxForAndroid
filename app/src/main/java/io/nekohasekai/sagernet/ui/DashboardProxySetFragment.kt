package io.nekohasekai.sagernet.ui

import android.os.Bundle
import android.view.View
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.ProxyGroupItem
import io.nekohasekai.sagernet.databinding.LayoutDashboardProxiesBinding
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.utils.DashboardThemeColors
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.launch

class DashboardProxySetFragment : NamedFragment(R.layout.layout_dashboard_proxies) {

    override fun name0(): String = app.getString(R.string.tab_proxy_set)

    private var binding: LayoutDashboardProxiesBinding? = null
    lateinit var groupAdapter: DashboardProxySetAdapter
    private var rawGroups = listOf<ProxyGroupItem>()

    // ProxySet Order: 0: ORIGIN, 1: BY_NAME, 2: BY_DELAY
    var proxySetOrder = 0
        set(value) {
            field = value
            applySortAndSubmit(rawGroups)
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val b = LayoutDashboardProxiesBinding.bind(view)
        binding = b
        val p = DashboardThemeColors.resolve(requireContext())
        b.root.setBackgroundColor(p.canvasBg)

        groupAdapter = DashboardProxySetAdapter(
            onProxySelected = { group, proxy ->
                viewLifecycleOwner.lifecycleScope.launch {
                    DashboardDaemonClient.selectProxy(group, proxy)
                    val displayName = OutboundNameResolver.getDisplayName(proxy)
                    Snackbar.make(b.root, "已选择节点: $displayName", Snackbar.LENGTH_SHORT).show()
                }
            },
            onTestGroupDelay = { group ->
                viewLifecycleOwner.lifecycleScope.launch {
                    Snackbar.make(b.root, "正在测速策略组: $group", Snackbar.LENGTH_SHORT).show()
                    groupAdapter.setGroupTesting(group, true)
                    try {
                        DashboardDaemonClient.testGroupDelay(group)
                    } finally {
                        groupAdapter.setGroupTesting(group, false)
                        applySortAndSubmit(DashboardDaemonClient.proxyGroups.value)
                        groupAdapter.notifyDataSetChanged()
                    }
                }
            },
            onTestProxyDelay = { proxy ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val displayName = OutboundNameResolver.getDisplayName(proxy)
                    Snackbar.make(b.root, "正在测速: $displayName...", Snackbar.LENGTH_SHORT).show()
                    groupAdapter.setProxyTesting(proxy, true)
                    try {
                        val delay = DashboardDaemonClient.testProxyDelay(proxy)
                        val msg = if (delay >= 0) "$displayName 延迟: ${delay}ms" else "$displayName 测速超时"
                        Snackbar.make(b.root, msg, Snackbar.LENGTH_SHORT).show()
                    } finally {
                        groupAdapter.setProxyTesting(proxy, false)
                        applySortAndSubmit(DashboardDaemonClient.proxyGroups.value)
                        groupAdapter.notifyDataSetChanged()
                    }
                }
            },
            onClearFixedProxy = { group ->
                viewLifecycleOwner.lifecycleScope.launch {
                    DashboardDaemonClient.clearFixedProxy(group)
                    Snackbar.make(b.root, "已清除策略组固定节点: $group", Snackbar.LENGTH_SHORT).show()
                }
            }
        )
        b.rvProxyGroups.layoutManager = LinearLayoutManager(requireContext())
        b.rvProxyGroups.adapter = groupAdapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    DashboardDaemonClient.proxyGroups.collect { list ->
                        rawGroups = list
                        applySortAndSubmit(list)
                    }
                }
                launch {
                    DashboardDaemonClient.groupTestProgress.collect { progressMap ->
                        groupAdapter.setGroupProgress(progressMap)
                    }
                }
            }
        }
    }

    private fun applySortAndSubmit(list: List<ProxyGroupItem>) {
        val b = binding ?: return
        if (list.isEmpty()) {
            b.rvProxyGroups.visibility = View.GONE
            b.tvNoProxyGroups.visibility = View.VISIBLE
            return
        }

        b.rvProxyGroups.visibility = View.VISIBLE
        b.tvNoProxyGroups.visibility = View.GONE

        val sorted = list.map { group -> sortProxyGroupNodes(group, proxySetOrder) }
        groupAdapter.submitList(sorted)
    }

    fun testAllGroups() {
        val b = binding ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            Snackbar.make(b.root, "正在对全部策略组测速...", Snackbar.LENGTH_SHORT).show()
            val groups = rawGroups
            for (group in groups) {
                groupAdapter.setGroupTesting(group.name, true)
                try {
                    DashboardDaemonClient.testGroupDelay(group.name)
                } finally {
                    groupAdapter.setGroupTesting(group.name, false)
                }
            }
            applySortAndSubmit(DashboardDaemonClient.proxyGroups.value)
            groupAdapter.notifyDataSetChanged()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }
}

internal fun sortProxyGroupNodes(
    group: ProxyGroupItem,
    order: Int,
    nameResolver: (String) -> String = OutboundNameResolver::getDisplayName,
): ProxyGroupItem {
    val sortedAll = when (order) {
        1 -> group.all.sortedBy { nameResolver(it).lowercase() }
        2 -> group.all.sortedBy { tag ->
            val delay = group.delayMap[tag] ?: 0
            if (delay > 0) delay else Int.MAX_VALUE
        }
        else -> group.all
    }
    return if (sortedAll == group.all) group else group.copy(all = sortedAll)
}
