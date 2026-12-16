package io.nekohasekai.sagernet.ui

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.nekohasekai.sagernet.api.ConnectionItem
import io.nekohasekai.sagernet.databinding.ItemDashboardConnectionBinding
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.dp2pxf
import io.nekohasekai.sagernet.utils.DashboardThemeColors
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import io.nekohasekai.sagernet.utils.PackageCache
import java.util.concurrent.ConcurrentHashMap

object AppIconCache {
    private val UID_REGEX = Regex("\\((\\d+)\\)")
    private val iconCache = ConcurrentHashMap<String, Drawable>()
    private val labelCache = ConcurrentHashMap<String, String>()

    internal fun extractPackageCandidate(raw: String): String? {
        if (raw.isBlank() || raw.startsWith("uid:")) return null
        return raw.substringBefore(" ")
            .substringBefore("(")
            .substringBefore(":")
            .substringAfterLast("/")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    fun getAppInfo(processPath: String?, process: String?, uid: Int, pm: PackageManager): Pair<String?, Drawable?> {
        val path = processPath.orEmpty()
        val proc = process.orEmpty()

        // 1. Extract UID from "(12345)" in processPath or process
        val extractedUid = UID_REGEX.find(path)?.groupValues?.get(1)?.toIntOrNull()
            ?: UID_REGEX.find(proc)?.groupValues?.get(1)?.toIntOrNull()
            ?: if (uid > 0) uid else -1

        // 2. Extract package name candidate
        val rawCandidate = extractPackageCandidate(path) ?: extractPackageCandidate(proc)

        // 3. Resolve target package name
        val targetPkg = when {
            !rawCandidate.isNullOrBlank() && (rawCandidate.contains(".") || rawCandidate == "android") -> rawCandidate
            extractedUid > 0 -> {
                try {
                    pm.getPackagesForUid(extractedUid)?.firstOrNull() ?: PackageCache[extractedUid]?.firstOrNull()
                } catch (_: Exception) {
                    PackageCache[extractedUid]?.firstOrNull()
                }
            }
            else -> rawCandidate
        } ?: return null to null

        val cachedLabel = labelCache[targetPkg]
        val cachedIcon = iconCache[targetPkg]
        if (cachedLabel != null && cachedIcon != null) {
            return cachedLabel to cachedIcon
        }

        if (targetPkg == "android") {
            val label = "Android 系统"
            val icon = try { pm.getDefaultActivityIcon() } catch (_: Exception) { null }
            labelCache[targetPkg] = label
            if (icon != null) iconCache[targetPkg] = icon
            return label to icon
        }

        val appInfo = try {
            pm.getApplicationInfo(targetPkg, 0)
        } catch (_: Exception) {
            runCatching { PackageCache.installedApps[targetPkg] }.getOrNull()
        }

        val label = cachedLabel ?: try {
            appInfo?.loadLabel(pm)?.toString()?.also { labelCache[targetPkg] = it } ?: targetPkg
        } catch (_: Exception) { targetPkg }

        val icon = cachedIcon ?: try {
            pm.getApplicationIcon(targetPkg).also { iconCache[targetPkg] = it }
        } catch (_: Exception) {
            try {
                appInfo?.loadIcon(pm)?.also { iconCache[targetPkg] = it }
            } catch (_: Exception) { null }
        }

        return label to icon
    }
}

class DashboardConnectionsAdapter(
    private val onItemClick: (ConnectionItem) -> Unit,
    private val onCloseConnection: (String) -> Unit,
) : ListAdapter<ConnectionItem, DashboardConnectionsAdapter.ConnViewHolder>(ConnDiffCallback) {

    private var cachedPalette: io.nekohasekai.sagernet.utils.DashboardPalette? = null
    private var cachedUiMode: Int = -1

    private fun resolvePalette(context: android.content.Context): io.nekohasekai.sagernet.utils.DashboardPalette {
        val uiMode = context.resources.configuration.uiMode
        val existing = cachedPalette
        if (existing != null && cachedUiMode == uiMode) return existing
        return DashboardThemeColors.resolve(context).also {
            cachedPalette = it
            cachedUiMode = uiMode
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConnViewHolder {
        val binding = ItemDashboardConnectionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ConnViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ConnViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ConnViewHolder(
        private val binding: ItemDashboardConnectionBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ConnectionItem) {
            val context = binding.root.context
            val p = resolvePalette(context)

            binding.cardConnection.setCardBackgroundColor(p.cardBg)
            binding.cardConnection.strokeColor = p.cardStroke
            binding.cardConnection.strokeWidth = dp2px(1)
            binding.cardConnection.cardElevation = 0f

            // 1. Network & Inbound pill (e.g. TCP · tun-in)
            val net = item.network.ifEmpty { "tcp" }.uppercase()
            val inboundShort = item.inbound.ifEmpty { item.type }.substringAfter("/")
            binding.tvConnNetworkProtocol.text = if (inboundShort.isNotEmpty()) "$net · $inboundShort" else net
            binding.tvConnNetworkProtocol.background = DashboardThemeColors.roundedDrawable(p.protocolBadgeBg, dp2pxf(999))
            binding.tvConnNetworkProtocol.setTextColor(p.protocolBadgeText)

            // 2. Destination & optional distinct Host
            val dst = item.effectiveDst
            binding.tvConnDestination.text = dst
            binding.tvConnDestination.setTextColor(p.textSecondary)

            val showHost = item.host.isNotBlank() && !dst.startsWith(item.host)
            if (showHost) {
                binding.tvConnHost.text = item.host
                binding.tvConnHost.visibility = View.VISIBLE
            } else {
                binding.tvConnHost.visibility = View.GONE
            }

            // 3. Rule & Outbound Pill + Traffic Summary
            val rawRule = item.matchedRuleOrFinal
            val shortRule = rawRule
                .substringBefore("=>")
                .trim()
                .removePrefix("clash_mode=")
                .let {
                    when (it.lowercase()) {
                        "global" -> "全局"
                        "direct" -> "直连"
                        else -> it
                    }
                }
            val resolvedChains = item.chains.map { OutboundNameResolver.getDisplayName(it).ifEmpty { it } }
            val chainStr = resolvedChains.joinToString(" => ").ifEmpty {
                OutboundNameResolver.getDisplayName(item.outbound).ifEmpty { item.outbound }.ifEmpty { "Direct" }
            }
            binding.tvConnChain.text = "$shortRule => $chainStr"
            binding.tvConnChain.background = DashboardThemeColors.roundedDrawable(p.pillTrackBg, dp2pxf(999))
            binding.tvConnChain.setTextColor(p.readableAccent)

            val upTotal = Formatter.formatFileSize(context, item.upload)
            val downTotal = Formatter.formatFileSize(context, item.download)
            binding.tvConnTraffic.text = "▲ $upTotal · ▼ $downTotal"

            // Optional active live speed
            if (!item.isClosed && (item.uploadSpeed > 0L || item.downloadSpeed > 0L)) {
                val upSpeed = Formatter.formatFileSize(context, item.uploadSpeed)
                val downSpeed = Formatter.formatFileSize(context, item.downloadSpeed)
                binding.tvConnSpeed.text = "速率 ▲ $upSpeed/s · ▼ $downSpeed/s"
                binding.tvConnSpeed.visibility = View.VISIBLE
            } else {
                binding.tvConnSpeed.visibility = View.GONE
            }

            // Show status pill only when connection is closed to reduce active clutter
            if (item.isClosed) {
                binding.tvConnStatus.text = "已断开"
                binding.tvConnStatus.background = DashboardThemeColors.roundedDrawable(
                    ColorUtils.setAlphaComponent(p.dangerColor, if (p.isNight) 44 else 22),
                    dp2pxf(999),
                )
                binding.tvConnStatus.setTextColor(p.dangerColor)
                binding.tvConnStatus.visibility = View.VISIBLE
            } else {
                binding.tvConnStatus.visibility = View.GONE
            }

            // App Name & Native Icon directly (no outer box)
            val (appLabel, icon) = AppIconCache.getAppInfo(
                item.processPath,
                item.process,
                item.uid,
                context.packageManager
            )
            val displayName = appLabel
                ?: item.processPath.substringBefore(" ").substringBefore("(").substringAfterLast("/").trim().ifEmpty { item.process }.ifEmpty { "应用" }
            binding.tvConnAppName.text = displayName
            binding.tvConnAppName.setTextColor(p.textPrimary)
            if (icon != null) {
                binding.ivConnAppIcon.setImageDrawable(icon)
            } else {
                binding.ivConnAppIcon.setImageResource(android.R.drawable.sym_def_app_icon)
            }
            binding.ivConnAppIcon.visibility = View.VISIBLE

            binding.root.setOnClickListener {
                onItemClick(item)
            }

            binding.btnConnClose.setOnClickListener {
                onCloseConnection(item.id)
            }
        }
    }

    object ConnDiffCallback : DiffUtil.ItemCallback<ConnectionItem>() {
        override fun areItemsTheSame(oldItem: ConnectionItem, newItem: ConnectionItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ConnectionItem, newItem: ConnectionItem): Boolean {
            return oldItem == newItem
        }
    }
}
