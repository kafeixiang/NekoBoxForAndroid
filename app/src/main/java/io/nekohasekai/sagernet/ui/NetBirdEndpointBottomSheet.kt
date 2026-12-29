package io.nekohasekai.sagernet.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.format.Formatter
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.NETBIRD_CONNECTION_CONNECTED
import io.nekohasekai.sagernet.api.NETBIRD_CONNECTION_CONNECTING
import io.nekohasekai.sagernet.api.NETBIRD_CONNECTION_IDLE
import io.nekohasekai.sagernet.api.NETBIRD_CONNECTION_SUSPENDED
import io.nekohasekai.sagernet.api.NETBIRD_EXIT_NODE_DEFAULT
import io.nekohasekai.sagernet.api.NETBIRD_EXIT_NODE_DISABLED
import io.nekohasekai.sagernet.api.NETBIRD_EXIT_NODE_NETWORK
import io.nekohasekai.sagernet.api.NETBIRD_EXIT_NODE_PEER
import io.nekohasekai.sagernet.api.NetBirdEndpointStatus
import io.nekohasekai.sagernet.api.NetBirdExitNodeSelection
import io.nekohasekai.sagernet.api.NetBirdNetwork
import io.nekohasekai.sagernet.api.NetBirdPeer
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class NetBirdEndpointBottomSheet : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_TAG = "arg_tag"

        fun newInstance(tag: String): NetBirdEndpointBottomSheet {
            return NetBirdEndpointBottomSheet().apply {
                arguments = Bundle().apply { putString(ARG_TAG, tag) }
            }
        }
    }

    private var endpointTag: String = ""
    private var rootContainer: LinearLayout? = null
    private var latestStatus: NetBirdEndpointStatus? = null
    private var subscriptionEnded = false
    private var subscriptionError: String? = null
    private var subscriptionJob: Job? = null
    private val pendingNetworks = linkedMapOf<String, Boolean>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        endpointTag = arguments?.getString(ARG_TAG).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = requireContext()
        val pad = dp2px(16)
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        rootContainer = content
        return ScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            addView(content)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        renderContent()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                startSubscription()
            }
        }
    }

    override fun onDestroyView() {
        subscriptionJob?.cancel()
        subscriptionJob = null
        rootContainer = null
        super.onDestroyView()
    }

    private fun startSubscription() {
        subscriptionJob?.cancel()
        subscriptionEnded = false
        subscriptionError = null
        renderContent()
        subscriptionJob = viewLifecycleOwner.lifecycleScope.launch {
            DashboardDaemonClient.subscribeNetBirdStatus(endpointTag)
                .catch { e ->
                    subscriptionError = e.localizedMessage ?: e.message ?: "Error"
                    subscriptionEnded = true
                    renderContent()
                }
                .collect { ep ->
                    latestStatus = ep.copy(peers = ep.sortedPeers())
                    subscriptionEnded = false
                    subscriptionError = null
                    val netMap = ep.networks.associateBy { it.id }
                    pendingNetworks.entries.removeAll { (id, target) ->
                        val actual = netMap[id]
                        actual == null || actual.enabled == target
                    }
                    renderContent()
                }
            if (!subscriptionEnded) {
                subscriptionEnded = true
                renderContent()
            }
        }
    }

    private fun renderContent() {
        val container = rootContainer ?: return
        val context = context ?: return
        container.removeAllViews()

        val displayTitle = OutboundNameResolver.getDisplayName(endpointTag).ifEmpty { "NetBird" }
        container.addView(TextView(context).apply {
            text = displayTitle
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
        })
        container.addView(TextView(context).apply {
            text = getString(R.string.action_netbird)
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
            setPadding(0, dp2px(2), 0, dp2px(12))
        })

        val ep = latestStatus
        val vpnStatus = ep?.status
        val state = vpnStatus?.state.orEmpty()
        val stateText = vpnStatus?.stateText.orEmpty()
        val (statusLabel, statusColorRes) = formatEndpointState(state, stateText)
        container.addView(createInfoRow(getString(R.string.status_status), statusLabel, statusColorRes))

        val errMsg = vpnStatus?.error.orEmpty()
        val lastErrMsg = vpnStatus?.lastError.orEmpty()
        if (errMsg.isNotEmpty()) {
            container.addView(TextView(context).apply {
                text = errMsg
                setTextColor(ContextCompat.getColor(context, R.color.material_red_500))
                textSize = 13f
                setPadding(0, dp2px(6), 0, 0)
            })
        } else if (lastErrMsg.isNotEmpty()) {
            container.addView(TextView(context).apply {
                text = "${getString(R.string.vpn_last_error)}: $lastErrMsg"
                setTextColor(ContextCompat.getColor(context, R.color.material_orange_500))
                textSize = 12f
                setPadding(0, dp2px(4), 0, 0)
            })
        }

        if (subscriptionEnded) {
            val bannerText = subscriptionError?.takeIf { it.isNotBlank() }
                ?: getString(R.string.netbird_status_ended)
            container.addView(TextView(context).apply {
                text = bannerText
                setTextColor(ContextCompat.getColor(context, R.color.material_orange_500))
                textSize = 13f
                setPadding(0, dp2px(8), 0, dp2px(4))
            })
            container.addView(MaterialButton(context).apply {
                text = getString(R.string.netbird_reload)
                setOnClickListener { startSubscription() }
            })
        }

        // Auth challenge actions
        vpnStatus?.authChallenge?.let { ch ->
            val btnRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp2px(8) }
            }
            btnRow.addView(MaterialButton(context).apply {
                text = getString(R.string.netbird_login)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp2px(8)
                }
                setOnClickListener {
                    VpnAuthDialogs.showVpnAuthDialog(
                        context = context,
                        fragmentManager = parentFragmentManager,
                        scope = viewLifecycleOwner.lifecycleScope,
                        endpointTag = endpointTag,
                        protocolName = getString(R.string.action_netbird),
                        challenge = ch,
                    )
                }
            })
            btnRow.addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = getString(R.string.vpn_auth_cancel)
                setOnClickListener {
                    viewLifecycleOwner.lifecycleScope.launch {
                        DashboardDaemonClient.cancelVpnAuthChallenge(endpointTag, ch.id)
                    }
                }
            })
            container.addView(btnRow)
        }

        if (ep == null) return

        // Login button when not connected & no active challenge
        if (vpnStatus?.authChallenge == null && !state.equals("connected", ignoreCase = true) && !state.equals("connecting", ignoreCase = true)) {
            container.addView(MaterialButton(context).apply {
                text = getString(R.string.netbird_login)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp2px(8) }
                setOnClickListener {
                    isEnabled = false
                    viewLifecycleOwner.lifecycleScope.launch {
                        val ok = DashboardDaemonClient.netBirdLogin(endpointTag)
                        if (rootContainer != null) {
                            isEnabled = true
                            if (!ok) {
                                Snackbar.make(rootContainer!!, R.string.error_title, Snackbar.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            })
        }

        // Self device row
        ep.self?.let { selfPeer ->
            addDivider(container)
            container.addView(createActionRow(
                title = getString(R.string.tailscale_this_device),
                subtitle = buildPeerSummary(selfPeer),
            ) {
                showPeerDetailDialog(selfPeer, isSelf = true, registered = ep.registered)
            })
        }

        // Exit Node row
        if (ep.hasExitNodeOptions) {
            addDivider(container)
            container.addView(createActionRow(
                title = getString(R.string.tailscale_exit_node),
                subtitle = formatExitNodeSummary(ep),
            ) {
                showExitNodeDialog(ep)
            })
        }

        // Networks row
        if (ep.networks.isNotEmpty()) {
            addDivider(container)
            val enabledCount = ep.networks.count { pendingNetworks[it.id] ?: it.enabled }
            container.addView(createActionRow(
                title = getString(R.string.netbird_networks),
                subtitle = "$enabledCount / ${ep.networks.size}",
            ) {
                showNetworksDialog(ep)
            })
        }

        // Logout button when registered
        if (ep.registered) {
            addDivider(container)
            container.addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = getString(R.string.netbird_logout)
                setTextColor(ContextCompat.getColor(context, R.color.material_red_500))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp2px(6) }
                setOnClickListener {
                    confirmLogout()
                }
            })
        }

        // Peers section
        addDivider(container)
        container.addView(TextView(context).apply {
            text = "${getString(R.string.netbird_devices)} (${ep.peers.size})"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp2px(6), 0, dp2px(6))
        })

        if (ep.peers.isEmpty()) {
            container.addView(TextView(context).apply {
                text = getString(R.string.netbird_no_devices)
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
                setPadding(0, dp2px(4), 0, dp2px(8))
            })
        } else {
            for (peer in ep.peers) {
                container.addView(createPeerRow(peer) {
                    showPeerDetailDialog(peer, isSelf = false, registered = false)
                })
            }
        }
    }

    private fun confirmLogout() {
        val context = requireContext()
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.netbird_logout)
            .setMessage(OutboundNameResolver.getDisplayName(endpointTag).ifEmpty { "NetBird" })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    val ok = DashboardDaemonClient.netBirdLogout(endpointTag)
                    if (!ok && rootContainer != null) {
                        Snackbar.make(rootContainer!!, R.string.error_title, Snackbar.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun showExitNodeDialog(ep: NetBirdEndpointStatus) {
        val context = requireContext()
        val pad = dp2px(16)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        ep.exitNode?.error?.takeIf { it.isNotBlank() }?.let { err ->
            root.addView(TextView(context).apply {
                text = err
                setTextColor(ContextCompat.getColor(context, R.color.material_red_500))
                textSize = 12f
                setPadding(0, 0, 0, dp2px(8))
            })
        }

        val search = EditText(context).apply {
            hint = getString(android.R.string.search_go)
            isSingleLine = true
        }
        root.addView(search)

        val optionsContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.45f).toInt(),
            )
            addView(optionsContainer)
        })

        val currentSel = ep.exitNode?.selection?.normalized() ?: NetBirdExitNodeSelection()
        val exitPeers = ep.peers.filter { it.exitNodeOption }
        var dialog: androidx.appcompat.app.AlertDialog? = null

        fun applySelection(sel: NetBirdExitNodeSelection) {
            dialog?.dismiss()
            viewLifecycleOwner.lifecycleScope.launch {
                val ok = DashboardDaemonClient.setNetBirdExitNode(endpointTag, sel)
                if (rootContainer != null) {
                    val msg = if (ok) R.string.tailscale_set_exit_node_success else R.string.error_title
                    Snackbar.make(rootContainer!!, msg, Snackbar.LENGTH_SHORT).show()
                }
            }
        }

        fun rebuildList(query: String) {
            optionsContainer.removeAllViews()
            val q = query.trim().lowercase()

            fun addOption(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
                val prefix = if (selected) "✓ " else ""
                optionsContainer.addView(createActionRow(prefix + title, subtitle, onClick))
            }

            if (q.isEmpty()) {
                val defaultSub = ep.exitNode?.defaultExitNode.orEmpty()
                addOption(
                    getString(R.string.netbird_exit_node_default),
                    defaultSub,
                    currentSel.mode == NETBIRD_EXIT_NODE_DEFAULT,
                ) { applySelection(NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_DEFAULT)) }

                addOption(
                    getString(R.string.netbird_exit_node_disabled),
                    "",
                    currentSel.mode == NETBIRD_EXIT_NODE_DISABLED,
                ) { applySelection(NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_DISABLED)) }
            }

            val matchingNetworks = ep.exitNodes.filter { q.isEmpty() || it.id.lowercase().contains(q) }
            if (matchingNetworks.isNotEmpty()) {
                optionsContainer.addView(TextView(context).apply {
                    text = getString(R.string.netbird_exit_node_networks)
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
                    setPadding(0, dp2px(10), 0, dp2px(4))
                })
                for (net in matchingNetworks) {
                    val sel = NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_NETWORK, networkID = net.id)
                    val activeTags = buildActiveExitTags(ep, sel)
                    addOption(
                        net.id,
                        activeTags,
                        currentSel.mode == NETBIRD_EXIT_NODE_NETWORK && currentSel.networkID == net.id,
                    ) { applySelection(sel) }
                }
            }

            val matchingPeers = exitPeers.filter {
                q.isEmpty() ||
                    it.displayName.lowercase().contains(q) ||
                    it.fqdn.lowercase().contains(q) ||
                    it.netBirdIPs.any { ip -> ip.lowercase().contains(q) }
            }
            if (matchingPeers.isNotEmpty()) {
                optionsContainer.addView(TextView(context).apply {
                    text = getString(R.string.netbird_exit_node_peers)
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
                    setPadding(0, dp2px(10), 0, dp2px(4))
                })
                for (peer in matchingPeers) {
                    val sel = NetBirdExitNodeSelection(mode = NETBIRD_EXIT_NODE_PEER, publicKey = peer.publicKey)
                    val parts = buildList {
                        peer.netBirdIPs.firstOrNull()?.let(::add)
                        val activeTags = buildActiveExitTags(ep, sel)
                        if (activeTags.isNotEmpty()) add(activeTags)
                    }
                    addOption(
                        peer.displayName,
                        parts.joinToString(" · "),
                        currentSel.mode == NETBIRD_EXIT_NODE_PEER && currentSel.publicKey == peer.publicKey,
                    ) { applySelection(sel) }
                }
            }
        }

        rebuildList("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = rebuildList(s?.toString().orEmpty())
        })

        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.tailscale_exit_node)
            .setView(root)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showNetworksDialog(ep: NetBirdEndpointStatus) {
        val context = requireContext()
        val pad = dp2px(16)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        if (ep.networks.isEmpty()) {
            container.addView(TextView(context).apply {
                text = getString(R.string.netbird_no_networks)
            })
        } else {
            for (net in ep.networks) {
                container.addView(createNetworkToggleRow(net))
            }
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.netbird_networks)
            .setView(ScrollView(context).apply { addView(container) })
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun createNetworkToggleRow(net: NetBirdNetwork): View {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp2px(8), 0, dp2px(8))
        }
        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp2px(8)
            }
        }
        textCol.addView(TextView(context).apply {
            text = net.id
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        })
        val routeSummary = net.routes.mapNotNull { r ->
            when {
                r.prefix.isNotBlank() -> r.prefix
                r.domains.isNotEmpty() -> r.domains.joinToString(", ")
                r.addresses.isNotEmpty() -> r.addresses.joinToString(", ")
                else -> null
            }
        }.joinToString(" · ")
        if (routeSummary.isNotBlank()) {
            textCol.addView(TextView(context).apply {
                text = routeSummary
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
            })
        }
        val toggle = MaterialSwitch(context).apply {
            isChecked = pendingNetworks[net.id] ?: net.enabled
            setOnCheckedChangeListener { button, checked ->
                button.isEnabled = false
                pendingNetworks[net.id] = checked
                viewLifecycleOwner.lifecycleScope.launch {
                    val ok = DashboardDaemonClient.setNetBirdNetworks(endpointTag, listOf(net.id), checked)
                    button.isEnabled = true
                    if (!ok) {
                        pendingNetworks.remove(net.id)
                        button.isChecked = !checked
                        rootContainer?.let {
                            Snackbar.make(it, R.string.error_title, Snackbar.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        row.addView(textCol)
        row.addView(toggle)
        return row
    }

    private fun showPeerDetailDialog(peer: NetBirdPeer, isSelf: Boolean, registered: Boolean) {
        val context = requireContext()
        val pad = dp2px(16)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        if (peer.formattedFqdn.isNotBlank()) {
            container.addView(createCopyableRow(getString(R.string.netbird_fqdn), peer.formattedFqdn))
        }
        if (peer.netBirdIPs.isNotEmpty()) {
            container.addView(createCopyableRow(getString(R.string.netbird_addresses), peer.netBirdIPs.joinToString("\n")))
        }
        if (!isSelf) {
            val (connLabel, connColor) = formatConnectionState(peer.connection)
            container.addView(createInfoRow(getString(R.string.status_status), connLabel, connColor))
            if (peer.relayed) {
                container.addView(createInfoRow(getString(R.string.netbird_relayed), getString(R.string.yes)))
            }
            if (peer.endpoint.isNotBlank()) {
                container.addView(createCopyableRow(getString(R.string.tailscale_ping_endpoint), peer.endpoint))
            }
            if (peer.relayServer.isNotBlank()) {
                container.addView(createCopyableRow(getString(R.string.netbird_relay_server), peer.relayServer))
            }
            if (peer.rxBytes > 0L || peer.txBytes > 0L) {
                container.addView(createInfoRow(getString(R.string.tailscale_received), Formatter.formatFileSize(context, peer.rxBytes)))
                container.addView(createInfoRow(getString(R.string.tailscale_transmitted), Formatter.formatFileSize(context, peer.txBytes)))
            }
            if (peer.exitNodeOption || peer.exitNode) {
                val exitLabel = if (peer.exitNode) getString(R.string.tailscale_active) else getString(R.string.netbird_available)
                container.addView(createInfoRow(getString(R.string.tailscale_exit_node), exitLabel))
            }
        }
        if (peer.agentVersion.isNotBlank()) {
            container.addView(createInfoRow(getString(R.string.netbird_agent_version), peer.agentVersion))
        }
        if (peer.publicKey.isNotBlank()) {
            container.addView(createCopyableRow(getString(R.string.netbird_public_key), peer.publicKey))
        }

        // Live ping section for remote peers
        var pingJob: Job? = null
        if (!isSelf && peer.publicKey.isNotBlank()) {
            addDivider(container)
            val tvPingStatus = TextView(context).apply {
                text = getString(R.string.tailscale_ping_no_data)
                textSize = 13f
                setPadding(0, dp2px(6), 0, dp2px(6))
            }
            container.addView(tvPingStatus)

            val btnPing = MaterialButton(context).apply {
                text = "${getString(R.string.tailscale_ping)} · ${getString(R.string.tailscale_ping_start)}"
            }
            btnPing.setOnClickListener {
                if (pingJob?.isActive == true) {
                    pingJob?.cancel()
                    pingJob = null
                    btnPing.text = "${getString(R.string.tailscale_ping)} · ${getString(R.string.tailscale_ping_start)}"
                    return@setOnClickListener
                }
                btnPing.text = getString(R.string.tailscale_ping_stop)
                tvPingStatus.text = getString(R.string.tailscale_ping_connecting)
                pingJob = viewLifecycleOwner.lifecycleScope.launch {
                    DashboardDaemonClient.startNetBirdPing(endpointTag, peer.publicKey)
                        .catch { e ->
                            tvPingStatus.text = e.localizedMessage ?: e.message ?: "Ping error"
                            btnPing.text = "${getString(R.string.tailscale_ping)} · ${getString(R.string.tailscale_ping_start)}"
                        }
                        .collect { res ->
                            tvPingStatus.text = if (res.error.isNotBlank()) {
                                res.error
                            } else {
                                val ms = res.latencyMs.roundToInt().coerceAtLeast(0)
                                val path = if (res.isDirect) {
                                    "${getString(R.string.tailscale_ping_direct)} ${res.endpoint}".trim()
                                } else {
                                    "${getString(R.string.netbird_relayed)} ${res.relayServer}".trim()
                                }
                                "${getString(R.string.netbird_ping_latency, ms)} · $path"
                            }
                        }
                    btnPing.text = "${getString(R.string.tailscale_ping)} · ${getString(R.string.tailscale_ping_start)}"
                }
            }
            container.addView(btnPing)
        }

        val builder = MaterialAlertDialogBuilder(context)
            .setTitle(peer.displayName)
            .setView(ScrollView(context).apply { addView(container) })
            .setPositiveButton(android.R.string.ok, null)
            .setOnDismissListener { pingJob?.cancel() }

        if (isSelf && registered) {
            builder.setNegativeButton(R.string.netbird_logout) { _, _ ->
                confirmLogout()
            }
        }
        builder.show()
    }

    private fun buildActiveExitTags(ep: NetBirdEndpointStatus, sel: NetBirdExitNodeSelection): String {
        val tags = buildList {
            ep.exitNode?.ipv4?.takeIf { sel.matchesActiveNode(it) }?.let { add("IPv4") }
            ep.exitNode?.ipv6?.takeIf { sel.matchesActiveNode(it) }?.let { add("IPv6") }
        }
        return if (tags.isNotEmpty()) "${getString(R.string.tailscale_active)} (${tags.joinToString("/")})" else ""
    }

    private fun formatExitNodeSummary(ep: NetBirdEndpointStatus): String {
        val current = ep.exitNode
        val active = buildList {
            current?.ipv4?.let { add(ep.peerName(it.publicKey)) }
            current?.ipv6?.let { add(ep.peerName(it.publicKey)) }
        }.distinct()
        val selection = current?.selection?.normalized() ?: NetBirdExitNodeSelection()
        return when {
            active.isNotEmpty() -> active.joinToString(", ")
            selection.mode == NETBIRD_EXIT_NODE_DISABLED -> getString(R.string.netbird_exit_node_disabled)
            !current?.error.isNullOrBlank() -> getString(R.string.netbird_unavailable)
            selection.mode == NETBIRD_EXIT_NODE_DEFAULT && current?.defaultExitNode.isNullOrBlank() ->
                getString(R.string.netbird_exit_node_default)
            ep.exitNodeSelectionName.isNotBlank() -> ep.exitNodeSelectionName
            else -> getString(R.string.vpn_status_stopped)
        }
    }

    private fun buildPeerSummary(peer: NetBirdPeer): String {
        val parts = buildList {
            peer.netBirdIPs.firstOrNull()?.let(::add)
            if (peer.exitNodeOption) add(getString(R.string.tailscale_exit_node))
            if (peer.expired) add(getString(R.string.tailscale_expired))
        }
        return parts.joinToString(" · ")
    }

    private fun formatEndpointState(state: String, stateText: String): Pair<String, Int> = when (state.lowercase()) {
        "connected" -> getString(R.string.vpn_status_connected) to R.color.material_green_500
        "auth-pending", "auth_pending" -> getString(R.string.vpn_status_auth_pending) to R.color.material_orange_500
        "suspended" -> getString(R.string.netbird_suspended) to R.color.material_grey_500
        "stopped" -> getString(R.string.vpn_status_stopped) to R.color.material_grey_500
        "error" -> getString(R.string.vpn_status_error) to R.color.material_red_500
        else -> stateText.ifEmpty { getString(R.string.vpn_status_connecting) } to R.color.material_grey_600
    }

    private fun formatConnectionState(connection: String): Pair<String, Int> = when (connection.lowercase()) {
        NETBIRD_CONNECTION_CONNECTED -> getString(R.string.vpn_status_connected) to R.color.material_green_500
        NETBIRD_CONNECTION_CONNECTING -> getString(R.string.vpn_status_connecting) to R.color.material_orange_500
        NETBIRD_CONNECTION_IDLE -> getString(R.string.netbird_idle) to R.color.material_grey_600
        NETBIRD_CONNECTION_SUSPENDED -> getString(R.string.netbird_suspended) to R.color.material_grey_500
        else -> connection.ifEmpty { getString(R.string.tailscale_offline) } to R.color.material_grey_500
    }

    private fun addDivider(container: LinearLayout) {
        val context = requireContext()
        container.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, dp2px(8), 0, dp2px(8))
            }
            setBackgroundColor(ContextCompat.getColor(context, R.color.material_grey_300))
        })
    }

    private fun createInfoRow(label: String, value: String, valueColorRes: Int? = null): View {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp2px(4), 0, dp2px(4))
        }
        row.addView(TextView(context).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
            textSize = 13f
        })
        row.addView(TextView(context).apply {
            text = value
            textSize = 13f
            if (valueColorRes != null) {
                setTextColor(ContextCompat.getColor(context, valueColorRes))
                typeface = Typeface.DEFAULT_BOLD
            }
        })
        return row
    }

    private fun createCopyableRow(label: String, value: String): View {
        val context = requireContext()
        return createActionRow(label, value) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText(label, value))
            rootContainer?.let {
                Snackbar.make(it, R.string.netbird_copied, Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    private fun createActionRow(title: String, subtitle: String, onClick: () -> Unit): View {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(4), dp2px(8), dp2px(4), dp2px(8))
            isClickable = true
            isFocusable = true
            val outValue = android.util.TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
            setBackgroundResource(outValue.resourceId)
            setOnClickListener { onClick() }
        }
        row.addView(TextView(context).apply {
            text = title
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        })
        if (subtitle.isNotBlank()) {
            row.addView(TextView(context).apply {
                text = subtitle
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
            })
        }
        return row
    }

    private fun createPeerRow(peer: NetBirdPeer, onClick: () -> Unit): View {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp2px(4), dp2px(8), dp2px(4), dp2px(8))
            isClickable = true
            isFocusable = true
            val outValue = android.util.TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
            setBackgroundResource(outValue.resourceId)
            setOnClickListener { onClick() }
        }
        val left = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        left.addView(TextView(context).apply {
            text = peer.displayName
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        })
        val summary = buildPeerSummary(peer)
        if (summary.isNotBlank()) {
            left.addView(TextView(context).apply {
                text = summary
                textSize = 12f
                setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
            })
        }
        val (connLabel, connColor) = formatConnectionState(peer.connection)
        row.addView(left)
        row.addView(TextView(context).apply {
            text = connLabel
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ContextCompat.getColor(context, connColor))
        })
        return row
    }
}
