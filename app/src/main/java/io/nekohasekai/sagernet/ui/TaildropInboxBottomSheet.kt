package io.nekohasekai.sagernet.ui

import android.graphics.Color
import android.os.Bundle
import android.text.format.Formatter
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.TaildropInboxPayload
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TaildropInboxBottomSheet : BottomSheetDialogFragment() {

    companion object {
        private const val ARG_ENDPOINT_TAG = "arg_endpoint_tag"

        fun newInstance(endpointTag: String): TaildropInboxBottomSheet {
            return TaildropInboxBottomSheet().apply {
                arguments = Bundle().apply { putString(ARG_ENDPOINT_TAG, endpointTag) }
            }
        }
    }

    private var endpointTag: String = ""
    private var pendingDownloadFileName: String? = null
    private lateinit var rootContainer: LinearLayout
    private lateinit var contentContainer: LinearLayout

    private val saveFileLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val fileName = pendingDownloadFileName ?: return@registerForActivityResult
        pendingDownloadFileName = null
        if (uri == null) return@registerForActivityResult
        viewLifecycleOwner.lifecycleScope.launch {
            val ok = try {
                requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                    DashboardDaemonClient.downloadTaildropFile(endpointTag, fileName, out)
                } == true
            } catch (_: Exception) {
                false
            }
            if (isAdded) {
                Snackbar.make(
                    rootContainer,
                    if (ok) "已保存文件：$fileName" else "保存失败：$fileName",
                    Snackbar.LENGTH_SHORT,
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        endpointTag = arguments?.getString(ARG_ENDPOINT_TAG).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        val pad = dp(16)
        rootContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val title = TextView(ctx).apply {
            val epName = OutboundNameResolver.getDisplayName(endpointTag)
            text = "${getString(R.string.taildrop)} · $epName"
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, dp(12))
        }
        rootContainer.addView(title)

        contentContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        rootContainer.addView(contentContainer)

        return ScrollView(ctx).apply { addView(rootContainer) }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewLifecycleOwner.lifecycleScope.launch {
            DashboardDaemonClient.markTaildropInboxRead(endpointTag)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                DashboardDaemonClient.subscribeTaildropInbox(endpointTag).collect { inbox ->
                    renderInbox(inbox)
                }
            }
        }
    }

    private fun renderInbox(inbox: TaildropInboxPayload) {
        val ctx = requireContext()
        contentContainer.removeAllViews()

        if (inbox.receiving.isEmpty() && inbox.files.isEmpty()) {
            contentContainer.addView(TextView(ctx).apply {
                text = "暂无待接收或已收到的文件"
                textSize = 14f
                setTextColor(Color.GRAY)
                gravity = Gravity.CENTER
                setPadding(0, dp(24), 0, dp(24))
            })
            return
        }

        if (inbox.receiving.isNotEmpty()) {
            contentContainer.addView(sectionHeader("正在接收 (${inbox.receiving.size})"))
            for (item in inbox.receiving) {
                val card = MaterialCardView(ctx).apply {
                    radius = dp(10).toFloat()
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(8) }
                }
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                row.addView(TextView(ctx).apply {
                    text = item.name
                    textSize = 15f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
                val pct = if (item.size > 0) ((item.receivedBytes * 100) / item.size).toInt() else 0
                row.addView(TextView(ctx).apply {
                    val rec = Formatter.formatFileSize(ctx, item.receivedBytes)
                    val tot = Formatter.formatFileSize(ctx, item.size)
                    text = "${item.senderName.ifEmpty { item.senderID }} · $rec / $tot ($pct%)"
                    textSize = 12f
                    setTextColor(Color.GRAY)
                })
                row.addView(MaterialButton(ctx).apply {
                    text = getString(android.R.string.cancel)
                    setOnClickListener {
                        viewLifecycleOwner.lifecycleScope.launch {
                            DashboardDaemonClient.cancelTaildropReceiving(endpointTag, item.senderID, item.name)
                        }
                    }
                })
                card.addView(row)
                contentContainer.addView(card)
            }
        }

        if (inbox.files.isNotEmpty()) {
            contentContainer.addView(sectionHeader("已收到文件 (${inbox.files.size})"))
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            for (file in inbox.files) {
                val card = MaterialCardView(ctx).apply {
                    radius = dp(10).toFloat()
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply { bottomMargin = dp(8) }
                }
                val box = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                }
                box.addView(TextView(ctx).apply {
                    text = file.name
                    textSize = 15f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
                val meta = buildList {
                    add(Formatter.formatFileSize(ctx, file.size))
                    if (file.senderName.isNotBlank()) add(file.senderName)
                    if (file.modifiedAt > 0L) add(fmt.format(Date(file.modifiedAt * 1000L)))
                }.joinToString(" · ")
                box.addView(TextView(ctx).apply {
                    text = meta
                    textSize = 12f
                    setTextColor(Color.GRAY)
                    setPadding(0, dp(2), 0, dp(8))
                })
                val actions = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                actions.addView(MaterialButton(ctx).apply {
                    text = "保存"
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(8)
                    }
                    setOnClickListener {
                        pendingDownloadFileName = file.name
                        saveFileLauncher.launch(file.name)
                    }
                })
                actions.addView(MaterialButton(ctx).apply {
                    text = getString(R.string.delete)
                    setTextColor(Color.parseColor("#E53935"))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener {
                        viewLifecycleOwner.lifecycleScope.launch {
                            val ok = DashboardDaemonClient.deleteTaildropFile(endpointTag, file.name)
                            if (isAdded && !ok) {
                                Snackbar.make(rootContainer, R.string.error_title, Snackbar.LENGTH_SHORT).show()
                            }
                        }
                    }
                })
                box.addView(actions)
                card.addView(box)
                contentContainer.addView(card)
            }
        }
    }

    private fun sectionHeader(text: String): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = 13f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(8), 0, dp(6))
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
