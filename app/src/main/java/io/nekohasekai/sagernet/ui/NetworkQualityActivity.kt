package io.nekohasekai.sagernet.ui

import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.NetworkQualityProgressPayload
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

class NetworkQualityActivity : ThemedActivity() {

    companion object {
        const val DEFAULT_CONFIG_URL = "https://mensura.cdn-apple.com/api/v1/gm/config"

        internal fun formatCapacityMbps(bps: Long): String {
            if (bps <= 0L) return "-"
            val mbps = bps / 1_000_000.0
            return String.format(Locale.US, "%.2f Mbps", mbps)
        }

        internal fun formatReport(p: NetworkQualityProgressPayload): String {
            val phaseLabel = when (p.phase) {
                0 -> "Idle (空闲延迟测试)"
                1 -> "Download (下载测试)"
                2 -> "Upload (上传测试)"
                3 -> "Done (完成)"
                else -> "Phase ${p.phase}"
            }
            return buildString {
                appendLine("阶段: $phaseLabel")
                if (p.idleLatencyMs > 0) appendLine("空闲延迟: ${p.idleLatencyMs} ms")
                appendLine("下载带宽: ${formatCapacityMbps(p.downloadCapacity)}")
                appendLine("上传带宽: ${formatCapacityMbps(p.uploadCapacity)}")
                if (p.downloadRPM > 0) appendLine("下载响应 (RPM): ${p.downloadRPM}")
                if (p.uploadRPM > 0) appendLine("上传响应 (RPM): ${p.uploadRPM}")
                if (p.elapsedMs > 0) appendLine("已耗时: ${String.format(Locale.US, "%.1f s", p.elapsedMs / 1000.0)}")
            }.trimEnd()
        }
    }

    private var testJob: Job? = null
    private var outboundTags: List<String> = listOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        val appbar = layoutInflater.inflate(R.layout.layout_appbar, root, false).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        root.addView(appbar)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        // Settings card
        val configCard = MaterialCardView(this).apply {
            radius = (12 * resources.displayMetrics.density)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = pad }
        }
        val configBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        configBox.addView(TextView(this).apply { text = "配置 URL"; textSize = 13f })
        val etConfigUrl = EditText(this).apply {
            setText(DEFAULT_CONFIG_URL)
            isSingleLine = true
        }
        configBox.addView(etConfigUrl)

        configBox.addView(TextView(this).apply {
            text = getString(R.string.outbound)
            textSize = 13f
            setPadding(0, pad / 2, 0, 0)
        })
        val spOutbound = Spinner(this)
        val available = DashboardDaemonClient.getAvailableOutboundTags()
        outboundTags = listOf("") + available
        val labels = listOf("默认（跟随路由）") + available.map { tag ->
            val display = OutboundNameResolver.getDisplayName(tag)
            if (display.isNotBlank() && display != tag) "$display ($tag)" else tag
        }
        spOutbound.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        configBox.addView(spOutbound)

        configBox.addView(TextView(this).apply {
            text = "最大测试时长（秒）"
            textSize = 13f
            setPadding(0, pad / 2, 0, 0)
        })
        val etMaxRuntime = EditText(this).apply {
            setText("20")
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        configBox.addView(etMaxRuntime)

        val swSerial = SwitchMaterial(this).apply {
            text = "串行模式（依次测下载与上传）"
            isChecked = false
        }
        configBox.addView(swSerial)

        val swHttp3 = SwitchMaterial(this).apply {
            text = "启用 HTTP/3"
            isChecked = false
        }
        configBox.addView(swHttp3)

        configCard.addView(configBox)
        content.addView(configCard)

        // Result card
        val resultCard = MaterialCardView(this).apply {
            radius = (12 * resources.displayMetrics.density)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = pad }
        }
        val resultBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        resultBox.addView(TextView(this).apply {
            text = "测试结果"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, pad / 2)
        })
        val tvResult = TextView(this).apply {
            text = "点击开始进行网络质量与缓冲膨胀 (RPM) 测速"
            textSize = 14f
            setTextIsSelectable(true)
        }
        resultBox.addView(tvResult)
        resultCard.addView(resultBox)
        content.addView(resultCard)

        val btnStart = MaterialButton(this).apply {
            text = getString(R.string.start)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        content.addView(btnStart)

        root.addView(ScrollView(this).apply { addView(content) })
        setContentView(root)

        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply {
            setTitle(R.string.network_quality_test)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.baseline_arrow_back_24)
        }

        btnStart.setOnClickListener {
            if (testJob?.isActive == true) {
                testJob?.cancel()
                testJob = null
                btnStart.setText(R.string.start)
                return@setOnClickListener
            }
            if (!DataStore.serviceState.connected || DataStore.effectiveDashboardPort() <= 0) {
                AlertDialog.Builder(this)
                    .setTitle(R.string.error_title)
                    .setMessage("请先启动 VPN 连接后再执行网络质量测速。")
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                return@setOnClickListener
            }

            val configUrl = etConfigUrl.text?.toString()?.trim().orEmpty().ifEmpty { DEFAULT_CONFIG_URL }
            val outboundTag = outboundTags.getOrElse(spOutbound.selectedItemPosition) { "" }
            val maxRuntime = etMaxRuntime.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(5, 120) ?: 20
            val serial = swSerial.isChecked
            val http3 = swHttp3.isChecked

            btnStart.setText(R.string.stop)
            tvResult.text = "正在连接测速服务器…"

            testJob = lifecycleScope.launch {
                try {
                    DashboardDaemonClient.startNetworkQualityTest(
                        configURL = configUrl,
                        outboundTag = outboundTag,
                        serial = serial,
                        maxRuntimeSeconds = maxRuntime,
                        http3 = http3,
                    ).collect { progress ->
                        if (progress.error.isNotEmpty()) {
                            showError(progress.error)
                            return@collect
                        }
                        tvResult.text = formatReport(progress)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showError(e.readableMessage)
                } finally {
                    btnStart.setText(R.string.start)
                }
            }
        }
    }

    private fun showError(msg: String) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle(R.string.error_title)
            .setMessage(msg)
            .setPositiveButton(android.R.string.ok, null)
            .runCatching { show() }
    }

    override fun onDestroy() {
        testJob?.cancel()
        super.onDestroy()
    }
}
