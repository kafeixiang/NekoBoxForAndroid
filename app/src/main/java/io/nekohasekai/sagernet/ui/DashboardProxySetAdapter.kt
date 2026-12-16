package io.nekohasekai.sagernet.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.ProxyGroupItem
import io.nekohasekai.sagernet.databinding.ItemDashboardProxyGroupBinding
import io.nekohasekai.sagernet.databinding.ItemDashboardProxyNodeBinding
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.dp2pxf
import io.nekohasekai.sagernet.utils.DashboardPalette
import io.nekohasekai.sagernet.utils.DashboardThemeColors
import io.nekohasekai.sagernet.utils.OutboundNameResolver

class DashboardProxySetAdapter(
    private val onProxySelected: (group: String, proxy: String) -> Unit,
    private val onTestGroupDelay: (group: String) -> Unit,
    private val onTestProxyDelay: (proxy: String) -> Unit,
    private val onClearFixedProxy: (group: String) -> Unit = {},
) : ListAdapter<ProxyGroupItem, DashboardProxySetAdapter.GroupViewHolder>(GroupDiffCallback) {

    private val expandedGroups = mutableSetOf<String>()
    private val searchingGroups = mutableSetOf<String>()
    private val groupFilterQueries = mutableMapOf<String, String>()
    private val testingGroups = mutableSetOf<String>()
    private val testingProxies = mutableSetOf<String>()
    private val groupProgressMap = mutableMapOf<String, Pair<Int, Int>>()
    private val nodeViewPool = RecyclerView.RecycledViewPool()

    private var cachedPalette: DashboardPalette? = null
    private var cachedUiMode: Int = -1

    private fun resolvePalette(context: Context): DashboardPalette {
        val uiMode = context.resources.configuration.uiMode
        val existing = cachedPalette
        if (existing != null && cachedUiMode == uiMode) return existing
        return DashboardThemeColors.resolve(context).also {
            cachedPalette = it
            cachedUiMode = uiMode
        }
    }

    private fun notifyGroupChanged(groupName: String) {
        val idx = currentList.indexOfFirst { it.name == groupName }
        if (idx >= 0) notifyItemChanged(idx)
    }

    fun setGroupProgress(progress: Map<String, Pair<Int, Int>>) {
        val changed = mutableSetOf<String>()
        for ((k, v) in groupProgressMap) {
            if (progress[k] != v) changed.add(k)
        }
        for ((k, v) in progress) {
            if (groupProgressMap[k] != v) changed.add(k)
        }
        groupProgressMap.clear()
        groupProgressMap.putAll(progress)
        for (name in changed) {
            notifyGroupChanged(name)
        }
    }

    fun setGroupTesting(groupName: String, isTesting: Boolean) {
        val changed = if (isTesting) testingGroups.add(groupName) else testingGroups.remove(groupName)
        if (changed) notifyGroupChanged(groupName)
    }

    fun setProxyTesting(proxyTag: String, isTesting: Boolean) {
        val changed = if (isTesting) testingProxies.add(proxyTag) else testingProxies.remove(proxyTag)
        if (!changed) return
        currentList.forEachIndexed { idx, group ->
            if (proxyTag in group.all) notifyItemChanged(idx)
        }
    }

    private fun showNodeContextMenu(view: View, groupName: String, targetTag: String, canClearFixed: Boolean) {
        val popup = androidx.appcompat.widget.PopupMenu(view.context, view)
        popup.menu.add("连接测试")
        if (canClearFixed) {
            popup.menu.add("清除固定节点")
        }
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.title) {
                "清除固定节点" -> onClearFixedProxy(groupName)
                else -> onTestProxyDelay(targetTag)
            }
            true
        }
        popup.show()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val binding = ItemDashboardProxyGroupBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return GroupViewHolder(binding)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class GroupViewHolder(
        private val binding: ItemDashboardProxyGroupBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        private var searchWatcher: TextWatcher? = null
        private val nodeAdapter = NodeAdapter()

        init {
            binding.rvGroupNodes.layoutManager = GridLayoutManager(binding.root.context, 2)
            binding.rvGroupNodes.setRecycledViewPool(nodeViewPool)
            binding.rvGroupNodes.adapter = nodeAdapter
        }

        fun bind(group: ProxyGroupItem) {
            val context = binding.root.context
            val p = resolvePalette(context)
            val isExpanded = expandedGroups.contains(group.name)
            val isSearching = searchingGroups.contains(group.name)
            val progress = groupProgressMap[group.name]
            val isTesting = testingGroups.contains(group.name) || progress != null

            // Card surface & hairline border
            binding.cardProxyGroup.setCardBackgroundColor(p.cardBg)
            binding.cardProxyGroup.strokeColor = p.cardStroke
            binding.cardProxyGroup.strokeWidth = dp2px(1)
            binding.cardProxyGroup.cardElevation = 0f

            // Group title + pill type + selected summary
            binding.tvProxyGroupName.text = group.name
            binding.tvProxyGroupName.setTextColor(p.readableAccent)
            binding.tvProxyGroupType.text = group.type
            binding.tvProxyGroupType.background = DashboardThemeColors.roundedDrawable(p.pillTrackBg, dp2pxf(8))
            binding.tvProxyGroupType.setTextColor(p.readableAccent)

            val displaySelected = OutboundNameResolver.getDisplayName(group.now).ifEmpty { "未选择" }
            binding.tvProxyGroupSummary.text = if (isExpanded) {
                "${group.all.size} 节点 · 已选 $displaySelected"
            } else {
                "共 ${group.all.size} 节点 · 点击展开"
            }

            // Theme action circles
            binding.btnGroupDelayTest.background = DashboardThemeColors.circleDrawable(p.primary)
            binding.ivGroupBolt.imageTintList = ColorStateList.valueOf(p.onPrimary)
            binding.tvGroupTestingProgress.setTextColor(p.onPrimary)
            binding.pbGroupTesting.indeterminateTintList = ColorStateList.valueOf(p.onPrimary)

            val softCircleBg = DashboardThemeColors.circleDrawable(p.pillTrackBg)
            binding.btnGroupClearFixed.background = softCircleBg
            binding.btnGroupClearFixed.imageTintList = ColorStateList.valueOf(p.readableAccent)
            binding.btnGroupSearch.background = DashboardThemeColors.circleDrawable(p.pillTrackBg)
            binding.btnGroupSearch.imageTintList = ColorStateList.valueOf(p.readableAccent)
            binding.btnGroupExpand.background = DashboardThemeColors.circleDrawable(p.pillTrackBg)
            binding.btnGroupExpand.imageTintList = ColorStateList.valueOf(p.readableAccent)

            // Testing state for lightning bolt and top progress bar
            binding.progressGroupTesting.visibility = if (isTesting) View.VISIBLE else View.GONE
            if (progress != null) {
                binding.pbGroupTesting.visibility = View.GONE
                binding.ivGroupBolt.visibility = View.GONE
                binding.tvGroupTestingProgress.visibility = View.VISIBLE
                binding.tvGroupTestingProgress.text = "${progress.first}/${progress.second}"
            } else if (isTesting) {
                binding.pbGroupTesting.visibility = View.VISIBLE
                binding.ivGroupBolt.visibility = View.GONE
                binding.tvGroupTestingProgress.visibility = View.GONE
            } else {
                binding.pbGroupTesting.visibility = View.GONE
                binding.ivGroupBolt.visibility = View.VISIBLE
                binding.tvGroupTestingProgress.visibility = View.GONE
            }
            binding.btnGroupDelayTest.setOnClickListener {
                onTestGroupDelay(group.name)
            }

            // Clear Fixed Proxy button
            val hasFixed = group.fixed.isNotBlank()
            binding.btnGroupClearFixed.visibility = if (hasFixed) View.VISIBLE else View.GONE
            binding.btnGroupClearFixed.setOnClickListener {
                onClearFixedProxy(group.name)
            }

            // Search toggle
            binding.btnGroupSearch.visibility = if (isExpanded) View.VISIBLE else View.GONE
            binding.btnGroupSearch.setOnClickListener {
                if (searchingGroups.contains(group.name)) {
                    searchingGroups.remove(group.name)
                    groupFilterQueries.remove(group.name)
                    binding.layoutGroupSearch.visibility = View.GONE
                    binding.etGroupSearch.text = null
                } else {
                    searchingGroups.add(group.name)
                    binding.layoutGroupSearch.visibility = View.VISIBLE
                    binding.etGroupSearch.requestFocus()
                }
                bindNodes(group)
            }

            // Expand / Collapse toggle
            binding.btnGroupExpand.setImageResource(
                if (isExpanded) R.drawable.ic_baseline_expand_less_24 else R.drawable.ic_baseline_expand_more_24
            )
            val toggleExpand = {
                if (isExpanded) {
                    expandedGroups.remove(group.name)
                    searchingGroups.remove(group.name)
                    groupFilterQueries.remove(group.name)
                } else {
                    expandedGroups.add(group.name)
                }
                notifyItemChanged(bindingAdapterPosition)
            }
            binding.btnGroupExpand.setOnClickListener { toggleExpand() }

            // Collapsed: Selected Node Card
            if (isExpanded) {
                binding.cardSelectedNode.visibility = View.GONE
                binding.rvGroupNodes.visibility = View.VISIBLE
                binding.layoutGroupSearch.visibility = if (isSearching) View.VISIBLE else View.GONE
            } else {
                binding.cardSelectedNode.visibility = View.VISIBLE
                binding.rvGroupNodes.visibility = View.GONE
                binding.layoutGroupSearch.visibility = View.GONE

                binding.cardSelectedNode.setCardBackgroundColor(p.cardTintedBg)
                binding.cardSelectedNode.strokeColor = p.cardStroke
                binding.cardSelectedNode.strokeWidth = dp2px(1)
                binding.dotSelectedNode.background = DashboardThemeColors.circleDrawable(p.readableAccent)

                binding.tvSelectedNodeName.text = displaySelected
                binding.tvSelectedNodeName.setTextColor(p.textPrimary)
                val nowDelay = group.delayMap[group.now] ?: 0
                if (nowDelay > 0) {
                    binding.tvSelectedNodeDelay.text = "${nowDelay}ms"
                    binding.tvSelectedNodeDelay.setTextColor(delayColor(nowDelay))
                } else {
                    binding.tvSelectedNodeDelay.text = "--"
                    binding.tvSelectedNodeDelay.setTextColor(p.textSecondary)
                }

                binding.cardSelectedNode.setOnClickListener { toggleExpand() }
                binding.cardSelectedNode.setOnLongClickListener { view ->
                    showNodeContextMenu(view, group.name, group.now, group.fixed.isNotBlank())
                    true
                }
            }

            // Search input listener (remove previous watcher to prevent ViewHolder TextWatcher leak)
            searchWatcher?.let { binding.etGroupSearch.removeTextChangedListener(it) }
            val savedQuery = groupFilterQueries[group.name].orEmpty()
            if (binding.etGroupSearch.text?.toString().orEmpty() != savedQuery) {
                binding.etGroupSearch.setText(savedQuery)
                binding.etGroupSearch.setSelection(savedQuery.length)
            }
            val watcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(text: Editable?) {
                    groupFilterQueries[group.name] = text?.toString().orEmpty().trim().lowercase()
                    bindNodes(group)
                }
            }
            searchWatcher = watcher
            binding.etGroupSearch.addTextChangedListener(watcher)

            if (isExpanded) {
                bindNodes(group)
            }
        }

        private fun bindNodes(group: ProxyGroupItem) {
            val query = groupFilterQueries[group.name].orEmpty()
            val filteredNodes = if (query.isEmpty()) {
                group.all
            } else {
                group.all.filter { tag ->
                    val name = OutboundNameResolver.getDisplayName(tag).lowercase()
                    name.contains(query) || tag.lowercase().contains(query)
                }
            }

            nodeAdapter.update(group, filteredNodes)
        }

        private fun delayColor(delay: Int): Int {
            return when {
                delay < 300 -> Color.parseColor("#4CAF50") // Green
                delay < 600 -> Color.parseColor("#FFA000") // Orange
                else -> Color.parseColor("#FF5252") // Red
            }
        }
    }

    inner class NodeAdapter : RecyclerView.Adapter<NodeAdapter.NodeViewHolder>() {

        private var group: ProxyGroupItem? = null
        private var nodes: List<String> = emptyList()

        fun update(newGroup: ProxyGroupItem, newNodes: List<String>) {
            group = newGroup
            nodes = newNodes
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NodeViewHolder {
            val binding = ItemDashboardProxyNodeBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            )
            return NodeViewHolder(binding)
        }

        override fun onBindViewHolder(holder: NodeViewHolder, position: Int) {
            val currentGroup = group ?: return
            holder.bind(currentGroup, nodes[position])
        }

        override fun getItemCount(): Int = nodes.size

        inner class NodeViewHolder(
            private val binding: ItemDashboardProxyNodeBinding,
        ) : RecyclerView.ViewHolder(binding.root) {

            fun bind(group: ProxyGroupItem, tag: String) {
                val context = binding.root.context
                val p = resolvePalette(context)
                val isSelected = (tag == group.now)
                val displayName = OutboundNameResolver.getDisplayName(tag)
                val protocolType = group.itemTypes[tag]?.takeIf { it.isNotBlank() }
                    ?: OutboundNameResolver.getProtocolType(tag)
                val delay = group.delayMap[tag] ?: 0

                binding.tvNodeName.text = displayName
                binding.tvNodeName.setTextColor(p.textPrimary)
                binding.tvNodeType.text = protocolType
                binding.tvNodeType.setTextColor(p.textSecondary)
                binding.ivNodeSelected.visibility = if (isSelected) View.VISIBLE else View.GONE
                binding.ivNodeSelected.imageTintList = ColorStateList.valueOf(p.readableAccent)

                val smartInfo = group.smartInfoMap[tag]
                if (!smartInfo.isNullOrBlank()) {
                    binding.tvNodeSmartInfo.text = smartInfo
                    binding.tvNodeSmartInfo.visibility = View.VISIBLE
                } else {
                    binding.tvNodeSmartInfo.visibility = View.GONE
                }

                val isNodeTesting = testingProxies.contains(tag)
                binding.pbNodeTesting.visibility = if (isNodeTesting) View.VISIBLE else View.GONE
                binding.tvNodeDelay.visibility = if (isNodeTesting) View.GONE else View.VISIBLE

                // Delay text
                if (delay > 0) {
                    binding.tvNodeDelay.text = "${delay}ms"
                    binding.tvNodeDelay.setTextColor(when {
                        delay < 300 -> Color.parseColor("#2E9E5B")
                        delay < 600 -> Color.parseColor("#E68A00")
                        else -> p.dangerColor
                    })
                } else {
                    binding.tvNodeDelay.text = "--"
                    binding.tvNodeDelay.setTextColor(p.textSecondary)
                }

                // Selected styling synced with current app theme
                if (isSelected) {
                    binding.cardProxyNode.setStrokeColor(ColorStateList.valueOf(p.readableAccent))
                    binding.cardProxyNode.strokeWidth = (dp2pxf(1) * 1.5f).toInt().coerceAtLeast(1)
                    binding.cardProxyNode.setCardBackgroundColor(p.cardTintedBg)
                } else {
                    binding.cardProxyNode.setStrokeColor(ColorStateList.valueOf(p.cardStroke))
                    binding.cardProxyNode.strokeWidth = dp2px(1)
                    binding.cardProxyNode.setCardBackgroundColor(p.cardBg)
                }

                if (group.selectable) {
                    binding.root.isClickable = true
                    binding.root.setOnClickListener {
                        onProxySelected(group.name, tag)
                    }
                } else {
                    binding.root.isClickable = false
                    binding.root.setOnClickListener(null)
                }

                binding.root.setOnLongClickListener { view ->
                    showNodeContextMenu(view, group.name, tag, group.fixed == tag)
                    true
                }
            }
        }
    }

    object GroupDiffCallback : DiffUtil.ItemCallback<ProxyGroupItem>() {
        override fun areItemsTheSame(oldItem: ProxyGroupItem, newItem: ProxyGroupItem): Boolean {
            return oldItem.name == newItem.name
        }

        override fun areContentsTheSame(oldItem: ProxyGroupItem, newItem: ProxyGroupItem): Boolean {
            return oldItem == newItem
        }
    }
}
