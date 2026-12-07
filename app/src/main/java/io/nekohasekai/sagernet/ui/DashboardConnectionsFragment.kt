package io.nekohasekai.sagernet.ui

import android.os.Bundle
import android.view.View
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.ConnectionItem
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.databinding.LayoutDashboardConnectionsBinding
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.utils.DashboardThemeColors
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.launch

class DashboardConnectionsFragment : NamedFragment(R.layout.layout_dashboard_connections) {

    override fun name0(): String = app.getString(R.string.tab_connections)

    private var binding: LayoutDashboardConnectionsBinding? = null
    private lateinit var connAdapter: DashboardConnectionsAdapter
    private var rawConnections = listOf<ConnectionItem>()
    private var searchQuery = ""

    var isPaused = false
    var showActive = true
        set(value) {
            field = value
            applyFilterAndSort()
        }
    var showClosed = false
        set(value) {
            field = value
            applyFilterAndSort()
        }
    var isDescending = true
        set(value) {
            field = value
            applyFilterAndSort()
        }
    var sortMode = 0 // 0: START, 1: INBOUND, 2: UPLOAD, 3: DOWNLOAD, 4: UPLOAD_SPEED, 5: DOWNLOAD_SPEED, 6: SOURCE, 7: DESTINATION, 8: RULE
        set(value) {
            field = value
            applyFilterAndSort()
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val b = LayoutDashboardConnectionsBinding.bind(view)
        binding = b
        val p = DashboardThemeColors.resolve(requireContext())
        b.layoutConnectionsRoot.setBackgroundColor(p.canvasBg)
        b.etSearchConnection.background = DashboardThemeColors.roundedDrawable(
            p.cardBg,
            dp2px(21).toFloat(),
            p.cardStroke,
            dp2px(1),
        )
        b.btnCloseAllConnections.backgroundTintList = android.content.res.ColorStateList.valueOf(
            androidx.core.graphics.ColorUtils.setAlphaComponent(p.dangerColor, if (p.isNight) 38 else 20)
        )
        b.btnCloseAllConnections.setTextColor(p.dangerColor)

        connAdapter = DashboardConnectionsAdapter(
            onItemClick = { item ->
                ConnectionDetailBottomSheet(item) { id ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        DashboardDaemonClient.closeConnection(id)
                    }
                }.show(childFragmentManager, "connection_detail")
            },
            onCloseConnection = { id ->
                viewLifecycleOwner.lifecycleScope.launch {
                    DashboardDaemonClient.closeConnection(id)
                }
            }
        )
        b.rvConnections.layoutManager = LinearLayoutManager(requireContext())
        b.rvConnections.adapter = connAdapter

        b.etSearchConnection.doAfterTextChanged { text ->
            searchQuery = text?.toString().orEmpty().trim().lowercase()
            applyFilterAndSort()
        }

        b.btnCloseAllConnections.setOnClickListener {
            closeAllConnections()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DashboardDaemonClient.allConnections.collect { list ->
                    if (!isPaused) {
                        rawConnections = list
                        applyFilterAndSort()
                    }
                }
            }
        }
    }

    fun togglePause(): Boolean {
        isPaused = !isPaused
        if (!isPaused) {
            rawConnections = DashboardDaemonClient.allConnections.value
            applyFilterAndSort()
        }
        return isPaused
    }

    fun closeAllConnections() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.btn_close_all)
            .setMessage(R.string.confirm_close_all)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    DashboardDaemonClient.closeAllConnections()
                    Snackbar.make(binding?.root ?: return@launch, "已请求断开全部连接", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun applyFilterAndSort() {
        val b = binding ?: return
        val comparator = Comparator<ConnectionItem> { a, bItem ->
            val res = when (sortMode) {
                0 -> if (a.createdAtMillis != 0L || bItem.createdAtMillis != 0L) {
                    a.createdAtMillis.compareTo(bItem.createdAtMillis)
                } else {
                    a.start.compareTo(bItem.start)
                }
                1 -> a.inboundLabel.compareTo(bItem.inboundLabel, ignoreCase = true)
                2 -> a.upload.compareTo(bItem.upload)
                3 -> a.download.compareTo(bItem.download)
                4 -> a.uploadSpeed.compareTo(bItem.uploadSpeed)
                5 -> a.downloadSpeed.compareTo(bItem.downloadSpeed)
                6 -> a.effectiveSrc.compareTo(bItem.effectiveSrc)
                7 -> a.effectiveDst.compareTo(bItem.effectiveDst)
                8 -> a.matchedRuleOrFinal.compareTo(bItem.matchedRuleOrFinal, ignoreCase = true)
                else -> a.start.compareTo(bItem.start)
            }
            if (isDescending) -res else res
        }

        val filtered = rawConnections.filter { conn ->
            if (conn.isClosed && !showClosed) return@filter false
            if (!conn.isClosed && !showActive) return@filter false

            if (searchQuery.isNotEmpty()) {
                val matchesHost = conn.host.lowercase().contains(searchQuery)
                val matchesDst = conn.effectiveDst.lowercase().contains(searchQuery)
                val matchesSrc = conn.effectiveSrc.lowercase().contains(searchQuery)
                val matchesProc = conn.process.lowercase().contains(searchQuery) ||
                    conn.processPath.lowercase().contains(searchQuery) ||
                    conn.effectiveProcesses.any { it.lowercase().contains(searchQuery) } ||
                    (conn.uid >= 0 && conn.uid.toString().contains(searchQuery))
                val matchesRule = conn.matchedRuleOrFinal.lowercase().contains(searchQuery)
                val matchesOutbound = conn.outboundLabel.lowercase().contains(searchQuery)
                val matchesChain = conn.chains.any { it.lowercase().contains(searchQuery) }
                val matchesInbound = conn.inboundLabel.lowercase().contains(searchQuery)
                val matchesProtocol = conn.protocol.lowercase().contains(searchQuery) ||
                    conn.network.lowercase().contains(searchQuery)
                val matchesName = OutboundNameResolver.getDisplayName(conn.host).lowercase().contains(searchQuery)
                if (!matchesHost && !matchesDst && !matchesSrc && !matchesProc && !matchesRule &&
                    !matchesOutbound && !matchesChain && !matchesInbound && !matchesProtocol && !matchesName
                ) {
                    return@filter false
                }
            }
            true
        }.sortedWith(comparator)

        val activeCount = filtered.count { !it.isClosed }
        val closedCount = filtered.count { it.isClosed }
        b.tvConnectionCount.text = if (showClosed && closedCount > 0) {
            "连接: $activeCount 个活动, $closedCount 个已断开"
        } else {
            getString(R.string.stat_connections, activeCount)
        }

        if (filtered.isEmpty()) {
            b.rvConnections.visibility = View.GONE
            b.tvNoConnections.visibility = View.VISIBLE
        } else {
            b.rvConnections.visibility = View.VISIBLE
            b.tvNoConnections.visibility = View.GONE
            connAdapter.submitList(filtered)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }
}
