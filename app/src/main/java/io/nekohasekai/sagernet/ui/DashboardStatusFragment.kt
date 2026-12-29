package io.nekohasekai.sagernet.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.NetworkInterfaceInfo
import io.nekohasekai.sagernet.api.TailscaleEndpointStatus
import io.nekohasekai.sagernet.api.VpnEndpointStatus
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.LayoutDashboardStatusBinding
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.utils.DashboardPalette
import io.nekohasekai.sagernet.utils.DashboardThemeColors
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DashboardStatusFragment : NamedFragment(R.layout.layout_dashboard_status) {

    override fun name0(): String = app.getString(R.string.tab_status)

    enum class Widget(
        val id: String,
        @StringRes val titleRes: Int,
        val isSmall: Boolean = false,
    ) {
        PROXY_SPEED("proxySpeed", R.string.speed_proxy, isSmall = true),
        DIRECT_SPEED("directSpeed", R.string.speed_direct, isSmall = true),
        TRAFFIC_USAGE("trafficUsage", R.string.dashboard_traffic_usage),
        STATUS("status", R.string.card_system_stats, isSmall = true),
        SOURCE_ADDRESS("sourceAddress", R.string.card_source_address, isSmall = true),
        EXIT_IP("exitIP", R.string.card_exit_ip),
        CLASH_MODE("clashMode", R.string.clash_mode, isSmall = true),
        SYSTEM_PROXY("systemProxy", R.string.system_proxy, isSmall = true),
        TAILSCALE("tailscale", R.string.tailscale_title),
        VPN_ENDPOINTS("vpnEndpoints", R.string.vpn_endpoints),
        NETWORK_INTERFACES("networkInterfaces", R.string.network_interfaces),
    }

    private data class WidgetBinding(
        val widget: Widget,
        val card: MaterialCardView,
        val hideBadge: View,
    )

    private data class VpnEndpointUiItem(
        val tag: String,
        val protocolName: String,
        val state: String,
        val stateText: String,
        val error: String,
        val lastError: String,
        val onAuthClick: (() -> Unit)?,
        val onCancelAuthClick: (() -> Unit)?,
        val onManageClick: (() -> Unit)? = null,
        val tunnelRows: List<Pair<String, String>>,
    )

    private var binding: LayoutDashboardStatusBinding? = null
    private var widgetBindings: List<WidgetBinding> = emptyList()
    private var palette: DashboardPalette? = null
    private val hiddenWidgets = mutableSetOf<String>()
    private val timestampFormatter by lazy { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
    var isEditingMode = false
        private set

    private var isSourceMasked = true
    private var isExitIPMasked = false
    private var isInterfacesMasked = true

    private var networkInterfacesList = listOf<NetworkInterfaceInfo>()

    fun toggleEditMode(): Boolean {
        isEditingMode = !isEditingMode
        updateWidgetVisibilityAndEditBadges()
        return isEditingMode
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val b = LayoutDashboardStatusBinding.bind(view)
        binding = b
        widgetBindings = listOf(
            WidgetBinding(Widget.PROXY_SPEED, b.cardProxySpeed, b.badgeHideProxySpeed),
            WidgetBinding(Widget.DIRECT_SPEED, b.cardDirectSpeed, b.badgeHideDirectSpeed),
            WidgetBinding(Widget.TRAFFIC_USAGE, b.cardTrafficUsage, b.badgeHideTrafficUsage),
            WidgetBinding(Widget.STATUS, b.cardCoreStatus, b.badgeHideCoreStatus),
            WidgetBinding(Widget.SOURCE_ADDRESS, b.cardSourceAddress, b.badgeHideSourceAddress),
            WidgetBinding(Widget.EXIT_IP, b.cardExitIP, b.badgeHideExitIP),
            WidgetBinding(Widget.CLASH_MODE, b.cardClashMode, b.badgeHideClashMode),
            WidgetBinding(Widget.TAILSCALE, b.cardTailscale, b.badgeHideTailscale),
            WidgetBinding(Widget.VPN_ENDPOINTS, b.cardVpnEndpoints, b.badgeHideVpnEndpoints),
            WidgetBinding(Widget.NETWORK_INTERFACES, b.cardNetworkInterfaces, b.badgeHideNetworkInterfaces),
        )
        val p = DashboardThemeColors.resolve(requireContext())
        palette = p
        applyThemePalette(b, p)

        loadHiddenWidgets()

        // 1. Setup Hide Badges
        for (wb in widgetBindings) {
            setupHideBadge(wb.hideBadge, wb.widget.id)
        }

        // 2. Source Address Mask & Copy
        b.btnToggleSourceMask.setOnClickListener {
            isSourceMasked = !isSourceMasked
            b.btnToggleSourceMask.setImageResource(
                if (isSourceMasked) R.drawable.ic_baseline_visibility_off_24 else R.drawable.ic_baseline_visibility_24
            )
            updateSourceAddressUI()
        }
        b.tvSourceIPv4.setOnClickListener {
            copyToClipboard("IPv4", DashboardDaemonClient.getLocalIPv4() ?: "")
        }
        b.tvSourceIPv6.setOnClickListener {
            copyToClipboard("IPv6", DashboardDaemonClient.getLocalIPv6() ?: "")
        }
        updateSourceAddressUI()

        // 3. Exit IP Detection & Mask
        val refreshExitIp = View.OnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                DashboardDaemonClient.detectExitIP()
            }
        }
        b.cardExitIP.setOnClickListener(refreshExitIp)
        b.btnRefreshExitIP.setOnClickListener(refreshExitIp)
        b.btnRefreshExitIPWrap.setOnClickListener(refreshExitIp)
        b.btnToggleExitIPMask.setOnClickListener {
            isExitIPMasked = !isExitIPMasked
            b.btnToggleExitIPMask.setImageResource(
                if (isExitIPMasked) R.drawable.ic_baseline_visibility_off_24 else R.drawable.ic_baseline_visibility_24
            )
            updateExitIPUI(DashboardDaemonClient.exitIPState.value)
        }

        // 4. Clash Routing Mode (dynamic from core, 1:1 with husi)
        updateClashModeUI(
            DashboardDaemonClient.clashModes.value,
            DashboardDaemonClient.clashMode.value,
        )

        // 5. Network Interfaces Mask Toggle
        b.btnToggleInterfacesMask.setOnClickListener {
            isInterfacesMasked = !isInterfacesMasked
            b.btnToggleInterfacesMask.setImageResource(
                if (isInterfacesMasked) R.drawable.ic_baseline_visibility_off_24 else R.drawable.ic_baseline_visibility_24
            )
            bindNetworkInterfaces(networkInterfacesList)
        }

        loadNetworkInterfaces()

        // 7. Observe state flows
        observeData()

        updateWidgetVisibilityAndEditBadges()
    }

    override fun onResume() {
        super.onResume()
        updateSourceAddressUI()
        loadNetworkInterfaces()
    }

    private fun applyThemePalette(b: LayoutDashboardStatusBinding, p: DashboardPalette) {
        b.scrollStatusRoot.setBackgroundColor(p.canvasBg)

        val strokePx = dp2px(1)
        for (wb in widgetBindings) {
            wb.card.strokeColor = p.cardStroke
            wb.card.strokeWidth = strokePx
            wb.card.cardElevation = 0f
            wb.card.setCardBackgroundColor(p.cardBg)
        }

        // Speed cards & charts
        b.dotProxySpeed.background = DashboardThemeColors.circleDrawable(p.readableAccent)
        b.dotDirectSpeed.background = DashboardThemeColors.circleDrawable(p.directColor)
        b.tvProxyActiveBadge.background = DashboardThemeColors.roundedDrawable(p.pillTrackBg, dpToPx(999).toFloat())
        b.tvProxyActiveBadge.setTextColor(p.readableAccent)
        b.tvProxyRxRate.setTextColor(p.textPrimary)
        b.tvProxyTxRate.setTextColor(p.readableAccent)
        b.tvDirectRxRate.setTextColor(p.textPrimary)
        b.tvDirectTxRate.setTextColor(p.directColor)
        b.chartProxySpeed.lineColor = p.readableAccent
        b.chartProxySpeed.baselineColor = p.cardStroke
        b.chartDirectSpeed.lineColor = p.directColor
        b.chartDirectSpeed.baselineColor = p.cardStroke

        // Donut traffic card
        b.donutTraffic.uploadColor = p.readableAccent
        b.donutTraffic.downloadColor = p.donutSecondaryColor
        b.donutTraffic.trackColor = p.pillTrackBg
        b.donutTraffic.labelColor = p.textSecondary
        b.donutTraffic.valueColor = p.textPrimary
        b.dotTxLegend.background = DashboardThemeColors.circleDrawable(p.readableAccent)
        b.dotRxLegend.background = DashboardThemeColors.circleDrawable(p.donutSecondaryColor)
        b.dotTotalLegend.background = DashboardThemeColors.circleDrawable(p.pillTrackBg)

        // Core stats & Exit IP pills
        b.tvActiveConnections.setTextColor(p.readableAccent)
        b.btnToggleExitIPMask.background = DashboardThemeColors.roundedDrawable(p.pillTrackBg, dpToPx(8).toFloat())
        b.btnToggleExitIPMask.imageTintList = ColorStateList.valueOf(p.readableAccent)
        b.btnRefreshExitIPWrap.background = DashboardThemeColors.roundedDrawable(p.primary, dpToPx(8).toFloat())
        b.btnRefreshExitIP.imageTintList = ColorStateList.valueOf(p.onPrimary)
        b.pbExitIPLoading.indeterminateTintList = ColorStateList.valueOf(p.onPrimary)

        // Clash Mode
        b.layoutClashModeButtons.background = null
    }

    fun resetDashboardWidgets() {
        hiddenWidgets.clear()
        saveHiddenWidgets()
        updateWidgetVisibilityAndEditBadges()
    }

    private fun loadHiddenWidgets() {
        hiddenWidgets.clear()
        val saved = DataStore.dashboardHiddenWidgets
        if (saved.isNotBlank()) {
            val raw = saved.split(',').filter { it.isNotBlank() }.toMutableSet()
            if ("openConnect" in raw && "openVPN" in raw) {
                raw.add(Widget.VPN_ENDPOINTS.id)
            }
            raw.remove("openConnect")
            raw.remove("openVPN")
            hiddenWidgets.addAll(raw)
        }
    }

    private fun saveHiddenWidgets() {
        DataStore.dashboardHiddenWidgets = hiddenWidgets.joinToString(",")
    }

    private fun setupHideBadge(badge: View, widgetId: String) {
        badge.elevation = dpToPx(8).toFloat()
        badge.setOnClickListener {
            hiddenWidgets.add(widgetId)
            saveHiddenWidgets()
            updateWidgetVisibilityAndEditBadges()
        }
    }

    private fun selectClashMode(mode: String) {
        DashboardDaemonClient.exitIPState.value = DashboardDaemonClient.exitIPState.value.copy(isLoading = true)
        viewLifecycleOwner.lifecycleScope.launch {
            DashboardDaemonClient.setClashMode(mode)
        }
    }

    private fun formatClashModeLabel(mode: String): String {
        return when (mode.lowercase()) {
            "rule" -> getString(R.string.mode_rule)
            "global" -> getString(R.string.mode_global)
            "direct" -> getString(R.string.mode_direct)
            else -> mode
        }
    }

    private fun updateClashModeUI(modes: List<String>, currentMode: String) {
        val b = binding ?: return
        val p = palette ?: DashboardThemeColors.resolve(requireContext()).also { palette = it }
        val container = b.layoutClashModeButtons
        container.removeAllViews()

        if (modes.isEmpty()) {
            container.visibility = View.GONE
            return
        }

        container.visibility = View.VISIBLE
        val context = requireContext()
        val outlineColor = androidx.core.graphics.ColorUtils.setAlphaComponent(p.textSecondary, 88)
        modes.forEachIndexed { index, mode ->
            val isSelected = mode == currentMode || mode.equals(currentMode, ignoreCase = true)
            val btn = MaterialButton(
                context,
                null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle,
            ).apply {
                text = formatClashModeLabel(mode)
                textSize = 13f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                minHeight = dpToPx(40)
                minimumHeight = dpToPx(40)
                insetTop = 0
                insetBottom = 0
                cornerRadius = dpToPx(20)
                setPadding(dpToPx(12), 0, dpToPx(12), 0)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    if (index > 0) topMargin = dpToPx(8)
                }
                if (isSelected) {
                    backgroundTintList = ColorStateList.valueOf(p.primary)
                    setTextColor(ColorStateList.valueOf(p.onPrimary))
                    strokeWidth = 0
                    elevation = 0f
                } else {
                    backgroundTintList = ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
                    setTextColor(ColorStateList.valueOf(p.textPrimary))
                    strokeWidth = dpToPx(1)
                    strokeColor = ColorStateList.valueOf(outlineColor)
                    elevation = 0f
                }
                isEnabled = !isSelected
                setOnClickListener { selectClashMode(mode) }
            }
            container.addView(btn)
        }
    }

    private fun loadNetworkInterfaces() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val list = DashboardDaemonClient.getActiveNetworkInterfaces()
            withContext(Dispatchers.Main) {
                networkInterfacesList = list
                bindNetworkInterfaces(list)
            }
        }
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    DashboardDaemonClient.speedStats.collect { stats ->
                        val b = binding ?: return@collect
                        val context = requireContext()
                        b.tvProxyTxRate.text = "▲ " + Formatter.formatFileSize(context, stats.txRateProxy) + "/s"
                        b.tvProxyRxRate.text = "▼ " + Formatter.formatFileSize(context, stats.rxRateProxy) + "/s"
                        b.tvDirectTxRate.text = "▲ " + Formatter.formatFileSize(context, stats.txRateDirect) + "/s"
                        b.tvDirectRxRate.text = "▼ " + Formatter.formatFileSize(context, stats.rxRateDirect) + "/s"
                        b.tvProxyActiveBadge.visibility = if (stats.txRateProxy + stats.rxRateProxy > 0L) View.VISIBLE else View.GONE

                        val txTotal = stats.txTotal
                        val rxTotal = stats.rxTotal
                        val total = txTotal + rxTotal
                        val totalFormatted = Formatter.formatFileSize(context, total)
                        b.tvTxTotal.text = Formatter.formatFileSize(context, txTotal)
                        b.tvRxTotal.text = Formatter.formatFileSize(context, rxTotal)
                        b.tvTotalUsage.text = totalFormatted
                        b.donutTraffic.setTraffic(txTotal, rxTotal, totalFormatted, getString(R.string.dashboard_traffic_total))
                    }
                }

                launch {
                    DashboardDaemonClient.proxySpeedHistory.collect { history ->
                        binding?.chartProxySpeed?.setData(history)
                    }
                }

                launch {
                    DashboardDaemonClient.directSpeedHistory.collect { history ->
                        binding?.chartDirectSpeed?.setData(history)
                    }
                }

                launch {
                    DashboardDaemonClient.memoryInUse.collect { mem ->
                        val b = binding ?: return@collect
                        b.tvMemory.text = Formatter.formatFileSize(requireContext(), mem)
                    }
                }

                launch {
                    DashboardDaemonClient.goroutinesCount.collect { count ->
                        binding?.tvGoroutines?.text = count.toString()
                    }
                }

                launch {
                    DashboardDaemonClient.activeConnections.collect { conns ->
                        binding?.tvActiveConnections?.text = conns.size.toString()
                    }
                }

                launch {
                    DashboardDaemonClient.exitIPState.collect { info ->
                        updateExitIPUI(info)
                    }
                }

                launch {
                    combine(
                        DashboardDaemonClient.clashModes,
                        DashboardDaemonClient.clashMode,
                        ::Pair,
                    ).collect { (modes, mode) ->
                        updateClashModeUI(modes, mode)
                        updateWidgetVisibilityAndEditBadges()
                    }
                }

                launch {
                    DashboardDaemonClient.tailscaleEndpoints.collect { endpoints ->
                        bindTailscaleCard(endpoints)
                        updateWidgetVisibilityAndEditBadges()
                    }
                }

                launch {
                    DashboardDaemonClient.vpnEndpoints.collect { endpoints ->
                        bindVpnEndpointsCard(endpoints)
                        updateWidgetVisibilityAndEditBadges()
                    }
                }
            }
        }
    }

    private fun updateSourceAddressUI() {
        val b = binding ?: return
        val v4 = DashboardDaemonClient.getLocalIPv4() ?: "无"
        val v6 = DashboardDaemonClient.getLocalIPv6() ?: "无"

        b.tvSourceIPv4.text = if (isSourceMasked && v4 != "无") maskIp(v4) else v4
        b.tvSourceIPv6.text = if (isSourceMasked && v6 != "无") maskIp(v6) else v6
    }

    private fun countryEmoji(code: String): String? {
        val normalized = code.uppercase()
        if (normalized.length != 2 || normalized.any { it !in 'A'..'Z' }) {
            return null
        }
        return buildString {
            for (letter in normalized) {
                val value = 0x1F1E6 + (letter - 'A') - 0x10000
                append((0xD800 + value / 1024).toChar())
                append((0xDC00 + value % 1024).toChar())
            }
        }
    }

    private fun updateExitIPUI(info: io.nekohasekai.sagernet.api.ExitIPInfo) {
        val b = binding ?: return
        b.pbExitIPLoading.visibility = if (info.isLoading) View.VISIBLE else View.GONE
        b.btnRefreshExitIP.visibility = if (info.isLoading) View.INVISIBLE else View.VISIBLE

        if (info.error != null) {
            b.tvExitIPTitle.text = getString(R.string.card_exit_ip)
            b.tvExitIP.text = info.error
            b.tvExitIPLocation.text = getString(R.string.ip_detect_tap)
        } else if (info.ip != null) {
            val displayIp = if (isExitIPMasked) maskIp(info.ip) else info.ip
            b.tvExitIP.text = displayIp
            val flag = if (info.countryCode.isNotBlank()) countryEmoji(info.countryCode) else null
            val countryHeader = listOfNotNull(flag, info.country.ifEmpty { info.countryCode.ifEmpty { null } }).joinToString(" ")
            b.tvExitIPTitle.text = if (countryHeader.isNotEmpty()) {
                "${getString(R.string.card_exit_ip)} · $countryHeader"
            } else {
                getString(R.string.card_exit_ip)
            }
            val cityOrCountry = info.city.ifEmpty { info.country.ifEmpty { info.countryCode } }
            b.tvExitIPLocation.text = cityOrCountry.ifEmpty { getString(R.string.ip_detect_tap) }
        } else {
            b.tvExitIPTitle.text = getString(R.string.card_exit_ip)
            b.tvExitIP.text = if (isExitIPMasked) "*.*.*.*" else "点击检测"
            b.tvExitIPLocation.text = getString(R.string.ip_detect_tap)
        }
    }

    private fun maskIp(ip: String): String {
        return if (':' in ip) "*::*" else "*.*.*.*"
    }

    private fun copyToClipboard(label: String, text: String) {
        if (text.isEmpty() || text == "无" || text.startsWith("*")) return
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Snackbar.make(binding!!.root, R.string.copied_to_clipboard, Snackbar.LENGTH_SHORT).show()
    }

    // --- Tailscale Card (1:1 with TailscaleStatusSection) ---

    private fun bindTailscaleCard(endpoints: List<TailscaleEndpointStatus>) {
        val b = binding ?: return
        val container = b.layoutTailscaleEndpoints
        container.removeAllViews()

        if (endpoints.isEmpty()) {
            b.tvTailscalePlaceholder.visibility = if (isEditingMode) View.VISIBLE else View.GONE
            return
        }
        b.tvTailscalePlaceholder.visibility = View.GONE

        val context = requireContext()
        for ((index, ep) in endpoints.withIndex()) {
            if (index > 0) {
                val divider = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        1
                    ).apply {
                        setMargins(0, dpToPx(8), 0, dpToPx(8))
                    }
                    setBackgroundColor(ContextCompat.getColor(context, R.color.material_grey_300))
                }
                container.addView(divider)
            }

            val row = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                val outValue = android.util.TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                setBackgroundResource(outValue.resourceId)
                isClickable = true
                isFocusable = true
                setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8))
                setOnClickListener {
                    TailscaleEndpointBottomSheet.newInstance(ep.tag)
                        .show(parentFragmentManager, "tailscale_endpoint")
                }
            }

            // Line 1: Resolved Endpoint Display Name
            val tvTag = TextView(context).apply {
                text = OutboundNameResolver.getDisplayName(ep.tag)
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Subtitle1)
                typeface = Typeface.DEFAULT_BOLD
            }
            row.addView(tvTag)

            // Line 2: 状态 row
            val stateRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dpToPx(4) }
            }

            val tvStateLabel = TextView(context).apply {
                text = getString(R.string.status_status)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setTextColor(ContextCompat.getColor(context, R.color.material_grey_600))
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
            }
            stateRow.addView(tvStateLabel)

            val (stateText, stateColor) = when (ep.backendState.lowercase()) {
                "running" -> getString(R.string.vpn_status_connected) to R.color.material_green_500
                "needslogin" -> getString(R.string.vpn_status_auth_pending) to R.color.material_orange_500
                "stopped" -> getString(R.string.vpn_status_stopped) to R.color.material_grey_500
                else -> ep.stateText.ifEmpty { ep.backendState } to R.color.material_grey_500
            }

            val tvStateVal = TextView(context).apply {
                text = stateText
                setTextColor(ContextCompat.getColor(context, stateColor))
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
                typeface = Typeface.DEFAULT_BOLD
            }
            stateRow.addView(tvStateVal)
            row.addView(stateRow)

            // Line 3: Unread file count
            if (ep.unreadFileCount > 0) {
                val tvUnread = TextView(context).apply {
                    text = getString(R.string.tailscale_unread_count, ep.unreadFileCount)
                    setTextColor(ContextCompat.getColor(context, R.color.material_blue_500))
                    setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dpToPx(4) }
                }
                row.addView(tvUnread)
            }

            container.addView(row)
        }
    }

    // --- Unified VPN Endpoints Card (OpenConnect / OpenVPN / IKEv2 / SSTP) ---

    private fun bindVpnEndpointsCard(endpoints: List<VpnEndpointStatus>) {
        val b = binding ?: return
        val context = requireContext()
        bindVpnEndpointCard(
            container = b.layoutVpnEndpoints,
            placeholder = b.tvVpnEndpointsPlaceholder,
            items = endpoints.map { ep ->
                val challenge = ep.authChallenge
                val protocol = ep.protocolName.ifBlank { ep.endpointType.ifBlank { "VPN" } }
                val rows = buildList {
                    ep.tunnelInfo?.let { info ->
                        if (info.server.isNotEmpty()) add(getString(R.string.server_address) to info.server)
                        if (info.flavor.isNotEmpty()) add(getString(R.string.vpn_tunnel_flavor) to info.flavor)
                        if (info.transport.isNotEmpty()) add(getString(R.string.transport) to info.transport)
                        if (info.network.isNotEmpty()) add(getString(R.string.network) to info.network)
                        if (info.cipher.isNotEmpty()) add(getString(R.string.cipher) to info.cipher)
                        if (info.authMethod.isNotEmpty()) add(getString(R.string.vpn_tunnel_auth_method) to info.authMethod)
                        if (info.localAddress.isNotEmpty()) add(getString(R.string.vpn_tunnel_local_address) to info.localAddress)
                        if (info.remoteAddress.isNotEmpty()) add(getString(R.string.vpn_tunnel_remote_address) to info.remoteAddress)
                        if (info.ipv4.isNotEmpty()) add("IPv4" to info.ipv4.joinToString(", "))
                        if (info.ipv6.isNotEmpty()) add("IPv6" to info.ipv6.joinToString(", "))
                        if (info.dns.isNotEmpty()) add(getString(R.string.dns) to info.dns.joinToString(", "))
                        if (info.mtu > 0) add(getString(R.string.mtu) to info.mtu.toString())
                        if (info.connectedSince > 0) {
                            add(getString(R.string.connected_since) to timestampFormatter.format(Date(info.connectedSince * 1000)))
                        }
                    }
                }
                VpnEndpointUiItem(
                    tag = ep.endpointTag,
                    protocolName = protocol,
                    state = ep.state,
                    stateText = ep.stateText,
                    error = ep.error,
                    lastError = ep.lastError,
                    onAuthClick = challenge?.let { ch ->
                        {
                            VpnAuthDialogs.showVpnAuthDialog(
                                context = context,
                                fragmentManager = parentFragmentManager,
                                scope = viewLifecycleOwner.lifecycleScope,
                                endpointTag = ep.endpointTag,
                                protocolName = protocol,
                                challenge = ch,
                            )
                        }
                    },
                    onCancelAuthClick = challenge?.let { ch ->
                        {
                            viewLifecycleOwner.lifecycleScope.launch {
                                DashboardDaemonClient.cancelVpnAuthChallenge(ep.endpointTag, ch.id)
                            }
                        }
                    },
                    onManageClick = if (ep.endpointType.equals("netbird", ignoreCase = true)) {
                        {
                            NetBirdEndpointBottomSheet.newInstance(ep.endpointTag)
                                .show(parentFragmentManager, "netbird_endpoint")
                        }
                    } else null,
                    tunnelRows = rows,
                )
            },
        )
    }

    private fun bindVpnEndpointCard(
        container: LinearLayout,
        placeholder: View,
        items: List<VpnEndpointUiItem>,
    ) {
        container.removeAllViews()
        if (items.isEmpty()) {
            placeholder.visibility = if (isEditingMode) View.VISIBLE else View.GONE
            return
        }
        placeholder.visibility = View.GONE

        val context = requireContext()
        for ((index, ep) in items.withIndex()) {
            if (index > 0) {
                val divider = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                        setMargins(0, dpToPx(8), 0, dpToPx(8))
                    }
                    setBackgroundColor(ContextCompat.getColor(context, R.color.material_grey_300))
                }
                container.addView(divider)
            }

            val epLayout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                if (ep.onManageClick != null) {
                    isClickable = true
                    isFocusable = true
                    val outValue = android.util.TypedValue()
                    context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                    setBackgroundResource(outValue.resourceId)
                    setOnClickListener { ep.onManageClick.invoke() }
                }
            }

            val displayName = OutboundNameResolver.getDisplayName(ep.tag)
            val headerText = if (ep.protocolName.isNotBlank() && !displayName.equals(ep.protocolName, ignoreCase = true)) {
                "${ep.protocolName} · $displayName"
            } else {
                displayName
            }
            val tvTag = TextView(context).apply {
                text = headerText
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Subtitle1)
                typeface = Typeface.DEFAULT_BOLD
            }
            epLayout.addView(tvTag)

            val (statusText, statusColor) = when (ep.state.lowercase()) {
                "connected" -> getString(R.string.vpn_status_connected) to R.color.material_green_500
                "auth-pending", "auth_pending" -> getString(R.string.vpn_status_auth_pending) to R.color.material_orange_500
                "stopped" -> getString(R.string.vpn_status_stopped) to R.color.material_grey_500
                "error" -> getString(R.string.vpn_status_error) to R.color.material_red_500
                else -> ep.stateText.ifEmpty { getString(R.string.vpn_status_connecting) } to R.color.material_grey_600
            }
            epLayout.addView(createKeyValueRow(getString(R.string.status_status), statusText, statusColor))

            if (ep.error.isNotEmpty()) {
                val tvErr = TextView(context).apply {
                    text = ep.error
                    setTextColor(ContextCompat.getColor(context, R.color.material_red_500))
                    setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dpToPx(4)
                    }
                }
                epLayout.addView(tvErr)
            }
            if (ep.lastError.isNotEmpty() && ep.lastError != ep.error) {
                val tvLastErr = TextView(context).apply {
                    text = "${getString(R.string.vpn_last_error)}: ${ep.lastError}"
                    setTextColor(ContextCompat.getColor(context, R.color.material_orange_500))
                    setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Caption)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = dpToPx(2)
                    }
                }
                epLayout.addView(tvLastErr)
            }

            if (ep.onAuthClick != null && ep.onCancelAuthClick != null) {
                val btnRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dpToPx(8) }
                }
                btnRow.addView(MaterialButton(context).apply {
                    text = "完成认证"
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dpToPx(8)
                    }
                    setOnClickListener { ep.onAuthClick.invoke() }
                })
                btnRow.addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = getString(R.string.vpn_auth_cancel)
                    setOnClickListener { ep.onCancelAuthClick.invoke() }
                })
                epLayout.addView(btnRow)
            }

            for ((label, value) in ep.tunnelRows) {
                epLayout.addView(createKeyValueRow(label, value))
            }

            if (ep.onManageClick != null) {
                epLayout.addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = getString(R.string.netbird_manage)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply { topMargin = dpToPx(8) }
                    setOnClickListener { ep.onManageClick.invoke() }
                })
            }

            container.addView(epLayout)
        }
    }

    private fun createKeyValueRow(label: String, value: String, colorRes: Int? = null): View {
        val context = requireContext()
        val p = palette ?: DashboardThemeColors.resolve(context).also { palette = it }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(4)
            }
        }
        val tvKey = TextView(context).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setTextColor(p.textSecondary)
            setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
        }
        val tvVal = TextView(context).apply {
            text = value
            if (colorRes != null) {
                setTextColor(ContextCompat.getColor(context, colorRes))
                typeface = Typeface.DEFAULT_BOLD
            } else {
                setTextColor(p.textPrimary)
            }
            setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
        }
        row.addView(tvKey)
        row.addView(tvVal)
        return row
    }

    // --- Network Interfaces Card (1:1 with NetworkInterfaces) ---

    private fun bindNetworkInterfaces(list: List<NetworkInterfaceInfo>) {
        val b = binding ?: return
        val container = b.layoutNetworkInterfacesList
        container.removeAllViews()

        val context = requireContext()
        val p = palette ?: DashboardThemeColors.resolve(context).also { palette = it }
        if (list.isEmpty()) {
            val tvEmpty = TextView(context).apply {
                text = "无活动网络接口"
                setTextColor(p.textSecondary)
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Caption)
            }
            container.addView(tvEmpty)
            return
        }

        for (iface in list) {
            val ifaceLayout = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dpToPx(8)
                }
            }

            val tvName = TextView(context).apply {
                text = iface.name
                setTextColor(p.readableAccent)
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Subtitle2)
                typeface = Typeface.DEFAULT_BOLD
            }
            ifaceLayout.addView(tvName)

            for (addr in iface.addresses) {
                val tvAddr = TextView(context).apply {
                    text = if (isInterfacesMasked) maskIp(addr) else addr
                    typeface = Typeface.MONOSPACE
                    fontFeatureSettings = "tnum"
                    setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
                    setTextColor(p.textPrimary)
                    setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
                    val outValue = android.util.TypedValue()
                    context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                    setBackgroundResource(outValue.resourceId)
                    setOnClickListener {
                        copyToClipboard(iface.name, addr.substringBefore('/'))
                    }
                }
                ifaceLayout.addView(tvAddr)
            }
            container.addView(ifaceLayout)
        }
    }

    // --- Visibility and Edit Dashboard Logic ---

    private fun updateWidgetVisibilityAndEditBadges() {
        val b = binding ?: return

        // 1. Hide Badges visibility
        val badgeVisibility = if (isEditingMode) View.VISIBLE else View.GONE
        for (wb in widgetBindings) {
            wb.hideBadge.visibility = badgeVisibility
        }

        // 3. Dynamic content flags
        val hasTailscale = DashboardDaemonClient.tailscaleEndpoints.value.isNotEmpty()
        val hasVpnEndpoints = DashboardDaemonClient.vpnEndpoints.value.isNotEmpty()

        // 4. Update each container visibility (1:1 with husi Small=4cols / Wide=8cols grid)
        val showProxy = Widget.PROXY_SPEED.id !in hiddenWidgets
        val showDirect = Widget.DIRECT_SPEED.id !in hiddenWidgets
        bindTwoColumnSmallRow(
            b.rowSpeedCards,
            b.containerProxySpeed,
            b.containerDirectSpeed,
            b.cardProxySpeed,
            b.cardDirectSpeed,
            b.spacerSpeedHalf,
            showProxy,
            showDirect,
        )

        val showTraffic = Widget.TRAFFIC_USAGE.id !in hiddenWidgets
        b.containerTrafficUsage.visibility = if (showTraffic) View.VISIBLE else View.GONE

        val showStatus = Widget.STATUS.id !in hiddenWidgets
        val showSource = Widget.SOURCE_ADDRESS.id !in hiddenWidgets
        bindTwoColumnSmallRow(
            b.rowStatusAndSource,
            b.containerCoreStatus,
            b.containerSourceAddress,
            b.cardCoreStatus,
            b.cardSourceAddress,
            b.spacerStatusHalf,
            showStatus,
            showSource,
        )

        val showExitIP = Widget.EXIT_IP.id !in hiddenWidgets
        b.containerExitIP.visibility = if (showExitIP) View.VISIBLE else View.GONE

        val hasClashModes = DashboardDaemonClient.clashModes.value.isNotEmpty()
        val showClash = (Widget.CLASH_MODE.id !in hiddenWidgets) && (isEditingMode || hasClashModes)
        b.rowClashAndSystemProxy.visibility = if (showClash) View.VISIBLE else View.GONE
        b.containerClashMode.visibility = if (showClash) View.VISIBLE else View.GONE
        b.spacerClashHalf.visibility = if (showClash) View.VISIBLE else View.GONE
        b.cardClashMode.minimumHeight = 0

        val showTailscale = (Widget.TAILSCALE.id !in hiddenWidgets) && (isEditingMode || hasTailscale)
        b.containerTailscale.visibility = if (showTailscale) View.VISIBLE else View.GONE

        val showVpnEndpoints = (Widget.VPN_ENDPOINTS.id !in hiddenWidgets) && (isEditingMode || hasVpnEndpoints)
        b.containerVpnEndpoints.visibility = if (showVpnEndpoints) View.VISIBLE else View.GONE

        val showInterfaces = Widget.NETWORK_INTERFACES.id !in hiddenWidgets
        b.containerNetworkInterfaces.visibility = if (showInterfaces) View.VISIBLE else View.GONE

        // 5. Update Hidden Widgets section
        updateHiddenWidgetsSection()
    }

    private fun bindTwoColumnSmallRow(
        row: View,
        left: View,
        right: View,
        leftCard: MaterialCardView,
        rightCard: MaterialCardView,
        spacer: View,
        showLeft: Boolean,
        showRight: Boolean,
    ) {
        row.visibility = if (showLeft || showRight) View.VISIBLE else View.GONE
        left.visibility = if (showLeft) View.VISIBLE else View.GONE
        right.visibility = if (showRight) View.VISIBLE else View.GONE
        leftCard.minimumHeight = 0
        rightCard.minimumHeight = 0
        val halfGapPx = dpToPx(6)
        when {
            showLeft && showRight -> {
                spacer.visibility = View.GONE
                setHorizontalMargins(left, 0, halfGapPx)
                setHorizontalMargins(right, halfGapPx, 0)
                row.post {
                    if (binding == null) return@post
                    val maxH = maxOf(leftCard.measuredHeight, rightCard.measuredHeight)
                    if (maxH > 0) {
                        if (leftCard.minimumHeight != maxH) leftCard.minimumHeight = maxH
                        if (rightCard.minimumHeight != maxH) rightCard.minimumHeight = maxH
                    }
                }
            }
            showLeft -> {
                spacer.visibility = View.VISIBLE
                setHorizontalMargins(left, 0, halfGapPx)
                setHorizontalMargins(spacer, halfGapPx, 0)
            }
            showRight -> {
                spacer.visibility = View.VISIBLE
                setHorizontalMargins(right, 0, halfGapPx)
                setHorizontalMargins(spacer, halfGapPx, 0)
            }
            else -> {
                spacer.visibility = View.GONE
            }
        }
    }

    private fun setHorizontalMargins(view: View, startPx: Int, endPx: Int) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.marginStart != startPx || lp.marginEnd != endPx) {
            lp.marginStart = startPx
            lp.marginEnd = endPx
            view.layoutParams = lp
        }
    }

    private fun updateHiddenWidgetsSection() {
        val b = binding ?: return
        val container = b.layoutHiddenWidgetsContainer
        container.removeAllViews()

        if (!isEditingMode || hiddenWidgets.isEmpty()) {
            b.layoutHiddenWidgetsSection.visibility = View.GONE
            return
        }

        b.layoutHiddenWidgetsSection.visibility = View.VISIBLE
        val context = requireContext()
        val p = palette ?: DashboardThemeColors.resolve(context).also { palette = it }
        val widgets = hiddenWidgets
            .filterNot { it == Widget.SYSTEM_PROXY.id }
            .mapNotNull { wId -> Widget.values().find { it.id == wId } }

        val gapPx = dpToPx(12)
        val halfGapPx = dpToPx(6)
        var pendingRow: LinearLayout? = null
        var pendingHasSecondSlot = false

        fun flushHalfRow() {
            val row = pendingRow ?: return
            if (!pendingHasSecondSlot) {
                row.addView(android.widget.Space(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 0, 1f).apply {
                        marginStart = halfGapPx
                    }
                })
            }
            pendingRow = null
            pendingHasSecondSlot = false
        }

        for (widgetEnum in widgets) {
            val wId = widgetEnum.id
            val frame = FrameLayout(context).apply {
                clipChildren = false
                clipToPadding = false
            }

            val card = MaterialCardView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                radius = dpToPx(12).toFloat()
                cardElevation = 0f
                strokeColor = p.cardStroke
                strokeWidth = dpToPx(1)
                setCardBackgroundColor(p.cardBg)
            }

            val content = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            }

            val tvTitle = TextView(context).apply {
                text = getString(widgetEnum.titleRes)
                setTextColor(p.textPrimary)
                setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Subtitle1)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            content.addView(tvTitle)
            card.addView(content)
            frame.addView(card)

            val badgeAdd = ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dpToPx(24), dpToPx(24)).apply {
                    gravity = Gravity.TOP or Gravity.END
                }
                translationX = dpToPx(8).toFloat()
                translationY = -dpToPx(8).toFloat()
                elevation = dpToPx(8).toFloat()
                setBackgroundResource(R.drawable.bg_widget_badge_add)
                setImageResource(R.drawable.ic_baseline_add_24)
                setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
                imageTintList = ColorStateList.valueOf(android.graphics.Color.WHITE)
                contentDescription = getString(R.string.dashboard_show_widget)
                setOnClickListener {
                    hiddenWidgets.remove(wId)
                    saveHiddenWidgets()
                    updateWidgetVisibilityAndEditBadges()
                }
            }
            frame.addView(badgeAdd)

            if (widgetEnum.isSmall) {
                val activeRow = pendingRow
                if (activeRow == null) {
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        isBaselineAligned = false
                        clipChildren = false
                        clipToPadding = false
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        ).apply {
                            bottomMargin = gapPx
                        }
                    }
                    frame.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginEnd = halfGapPx
                    }
                    row.addView(frame)
                    container.addView(row)
                    pendingRow = row
                    pendingHasSecondSlot = false
                } else {
                    frame.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        marginStart = halfGapPx
                    }
                    activeRow.addView(frame)
                    pendingHasSecondSlot = true
                    pendingRow = null
                }
            } else {
                flushHalfRow()
                frame.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = gapPx
                }
                container.addView(frame)
            }
        }
        flushHalfRow()
    }

    private fun dpToPx(dp: Int): Int = dp2px(dp)

    override fun onDestroyView() {
        super.onDestroyView()
        widgetBindings = emptyList()
        binding = null
    }
}
