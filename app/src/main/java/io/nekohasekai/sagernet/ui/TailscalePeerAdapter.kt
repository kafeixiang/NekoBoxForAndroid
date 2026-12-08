package io.nekohasekai.sagernet.ui

import android.graphics.Color
import android.graphics.Typeface
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.nekohasekai.sagernet.api.TailscalePeer
import io.nekohasekai.sagernet.databinding.ItemTailscalePeerBinding

sealed class TailscalePeerListItem {
    data class Header(val title: String) : TailscalePeerListItem()
    data class Peer(val peer: TailscalePeer) : TailscalePeerListItem()
}

class TailscalePeerAdapter(
    private val onPeerClick: (TailscalePeer) -> Unit,
    private val onSetAsExitNode: (String) -> Unit,
) : ListAdapter<TailscalePeerListItem, RecyclerView.ViewHolder>(ItemDiffCallback) {

    companion object {
        private const val VIEW_TYPE_HEADER = 0
        private const val VIEW_TYPE_PEER = 1
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is TailscalePeerListItem.Header -> VIEW_TYPE_HEADER
        is TailscalePeerListItem.Peer -> VIEW_TYPE_PEER
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_HEADER) {
            val density = parent.resources.displayMetrics.density
            val tv = TextView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                setPadding((8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.GRAY)
            }
            HeaderViewHolder(tv)
        } else {
            val binding = ItemTailscalePeerBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
            PeerViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is TailscalePeerListItem.Header -> (holder as HeaderViewHolder).bind(item.title)
            is TailscalePeerListItem.Peer -> (holder as PeerViewHolder).bind(item.peer)
        }
    }

    class HeaderViewHolder(private val textView: TextView) : RecyclerView.ViewHolder(textView) {
        fun bind(title: String) {
            textView.text = title
        }
    }

    inner class PeerViewHolder(
        private val binding: ItemTailscalePeerBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(peer: TailscalePeer) {
            val context = binding.root.context
            val displayName = peer.displayName.ifEmpty { peer.name.ifEmpty { peer.id.toString() } }
            binding.tvPeerName.text = displayName

            val dotColor = if (peer.online) {
                Color.parseColor("#4CAF50")
            } else {
                Color.parseColor("#9E9E9E")
            }
            binding.viewPeerStatusDot.background?.setTint(dotColor)

            val ipStr = peer.tailscaleIps.joinToString(", ").ifEmpty { "No IP" }
            val osStr = peer.os.ifEmpty { "Unknown OS" }
            binding.tvPeerDetails.text = "$osStr • $ipStr"

            val rxStr = Formatter.formatFileSize(context, peer.rxBytes)
            val txStr = Formatter.formatFileSize(context, peer.txBytes)
            binding.tvPeerStats.text = "Rx: $rxStr | Tx: $txStr"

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

    object ItemDiffCallback : DiffUtil.ItemCallback<TailscalePeerListItem>() {
        override fun areItemsTheSame(oldItem: TailscalePeerListItem, newItem: TailscalePeerListItem): Boolean {
            return when {
                oldItem is TailscalePeerListItem.Header && newItem is TailscalePeerListItem.Header ->
                    oldItem.title == newItem.title
                oldItem is TailscalePeerListItem.Peer && newItem is TailscalePeerListItem.Peer -> {
                    val o = oldItem.peer
                    val n = newItem.peer
                    if (o.stableID.isNotEmpty() && n.stableID.isNotEmpty()) {
                        o.stableID == n.stableID
                    } else if (o.peerId.isNotEmpty()) {
                        o.peerId == n.peerId
                    } else {
                        o.id == n.id
                    }
                }
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: TailscalePeerListItem, newItem: TailscalePeerListItem): Boolean {
            return oldItem == newItem
        }
    }
}
