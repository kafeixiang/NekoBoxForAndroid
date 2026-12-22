package io.nekohasekai.sagernet.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.TaildropOutgoingFileMeta
import io.nekohasekai.sagernet.api.TailscaleEndpointStatus
import io.nekohasekai.sagernet.api.TailscalePeer
import io.nekohasekai.sagernet.api.TailscalePingResponsePayload
import io.nekohasekai.sagernet.databinding.DialogTailscalePeerDetailBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class TailscalePeerDetailBottomSheet : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_ENDPOINT_TAG = "arg_endpoint_tag"
        private const val ARG_PEER_ID = "arg_peer_id"
        private const val ARG_IS_SELF = "arg_is_self"

        fun newInstance(
            endpointTag: String,
            peerId: String,
            isSelf: Boolean,
        ): TailscalePeerDetailBottomSheet {
            return TailscalePeerDetailBottomSheet().apply {
                arguments = Bundle().apply {
                    putString(ARG_ENDPOINT_TAG, endpointTag)
                    putString(ARG_PEER_ID, peerId)
                    putBoolean(ARG_IS_SELF, isSelf)
                }
            }
        }
    }

    private var _binding: DialogTailscalePeerDetailBinding? = null
    private val binding get() = _binding!!

    private var endpointTag: String = ""
    private var peerId: String = ""
    private var isSelfArg: Boolean = false
    private var hasSeenPeer = false
    private var pingJob: Job? = null
    private var isPingRunning = false
    private var isReauthenticating = false
    private var currentPingTargetIp: String? = null
    private var sendFilesJob: Job? = null
    private var currentPeerStableId: String = ""

    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (!uris.isNullOrEmpty()) {
            startSendTaildropFiles(uris)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        endpointTag = arguments?.getString(ARG_ENDPOINT_TAG).orEmpty()
        peerId = arguments?.getString(ARG_PEER_ID).orEmpty()
        isSelfArg = arguments?.getBoolean(ARG_IS_SELF, false) == true
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = DialogTailscalePeerDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnClosePeerDetail.setOnClickListener { dismissAllowingStateLoss() }
        binding.btnTogglePing.setOnClickListener {
            if (isPingRunning) {
                stopPing()
            } else {
                val ip = currentPingTargetIp
                if (!ip.isNullOrEmpty()) {
                    startPing(ip)
                }
            }
        }
        binding.btnSendTaildropFiles.setOnClickListener {
            if (sendFilesJob?.isActive == true) {
                sendFilesJob?.cancel()
                sendFilesJob = null
                binding.btnSendTaildropFiles.setText(R.string.tailscale_send_files)
                binding.tvTaildropSendStatus.setText(R.string.tailscale_send_files_hint)
            } else if (currentPeerStableId.isNotEmpty()) {
                pickFilesLauncher.launch(arrayOf("*/*"))
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DashboardDaemonClient.tailscaleEndpoints.collect { endpoints ->
                    val ep = endpoints.find { it.tag == endpointTag } ?: endpoints.firstOrNull()
                    val peer = when {
                        ep == null -> null
                        isSelfArg -> ep.self
                        else -> ep.findPeer(peerId)
                    }
                    if (ep != null && peer != null) {
                        hasSeenPeer = true
                        bindPeer(ep, peer)
                    } else if (hasSeenPeer || endpoints.isEmpty()) {
                        dismissAllowingStateLoss()
                    }
                }
            }
        }
    }

    private fun bindPeer(ep: TailscaleEndpointStatus, peer: TailscalePeer) {
        val context = requireContext()
        val isSelf = isSelfArg || (ep.self != null && ep.self.peerId == peer.peerId)
        endpointTag = ep.tag

        val title = peer.displayName.ifEmpty {
            peer.name.ifEmpty { getString(R.string.tailscale_this_device) }
        }
        binding.tvPeerTitle.text = title

        val isOnline = peer.online || (isSelf && ep.backendState.equals("Running", ignoreCase = true))
        val dotColor = if (isOnline) Color.parseColor("#4CAF50") else Color.parseColor("#9E9E9E")
        binding.viewHeaderStatusDot.background?.setTint(dotColor)

        val subtitleParts = buildList {
            if (isSelf) add(getString(R.string.tailscale_this_device))
            add(getString(if (isOnline) R.string.tailscale_online else R.string.tailscale_offline))
            if (peer.os.isNotEmpty()) add(peer.os)
        }
        binding.tvPeerSubtitle.text = subtitleParts.joinToString(" · ")

        // 1. Identity group (Network if self, MagicDNS, Hostname)
        val identityContainer = binding.layoutIdentityContainer
        identityContainer.removeAllViews()
        if (isSelf && ep.networkName.isNotEmpty()) {
            addInfoRow(
                container = identityContainer,
                iconRes = R.drawable.ic_action_dns,
                label = getString(R.string.tailscale_network),
                value = ep.networkName,
            )
        }
        if (peer.magicDnsName.isNotEmpty()) {
            addInfoRow(
                container = identityContainer,
                iconRes = R.drawable.ic_action_dns,
                label = getString(R.string.tailscale_magic_dns),
                value = peer.magicDnsName,
                copyValue = peer.magicDnsName,
            )
        }
        if (peer.name.isNotEmpty()) {
            addInfoRow(
                container = identityContainer,
                iconRes = R.drawable.ic_baseline_person_24,
                label = getString(R.string.tailscale_hostname),
                value = peer.name,
                copyValue = peer.name,
            )
        }
        binding.cardIdentity.visibility = if (identityContainer.childCount > 0) View.VISIBLE else View.GONE

        // 2. Addresses group (IPv4 / IPv6 with copy buttons)
        val addressesContainer = binding.layoutAddressesContainer
        addressesContainer.removeAllViews()
        if (peer.tailscaleIps.isNotEmpty()) {
            binding.cardAddresses.visibility = View.VISIBLE
            for (ip in peer.tailscaleIps) {
                val label = if (ip.contains(':')) "IPv6" else "IPv4"
                addInfoRow(
                    container = addressesContainer,
                    iconRes = R.drawable.ic_baseline_router_24,
                    label = label,
                    value = ip,
                    copyValue = ip,
                )
            }
        } else {
            binding.cardAddresses.visibility = View.GONE
        }

        // 3. Ping card (remote peers only, matching HUSI)
        currentPingTargetIp = peer.tailscaleIps.firstOrNull()
        currentPeerStableId = peer.stableID
        if (!isSelf) {
            binding.cardPing.visibility = View.VISIBLE
            binding.btnTogglePing.isEnabled = isPingRunning || !currentPingTargetIp.isNullOrEmpty()
            binding.btnTogglePing.text = getString(
                if (isPingRunning) R.string.tailscale_ping_stop else R.string.tailscale_ping_start,
            )
        } else {
            binding.cardPing.visibility = View.GONE
            if (isPingRunning) stopPing()
        }

        // 3b. Taildrop Send Files card (remote peers with canReceiveFiles && ep.canShareFiles)
        val canSendFiles = !isSelf && peer.canReceiveFiles && ep.canShareFiles && peer.stableID.isNotEmpty()
        binding.cardTaildropSend.visibility = if (canSendFiles) View.VISIBLE else View.GONE

        // 4. Details group (OS, Key Expiry, Last Seen, Rx/Tx, Badges)
        val detailsContainer = binding.layoutDetailsContainer
        detailsContainer.removeAllViews()
        if (peer.os.isNotEmpty()) {
            addInfoRow(
                container = detailsContainer,
                iconRes = R.drawable.ic_baseline_person_24,
                label = getString(R.string.tailscale_os),
                value = peer.os,
            )
        }
        val keyExpiryText = formatKeyExpiry(peer)
        val keyExpiryColor = if (peer.expired) {
            ContextCompat.getColor(context, R.color.material_red_500)
        } else {
            null
        }
        addInfoRow(
            container = detailsContainer,
            iconRes = R.drawable.ic_baseline_vpn_key_24,
            label = getString(R.string.tailscale_key_expiry),
            value = keyExpiryText,
            valueColor = keyExpiryColor,
        )
        if (!peer.online && peer.lastSeen > 0L) {
            addInfoRow(
                container = detailsContainer,
                iconRes = R.drawable.ic_baseline_timelapse_24,
                label = getString(R.string.tailscale_last_seen),
                value = formatEpochSeconds(peer.lastSeen),
            )
        }
        if (!isSelf) {
            addInfoRow(
                container = detailsContainer,
                iconRes = R.drawable.baseline_send_24,
                label = getString(R.string.tailscale_received),
                value = Formatter.formatFileSize(context, peer.rxBytes),
            )
            addInfoRow(
                container = detailsContainer,
                iconRes = R.drawable.baseline_send_24,
                label = getString(R.string.tailscale_transmitted),
                value = Formatter.formatFileSize(context, peer.txBytes),
            )
        }
        val badges = buildList {
            if (peer.exitNode) add(getString(R.string.tailscale_exit_node_label))
            if (peer.active) add(getString(R.string.tailscale_active))
            if (peer.expired) add(getString(R.string.tailscale_expired))
            if (peer.shareeNode) add(getString(R.string.tailscale_shared_in))
        }
        if (badges.isNotEmpty()) {
            addInfoRow(
                container = detailsContainer,
                iconRes = R.drawable.ic_baseline_info_24,
                label = getString(R.string.tailscale_details),
                value = badges.joinToString(" · "),
            )
        }
        binding.cardDetails.visibility = if (detailsContainer.childCount > 0) View.VISIBLE else View.GONE

        // 5. Self interactive auth actions (1:1 HUSI: isSelf && !keyAuth && Running)
        val showInteractiveAuth = isSelf && ep.canInteractiveAuthOnSelf
        if (showInteractiveAuth) {
            binding.layoutSelfAuthActions.visibility = View.VISIBLE
            binding.btnPeerReauthenticate.isEnabled = !isReauthenticating
            binding.btnPeerReauthenticate.setOnClickListener {
                if (isReauthenticating) return@setOnClickListener
                isReauthenticating = true
                binding.btnPeerReauthenticate.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    val ok = DashboardDaemonClient.tailscaleReauthenticate(ep.tag)
                    isReauthenticating = false
                    if (_binding == null) return@launch
                    if (ok) {
                        // Match HUSI TailscalePeerViewModel: close peer detail to return to endpoint sheet for authUrl/QR.
                        dismissAllowingStateLoss()
                    } else {
                        binding.btnPeerReauthenticate.isEnabled = true
                        Snackbar.make(binding.root, R.string.error_title, Snackbar.LENGTH_SHORT).show()
                    }
                }
            }
            binding.btnPeerLogout.setOnClickListener {
                MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.tailscale_logout_confirm_title)
                    .setMessage(R.string.tailscale_logout_confirm)
                    .setPositiveButton(R.string.tailscale_logout) { _, _ ->
                        viewLifecycleOwner.lifecycleScope.launch {
                            DashboardDaemonClient.tailscaleLogout(ep.tag)
                            dismissAllowingStateLoss()
                        }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        } else {
            binding.layoutSelfAuthActions.visibility = View.GONE
        }
    }

    private fun startPing(peerIP: String) {
        stopPing()
        isPingRunning = true
        binding.btnTogglePing.text = getString(R.string.tailscale_ping_stop)
        binding.layoutPingResult.visibility = View.GONE
        binding.viewPingSparkline.clear()
        binding.viewPingSparkline.visibility = View.GONE
        binding.tvPingStats.visibility = View.GONE
        binding.tvPingStatus.visibility = View.VISIBLE
        binding.tvPingStatus.text = getString(R.string.tailscale_ping_connecting)
        binding.tvPingDetails.visibility = View.GONE
        binding.tvPingError.visibility = View.GONE

        pingJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                DashboardDaemonClient.startTailscalePing(endpointTag, peerIP).collect { resp ->
                    if (_binding == null || !isPingRunning) return@collect
                    renderPingResponse(resp)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_binding != null) {
                    binding.tvPingError.visibility = View.VISIBLE
                    binding.tvPingError.text = e.localizedMessage ?: getString(R.string.error_title)
                }
            } finally {
                isPingRunning = false
                if (_binding != null) {
                    binding.btnTogglePing.text = getString(R.string.tailscale_ping_start)
                    binding.btnTogglePing.isEnabled = !currentPingTargetIp.isNullOrEmpty()
                }
            }
        }
    }

    private fun stopPing() {
        pingJob?.cancel()
        pingJob = null
        isPingRunning = false
        if (_binding != null) {
            binding.btnTogglePing.text = getString(R.string.tailscale_ping_start)
            binding.btnTogglePing.isEnabled = !currentPingTargetIp.isNullOrEmpty()
            if (binding.layoutPingResult.visibility != View.VISIBLE) {
                binding.tvPingStatus.visibility = View.VISIBLE
                binding.tvPingStatus.text = getString(R.string.tailscale_ping_no_data)
            }
        }
    }

    private fun renderPingResponse(resp: TailscalePingResponsePayload) {
        if (resp.error.isNotEmpty()) {
            binding.tvPingError.visibility = View.VISIBLE
            binding.tvPingError.text = resp.error
            return
        }
        if (!resp.latencyMs.isFinite()) return

        binding.tvPingError.visibility = View.GONE
        binding.tvPingStatus.visibility = View.GONE
        binding.layoutPingResult.visibility = View.VISIBLE
        binding.tvPingLatency.text = "${resp.latencyMs.roundToInt()} ms"

        val stats = binding.viewPingSparkline.addSample(resp.latencyMs)
        binding.viewPingSparkline.visibility = View.VISIBLE
        if (stats != null) {
            binding.tvPingStats.visibility = View.VISIBLE
            binding.tvPingStats.text = String.format(
                Locale.US,
                "Min %.1f ms · Avg %.1f ms · Max %.1f ms (%d)",
                stats.minMs,
                stats.avgMs,
                stats.maxMs,
                stats.count,
            )
        }

        val (pathLabel, pathColor) = when {
            resp.isDirect -> getString(R.string.tailscale_ping_direct) to R.color.material_green_500
            resp.peerRelay.isNotEmpty() -> getString(R.string.tailscale_ping_peer_relay) to R.color.material_blue_500
            else -> getString(R.string.tailscale_ping_derp) to R.color.material_orange_500
        }
        binding.tvPingPathBadge.text = pathLabel
        binding.tvPingPathBadge.setTextColor(ContextCompat.getColor(requireContext(), pathColor))

        val detailLines = buildList {
            if (resp.endpoint.isNotEmpty()) {
                add("${getString(R.string.tailscale_ping_endpoint)}: ${resp.endpoint}")
            }
            if (resp.derpRegionCode.isNotEmpty()) {
                add("${getString(R.string.tailscale_ping_derp_region)}: ${resp.derpRegionCode}")
            }
            if (resp.peerRelay.isNotEmpty()) {
                add("${getString(R.string.tailscale_ping_peer_relay_address)}: ${resp.peerRelay}")
            }
        }
        if (detailLines.isNotEmpty()) {
            binding.tvPingDetails.visibility = View.VISIBLE
            binding.tvPingDetails.text = detailLines.joinToString("\n")
        } else {
            binding.tvPingDetails.visibility = View.GONE
        }
    }

    private fun formatKeyExpiry(peer: TailscalePeer): String {
        if (peer.expired) return getString(R.string.tailscale_expired)
        if (peer.keyExpiry <= 0L) return getString(R.string.tailscale_key_expiry_disabled)
        return getString(R.string.tailscale_expires_at, formatEpochSeconds(peer.keyExpiry))
    }

    private fun formatEpochSeconds(epochSeconds: Long): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format(Date(epochSeconds * 1000L))
    }

    private fun addInfoRow(
        container: LinearLayout,
        @DrawableRes iconRes: Int,
        label: String,
        value: String,
        copyValue: String? = null,
        valueColor: Int? = null,
    ) {
        val context = requireContext()
        if (container.childCount > 0) {
            val divider = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    1,
                )
                val tv = TypedValue()
                if (context.theme.resolveAttribute(android.R.attr.listDivider, tv, true) && tv.resourceId != 0) {
                    setBackgroundResource(tv.resourceId)
                } else {
                    setBackgroundColor(Color.parseColor("#1F888888"))
                }
            }
            container.addView(divider)
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setPadding(0, dpToPx(10), 0, dpToPx(10))
            if (copyValue != null) {
                val outValue = TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                setBackgroundResource(outValue.resourceId)
                isClickable = true
                isFocusable = true
                setOnClickListener { copyToClipboard(label, copyValue) }
            }
        }

        val icon = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(20), dpToPx(20)).apply {
                marginEnd = dpToPx(12)
            }
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(
                resolveAttrColor(context, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#2196F3")),
            )
        }
        row.addView(icon)

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvLabel = TextView(context).apply {
            text = label
            setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Subtitle2)
        }
        val tvValue = TextView(context).apply {
            text = value
            setTextAppearance(context, com.google.android.material.R.style.TextAppearance_MaterialComponents_Body2)
            if (valueColor != null) {
                setTextColor(valueColor)
            } else {
                setTextColor(resolveAttrColor(context, android.R.attr.textColorSecondary, Color.GRAY))
            }
        }
        textCol.addView(tvLabel)
        textCol.addView(tvValue)
        row.addView(textCol)

        if (copyValue != null) {
            val btnCopy = ImageButton(context).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(36), dpToPx(36))
                val outValue = TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, outValue, true)
                setBackgroundResource(outValue.resourceId)
                setImageResource(R.drawable.ic_baseline_content_copy_24)
                imageTintList = ColorStateList.valueOf(
                    resolveAttrColor(context, android.R.attr.textColorSecondary, Color.GRAY),
                )
                contentDescription = getString(R.string.action_copy)
                setOnClickListener { copyToClipboard(label, copyValue) }
            }
            row.addView(btnCopy)
        }

        container.addView(row)
    }

    private fun copyToClipboard(label: String, value: String) {
        if (value.isEmpty()) return
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Snackbar.make(binding.root, R.string.copied_to_clipboard, Snackbar.LENGTH_SHORT).show()
    }

    private fun resolveAttrColor(context: Context, attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(attr, tv, true)) {
            if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
        } else {
            fallback
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

    private fun startSendTaildropFiles(uris: List<Uri>) {
        val ctx = context ?: return
        val stableId = currentPeerStableId
        if (stableId.isEmpty()) return
        val cr = ctx.contentResolver
        val fileEntries = uris.mapNotNull { uri ->
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
            var size = -1L
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) c.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                }
            }
            val meta = TaildropOutgoingFileMeta(name = displayName, size = size)
            meta to { cr.openInputStream(uri) ?: error("Cannot open $displayName") }
        }
        if (fileEntries.isEmpty()) return

        sendFilesJob?.cancel()
        binding.btnSendTaildropFiles.setText(R.string.stop)
        binding.tvTaildropSendStatus.text = getString(
            R.string.tailscale_sending_files,
            fileEntries.first().first.name,
            1,
            fileEntries.size,
        )

        sendFilesJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                DashboardDaemonClient.sendTaildropFiles(endpointTag, stableId, fileEntries).collect { progress ->
                    if (_binding == null) return@collect
                    if (progress.fileIndex in fileEntries.indices) {
                        val meta = fileEntries[progress.fileIndex].first
                        binding.tvTaildropSendStatus.text = if (meta.size > 0L) {
                            val pct = ((progress.sentBytes * 100) / meta.size).coerceIn(0, 100)
                            "${meta.name} (${progress.fileIndex + 1}/${fileEntries.size}) · $pct%"
                        } else {
                            "${meta.name} (${progress.fileIndex + 1}/${fileEntries.size}) · ${Formatter.formatFileSize(ctx, progress.sentBytes)}"
                        }
                    }
                }
                if (_binding != null) {
                    binding.tvTaildropSendStatus.text = getString(R.string.tailscale_send_complete, fileEntries.size)
                    Snackbar.make(binding.root, getString(R.string.tailscale_send_complete, fileEntries.size), Snackbar.LENGTH_SHORT).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_binding != null) {
                    binding.tvTaildropSendStatus.text = e.localizedMessage ?: getString(R.string.error_title)
                }
            } finally {
                if (_binding != null) {
                    binding.btnSendTaildropFiles.setText(R.string.tailscale_send_files)
                }
            }
        }
    }

    override fun onDestroyView() {
        stopPing()
        sendFilesJob?.cancel()
        sendFilesJob = null
        super.onDestroyView()
        _binding = null
    }
}
