package io.nekohasekai.sagernet.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.TailscaleEndpointStatus
import io.nekohasekai.sagernet.databinding.DialogTailscaleEndpointBinding
import io.nekohasekai.sagernet.widget.QRCodeDialog
import kotlinx.coroutines.launch

class TailscaleEndpointBottomSheet : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_TAG = "arg_tag"

        fun newInstance(tag: String): TailscaleEndpointBottomSheet {
            return TailscaleEndpointBottomSheet().apply {
                arguments = Bundle().apply { putString(ARG_TAG, tag) }
            }
        }
    }

    private var _binding: DialogTailscaleEndpointBinding? = null
    private val binding get() = _binding!!
    private lateinit var peerAdapter: TailscalePeerAdapter
    private var endpointTag: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        endpointTag = arguments?.getString(ARG_TAG).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = DialogTailscaleEndpointBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        peerAdapter = TailscalePeerAdapter { peerName ->
            viewLifecycleOwner.lifecycleScope.launch {
                DashboardDaemonClient.setTailscaleExitNode(endpointTag, peerName)
                Snackbar.make(binding.root, R.string.tailscale_set_exit_node_success, Snackbar.LENGTH_SHORT).show()
            }
        }
        binding.rvPeers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPeers.adapter = peerAdapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DashboardDaemonClient.tailscaleEndpoints.collect { endpoints ->
                    val ep = endpoints.find { it.tag == endpointTag } ?: endpoints.firstOrNull()
                    if (ep != null) {
                        bindEndpoint(ep)
                    }
                }
            }
        }
    }

    private fun bindEndpoint(ep: TailscaleEndpointStatus) {
        val context = requireContext()
        endpointTag = ep.tag

        binding.tvEndpointTag.text = ep.tag
        val selfDeviceName = ep.self?.displayName ?: ep.self?.name ?: "Unknown"
        binding.tvThisDeviceName.text = selfDeviceName

        // State & Color
        val (stateLabel, stateColorRes) = when (ep.backendState.lowercase()) {
            "running" -> getString(R.string.vpn_status_connected) to R.color.material_green_500
            "needslogin" -> getString(R.string.vpn_status_auth_pending) to R.color.material_orange_500
            "stopped" -> getString(R.string.vpn_status_stopped) to R.color.material_grey_500
            else -> ep.stateText.ifEmpty { ep.backendState } to R.color.material_grey_500
        }
        binding.tvEndpointStatus.text = stateLabel
        val colorInt = ContextCompat.getColor(context, stateColorRes)
        binding.tvEndpointStatus.setTextColor(colorInt)
        binding.ivStateIcon.imageTintList = ColorStateList.valueOf(colorInt)

        // Exit Node
        val currentExitNode = ep.exitNode?.displayName ?: ep.exitNode?.name
        binding.tvExitNodeValue.text = currentExitNode ?: getString(R.string.tailscale_exit_node_disabled)
        binding.rowExitNode.setOnClickListener {
            showExitNodeDialog(ep)
        }

        // Taildrop
        val fileCount = ep.waitingFileCount + ep.receivingFileCount
        val countText = if (ep.unreadFileCount > 0) {
            "$fileCount 个文件 · ${ep.unreadFileCount} 条未读"
        } else {
            "$fileCount 个文件"
        }
        binding.tvTaildropValue.text = countText

        // Auth area
        if (ep.authUrl.isNotEmpty()) {
            binding.layoutAuthArea.visibility = View.VISIBLE
            binding.btnOpenAuthUrl.setOnClickListener {
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ep.authUrl)))
                }.onFailure {
                    Snackbar.make(binding.root, "无法打开浏览器: ${it.localizedMessage}", Snackbar.LENGTH_LONG).show()
                }
            }
            binding.btnShowQrCode.setOnClickListener {
                QRCodeDialog(ep.authUrl, ep.tag).show(parentFragmentManager, "qr_dialog")
            }
        } else {
            binding.layoutAuthArea.visibility = View.GONE
        }

        // Reauthenticate
        if (ep.canReauthenticate) {
            binding.btnReauthenticateTailscale.visibility = View.VISIBLE
            binding.btnReauthenticateTailscale.isEnabled = true
            binding.btnReauthenticateTailscale.setOnClickListener {
                binding.btnReauthenticateTailscale.isEnabled = false
                viewLifecycleOwner.lifecycleScope.launch {
                    val ok = DashboardDaemonClient.tailscaleReauthenticate(ep.tag)
                    if (_binding != null) {
                        binding.btnReauthenticateTailscale.isEnabled = true
                        if (!ok) {
                            Snackbar.make(binding.root, R.string.error_title, Snackbar.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        } else {
            binding.btnReauthenticateTailscale.visibility = View.GONE
        }

        // Logout
        if (ep.canLogout) {
            binding.btnLogoutTailscale.visibility = View.VISIBLE
            binding.btnLogoutTailscale.setOnClickListener {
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
            binding.btnLogoutTailscale.visibility = View.GONE
        }

        // Peers
        if (ep.peers.isNotEmpty()) {
            binding.layoutPeersSection.visibility = View.VISIBLE
            binding.tvPeersHeader.text = "${getString(R.string.tailscale_peers)} (${ep.peers.size})"
            peerAdapter.submitList(ep.peers)
        } else {
            binding.layoutPeersSection.visibility = View.GONE
        }
    }

    private fun showExitNodeDialog(ep: TailscaleEndpointStatus) {
        val candidates = ep.exitNodes
        val items = mutableListOf(getString(R.string.tailscale_exit_node_none))
        items.addAll(candidates.map { it.displayName })

        val currentExit = ep.exitNode?.displayName ?: ep.exitNode?.name
        val checkedItem = if (currentExit != null) {
            val idx = items.indexOf(currentExit)
            if (idx >= 0) idx else 0
        } else {
            0
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.tailscale_exit_node_label)
            .setSingleChoiceItems(items.toTypedArray(), checkedItem) { dialog, which ->
                val selected = if (which == 0) "" else {
                    val peer = candidates.getOrNull(which - 1)
                    peer?.stableID?.ifEmpty { peer.displayName } ?: items[which]
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    DashboardDaemonClient.setTailscaleExitNode(ep.tag, selected)
                    Snackbar.make(binding.root, R.string.tailscale_set_exit_node_success, Snackbar.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
