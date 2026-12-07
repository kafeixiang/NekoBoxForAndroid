package io.nekohasekai.sagernet.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.TailscalePeer
import io.nekohasekai.sagernet.databinding.ItemTailscalePeerBinding

class TailscalePeerAdapter(
    private val onSetAsExitNode: (String) -> Unit,
) : ListAdapter<TailscalePeer, TailscalePeerAdapter.PeerViewHolder>(PeerDiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PeerViewHolder {
        val binding = ItemTailscalePeerBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return PeerViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PeerViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PeerViewHolder(
        private val binding: ItemTailscalePeerBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(peer: TailscalePeer) {
            val context = binding.root.context
            val displayName = peer.name.ifEmpty { peer.dnsName.ifEmpty { peer.id.toString() } }
            binding.tvPeerName.text = displayName

            // Online indicator dot
            val dotColor = if (peer.online) {
                Color.parseColor("#4CAF50") // Green
            } else {
                Color.parseColor("#9E9E9E") // Grey
            }
            binding.viewPeerStatusDot.background?.setTint(dotColor)

            // OS and IPs
            val ipStr = peer.tailscaleIps.joinToString(", ").ifEmpty { "No IP" }
            val osStr = peer.os.ifEmpty { "Unknown OS" }
            binding.tvPeerDetails.text = "$osStr • $ipStr"

            // Traffic
            val rxStr = Formatter.formatFileSize(context, peer.rxBytes)
            val txStr = Formatter.formatFileSize(context, peer.txBytes)
            binding.tvPeerStats.text = "Rx: $rxStr | Tx: $txStr"

            // Exit node option
            val targetExitNode = peer.stableID.ifEmpty { displayName }
            if (peer.exitNodeOption) {
                binding.tvExitNodeBadge.visibility = View.VISIBLE
                binding.btnSetAsExitNode.visibility = View.VISIBLE
                binding.btnSetAsExitNode.setOnClickListener {
                    onSetAsExitNode(targetExitNode)
                }
            } else {
                binding.tvExitNodeBadge.visibility = View.GONE
                binding.btnSetAsExitNode.visibility = View.GONE
                binding.btnSetAsExitNode.setOnClickListener(null)
            }

            binding.root.setOnClickListener {
                if (peer.tailscaleIps.isNotEmpty()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("IP", peer.tailscaleIps.first()))
                    Snackbar.make(binding.root, R.string.copied_to_clipboard, Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    object PeerDiffCallback : DiffUtil.ItemCallback<TailscalePeer>() {
        override fun areItemsTheSame(oldItem: TailscalePeer, newItem: TailscalePeer): Boolean {
            return if (oldItem.stableID.isNotEmpty() && newItem.stableID.isNotEmpty()) {
                oldItem.stableID == newItem.stableID
            } else if (oldItem.name.isNotEmpty()) {
                oldItem.name == newItem.name
            } else {
                oldItem.id == newItem.id
            }
        }

        override fun areContentsTheSame(oldItem: TailscalePeer, newItem: TailscalePeer): Boolean {
            return oldItem == newItem
        }
    }
}
