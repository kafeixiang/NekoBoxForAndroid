package io.nekohasekai.sagernet.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.checkbox.MaterialCheckBox
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.ConnectionItem
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.formatBound
import io.nekohasekai.sagernet.databinding.DialogConnectionDetailBinding
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.dp2pxf
import io.nekohasekai.sagernet.utils.DashboardPalette
import io.nekohasekai.sagernet.utils.DashboardThemeColors
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import io.nekohasekai.sagernet.utils.PackageCache
import kotlinx.coroutines.launch

class ConnectionDetailBottomSheet : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_CONNECTION_ID = "arg_connection_id"

        fun newInstance(connectionId: String): ConnectionDetailBottomSheet {
            return ConnectionDetailBottomSheet().apply {
                arguments = Bundle().apply {
                    putString(ARG_CONNECTION_ID, connectionId)
                }
            }
        }
    }

    private var connectionId: String = ""
    private var currentItem: ConnectionItem? = null
    private var _binding: DialogConnectionDetailBinding? = null
    private val binding get() = _binding!!

    private var palette: DashboardPalette? = null
    private var isSelecting = false
    private val selectedFields = linkedSetOf<ConnectionField>()
    private var resolvedProcessPackage: String? = null

    private data class SelectableRowBinding(
        val field: ConnectionField,
        val row: View,
        val checkbox: MaterialCheckBox,
        val valueView: TextView,
    )

    private lateinit var selectableRows: List<SelectableRowBinding>
    private lateinit var allValueTextViews: List<TextView>
    private lateinit var spacerColumns: List<View>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectionId = arguments?.getString(ARG_CONNECTION_ID).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = DialogConnectionDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val context = requireContext()
        val p = DashboardThemeColors.resolve(context)
        palette = p

        val topCorner = dp2pxf(24)
        binding.scrollDetailRoot.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadii = floatArrayOf(topCorner, topCorner, topCorner, topCorner, 0f, 0f, 0f, 0f)
            setColor(p.canvasBg)
        }
        binding.viewDetailHandle.background = DashboardThemeColors.roundedDrawable(
            ColorUtils.setAlphaComponent(p.textSecondary, 72),
            dp2pxf(999),
        )
        binding.tvDetailTitle.setTextColor(p.textPrimary)
        binding.tvDetailId.setTextColor(p.textSecondary)
        binding.tvCreateRuleHint.setTextColor(p.readableAccent)

        binding.btnCreateRule.imageTintList = ColorStateList.valueOf(p.readableAccent)
        binding.btnHeaderCloseConnection.imageTintList = ColorStateList.valueOf(p.dangerColor)
        binding.btnCancelCreateRule.imageTintList = ColorStateList.valueOf(p.textSecondary)
        binding.btnConfirmCreateRule.imageTintList = ColorStateList.valueOf(p.primary)

        val cards = listOf(
            binding.cardGroupConnection,
            binding.cardGroupTraffic,
            binding.cardGroupAddress,
            binding.cardGroupRoute,
            binding.cardGroupProcess,
        )
        val strokePx = dp2px(1)
        for (card in cards) {
            card.setCardBackgroundColor(p.cardBg)
            card.strokeColor = p.cardStroke
            card.strokeWidth = strokePx
            card.cardElevation = 0f
        }

        val fieldLabels = listOf(
            binding.lblStatus,
            binding.lblInbound,
            binding.lblIpVersion,
            binding.lblNetwork,
            binding.lblProtocol,
            binding.lblUpload,
            binding.lblDownload,
            binding.lblUploadSpeed,
            binding.lblDownloadSpeed,
            binding.lblStartTime,
            binding.lblClosedTime,
            binding.lblSource,
            binding.lblDestination,
            binding.lblHost,
            binding.lblRule,
            binding.lblOutbound,
            binding.lblChain,
            binding.lblProcess,
        )
        for (lbl in fieldLabels) {
            lbl.setTextColor(p.readableAccent)
        }

        selectableRows = listOf(
            SelectableRowBinding(ConnectionField.NETWORK, binding.rowNetwork, binding.cbNetwork, binding.tvDetailNetwork),
            SelectableRowBinding(ConnectionField.PROTOCOL, binding.rowProtocol, binding.cbProtocol, binding.tvDetailProtocol),
            SelectableRowBinding(ConnectionField.SOURCE, binding.rowSource, binding.cbSource, binding.tvDetailSource),
            SelectableRowBinding(ConnectionField.DESTINATION, binding.rowDestination, binding.cbDestination, binding.tvDetailDestination),
            SelectableRowBinding(ConnectionField.HOST, binding.rowHost, binding.cbHost, binding.tvDetailHost),
            SelectableRowBinding(ConnectionField.PROCESS, binding.rowProcess, binding.cbProcess, binding.tvDetailProcessText),
        )
        allValueTextViews = listOf(
            binding.tvDetailId,
            binding.tvDetailStatusValue,
            binding.tvDetailInbound,
            binding.tvDetailIpVersion,
            binding.tvDetailNetwork,
            binding.tvDetailProtocol,
            binding.tvDetailUploadTotal,
            binding.tvDetailDownloadTotal,
            binding.tvDetailUploadSpeed,
            binding.tvDetailDownloadSpeed,
            binding.tvDetailStart,
            binding.tvDetailClosedAt,
            binding.tvDetailSource,
            binding.tvDetailDestination,
            binding.tvDetailHost,
            binding.tvDetailRule,
            binding.tvDetailOutbound,
            binding.tvDetailChains,
            binding.tvDetailAppName,
            binding.tvDetailProcessText,
        )
        spacerColumns = listOf(
            binding.spaceStatusCheckbox,
            binding.spaceInboundCheckbox,
            binding.spaceIpVersionCheckbox,
            binding.spaceUploadCheckbox,
            binding.spaceDownloadCheckbox,
            binding.spaceUploadSpeedCheckbox,
            binding.spaceDownloadSpeedCheckbox,
            binding.spaceStartTimeCheckbox,
            binding.spaceClosedTimeCheckbox,
            binding.spaceRuleCheckbox,
            binding.spaceOutboundCheckbox,
            binding.spaceChainCheckbox,
        )

        setupClickHandlers()
        val initial = DashboardDaemonClient.allConnections.value.firstOrNull { it.id == connectionId }
        if (initial == null) {
            dismissAllowingStateLoss()
            return
        }
        currentItem = initial
        bindConnection(initial)
        updateSelectionUi()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DashboardDaemonClient.allConnections.collect { connections ->
                    val updated = connections.firstOrNull { it.id == connectionId } ?: return@collect
                    currentItem = updated
                    bindConnection(updated)
                }
            }
        }
    }

    private fun setupClickHandlers() {
        binding.btnCreateRule.setOnClickListener {
            isSelecting = true
            selectedFields.clear()
            updateSelectionUi()
        }
        binding.btnCancelCreateRule.setOnClickListener {
            isSelecting = false
            selectedFields.clear()
            updateSelectionUi()
        }
        binding.btnConfirmCreateRule.setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            val draft = createRouteDraft(selectedFields, item, resolvedProcessPackage)
            val intent = Intent(requireContext(), RouteSettingsActivity::class.java).apply {
                putExtra(RouteSettingsActivity.EXTRA_RULE_DRAFT, draft)
            }
            startActivity(intent)
            dismiss()
        }
        binding.btnHeaderCloseConnection.setOnClickListener {
            val item = currentItem ?: return@setOnClickListener
            viewLifecycleOwner.lifecycleScope.launch {
                DashboardDaemonClient.closeConnection(item.id)
            }
            dismiss()
        }
        binding.ivDetailAppIcon.setOnClickListener {
            if (!isSelecting) {
                openProcessAppInfo()
            }
        }

        for (entry in selectableRows) {
            entry.checkbox.setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    selectedFields.add(entry.field)
                } else {
                    selectedFields.remove(entry.field)
                }
            }
            if (entry.field == ConnectionField.PROCESS) {
                entry.row.setOnClickListener {
                    if (isSelecting) {
                        entry.checkbox.toggle()
                    }
                }
                entry.row.setOnLongClickListener {
                    openProcessAppInfo()
                    true
                }
            } else {
                entry.row.setOnClickListener {
                    if (isSelecting) {
                        entry.checkbox.toggle()
                    }
                }
            }
        }
    }

    private fun updateSelectionUi() {
        val p = palette ?: return
        binding.btnCreateRule.visibility = if (isSelecting) View.GONE else View.VISIBLE
        binding.btnHeaderCloseConnection.visibility = if (isSelecting || currentItem?.isClosed == true) View.GONE else View.VISIBLE
        binding.btnCancelCreateRule.visibility = if (isSelecting) View.VISIBLE else View.GONE
        binding.btnConfirmCreateRule.visibility = if (isSelecting) View.VISIBLE else View.GONE
        binding.tvCreateRuleHint.visibility = if (isSelecting) View.VISIBLE else View.GONE

        for (spacer in spacerColumns) {
            spacer.visibility = if (isSelecting) View.VISIBLE else View.GONE
        }
        for (entry in selectableRows) {
            entry.checkbox.visibility = if (isSelecting) View.VISIBLE else View.GONE
            entry.checkbox.isChecked = entry.field in selectedFields
            entry.checkbox.buttonTintList = ColorStateList.valueOf(p.primary)
            entry.row.isClickable = isSelecting
        }
        for (tv in allValueTextViews) {
            tv.setTextIsSelectable(!isSelecting)
        }

        val selectableStroke = if (isSelecting) p.primary else p.cardStroke
        binding.cardGroupConnection.strokeColor = selectableStroke
        binding.cardGroupAddress.strokeColor = selectableStroke
        binding.cardGroupProcess.strokeColor = selectableStroke
    }

    private fun bindConnection(item: ConnectionItem) {
        val context = requireContext()
        val p = palette ?: return

        binding.tvDetailId.text = item.id

        // Group 1: Connection
        if (item.isClosed) {
            binding.tvDetailStatusValue.text = getString(R.string.connection_status_closed)
            binding.tvDetailStatusValue.setTextColor(p.dangerColor)
            binding.btnHeaderCloseConnection.visibility = View.GONE
        } else {
            binding.tvDetailStatusValue.text = getString(R.string.connection_status_active)
            binding.tvDetailStatusValue.setTextColor(Color.parseColor("#2E7D32").takeIf { !p.isNight } ?: Color.parseColor("#81C784"))
            if (!isSelecting) {
                binding.btnHeaderCloseConnection.visibility = View.VISIBLE
            }
        }

        binding.tvDetailInbound.text = item.inboundLabel.ifEmpty { "-" }
        binding.tvDetailInbound.setTextColor(p.textPrimary)

        val ipVer = item.ipVersion
        if (ipVer != null && ipVer > 0) {
            binding.rowIpVersion.visibility = View.VISIBLE
            binding.tvDetailIpVersion.text = ipVer.toString()
            binding.tvDetailIpVersion.setTextColor(p.textPrimary)
        } else {
            binding.rowIpVersion.visibility = View.GONE
        }

        binding.tvDetailNetwork.text = item.network.ifEmpty { "-" }
        binding.tvDetailNetwork.setTextColor(p.textPrimary)

        if (item.protocol.isNotBlank()) {
            binding.rowProtocol.visibility = View.VISIBLE
            binding.tvDetailProtocol.text = item.protocol
            binding.tvDetailProtocol.setTextColor(p.textPrimary)
        } else {
            binding.rowProtocol.visibility = View.GONE
        }

        // Group 2: Traffic & Time
        binding.tvDetailUploadTotal.text = Formatter.formatFileSize(context, item.upload)
        binding.tvDetailUploadTotal.setTextColor(p.textPrimary)
        binding.tvDetailDownloadTotal.text = Formatter.formatFileSize(context, item.download)
        binding.tvDetailDownloadTotal.setTextColor(p.textPrimary)
        binding.tvDetailUploadSpeed.text = getString(R.string.stat_upload_speed, Formatter.formatFileSize(context, item.uploadSpeed))
        binding.tvDetailUploadSpeed.setTextColor(p.readableAccent)
        binding.tvDetailDownloadSpeed.text = getString(R.string.stat_download_speed, Formatter.formatFileSize(context, item.downloadSpeed))
        binding.tvDetailDownloadSpeed.setTextColor(p.donutSecondaryColor)
        binding.tvDetailStart.text = item.start.ifEmpty { "-" }
        binding.tvDetailStart.setTextColor(p.textPrimary)

        if (item.closedAt.isNotBlank()) {
            binding.rowClosedTime.visibility = View.VISIBLE
            binding.tvDetailClosedAt.text = item.closedAt
            binding.tvDetailClosedAt.setTextColor(p.textPrimary)
        } else {
            binding.rowClosedTime.visibility = View.GONE
        }

        // Group 3: Address
        binding.tvDetailSource.text = item.effectiveSrc.ifEmpty { "-" }
        binding.tvDetailSource.setTextColor(p.textPrimary)
        binding.tvDetailDestination.text = item.effectiveDst.ifEmpty { "-" }
        binding.tvDetailDestination.setTextColor(p.textPrimary)

        if (item.host.isNotBlank()) {
            binding.rowHost.visibility = View.VISIBLE
            binding.tvDetailHost.text = item.host
            binding.tvDetailHost.setTextColor(p.textPrimary)
        } else {
            binding.rowHost.visibility = View.GONE
        }

        // Group 4: Route
        binding.tvDetailRule.text = item.matchedRuleOrFinal
        binding.tvDetailRule.setTextColor(p.textPrimary)

        val resolvedOutboundName = OutboundNameResolver.getDisplayName(item.outbound).ifEmpty { item.outbound }
        val outboundDisplay = formatBound(resolvedOutboundName, item.outboundType).ifEmpty { "-" }
        binding.tvDetailOutbound.text = outboundDisplay
        binding.tvDetailOutbound.setTextColor(p.textPrimary)

        val chainText = item.chains
            .map { OutboundNameResolver.getDisplayName(it).ifEmpty { it } }
            .joinToString(" => ")
            .ifEmpty { "-" }
        binding.tvDetailChains.text = chainText
        binding.tvDetailChains.setTextColor(p.textPrimary)

        // Group 5: Process
        val firstProc = item.effectiveProcesses.firstOrNull()
        val processText = buildProcessText(item.uid, firstProc)
        if (processText.isNotEmpty()) {
            binding.cardGroupProcess.visibility = View.VISIBLE
            binding.tvDetailProcessText.text = processText
            binding.tvDetailProcessText.setTextColor(p.textSecondary)

            val rawPkg = firstProc?.ifEmpty { null }
                ?: item.processPath.ifEmpty { null }
                ?: item.process.ifEmpty { null }
                ?: if (item.uid >= 0) PackageCache[item.uid]?.firstOrNull() else null
            val candidatePkg = rawPkg
                ?.substringBefore(" ")
                ?.substringBefore("(")
                ?.substringBefore(":")
                ?.substringAfterLast("/")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            resolvedProcessPackage = candidatePkg ?: if (item.uid >= 0) PackageCache[item.uid]?.firstOrNull() else null

            val (appLabel, appIcon) = AppIconCache.getAppInfo(
                item.processPath.ifEmpty { resolvedProcessPackage.orEmpty() },
                resolvedProcessPackage ?: item.process,
                item.uid,
                context.packageManager,
            )
            if (!appLabel.isNullOrBlank()) {
                binding.tvDetailAppName.visibility = View.VISIBLE
                binding.tvDetailAppName.text = appLabel
                binding.tvDetailAppName.setTextColor(p.textPrimary)
            } else {
                binding.tvDetailAppName.visibility = View.GONE
            }
            if (appIcon != null) {
                binding.ivDetailAppIcon.visibility = View.VISIBLE
                binding.ivDetailAppIcon.setImageDrawable(appIcon)
            } else {
                binding.ivDetailAppIcon.visibility = View.GONE
            }
        } else {
            resolvedProcessPackage = null
            binding.cardGroupProcess.visibility = View.GONE
        }
    }

    private fun buildProcessText(uid: Int, process: String?): String {
        var text = process.orEmpty()
        if (uid >= 0) {
            text = "[$uid] $text".trimEnd()
        }
        return text
    }

    private fun openProcessAppInfo() {
        val pkg = resolvedProcessPackage?.trim()?.takeIf { it.isNotEmpty() } ?: return
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", pkg, null)
            }
            startActivity(intent)
        } catch (_: Exception) {}
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
