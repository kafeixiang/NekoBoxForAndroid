package io.nekohasekai.sagernet.ui

import android.graphics.Color
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.nekohasekai.sagernet.api.TailscalePeer
import io.nekohasekai.sagernet.databinding.ItemTailscalePeerBinding

class TailscalePeerAdapter(
    private val onPeerClick: (TailscalePeer) -> Unit,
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
            val displayName = peer.displayName.ifEmpty { peer.name.ifEmpty { peer.id.toString() } }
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
                onPeerClick(peer)
            }
        }
    }

    object PeerDiffCallback : DiffUtil.ItemCallback<TailscalePeer>() {
        override fun areItemsTheSame(oldItem: TailscalePeer, newItem: TailscalePeer): Boolean {
            return if (oldItem.stableID.isNotEmpty() && newItem.stableID.isNotEmpty()) {
                oldItem.stableID == newItem.stableID
            } else if (oldItem.peerId.isNotEmpty()) {
                oldItem.peerId == newItem.peerId
            } else {
                oldItem.id == newItem.id
            }
        }

        override fun areContentsTheSame(oldItem: TailscalePeer, newItem: TailscalePeer): Boolean {
            return oldItem == newItem
        }
    }
}
