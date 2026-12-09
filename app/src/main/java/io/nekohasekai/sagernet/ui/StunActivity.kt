package io.nekohasekai.sagernet.ui

import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.STUNTestProgressPayload
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.LayoutStunBinding
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import libcore.Libcore

class StunActivity : ThemedActivity() {

    private lateinit var binding: LayoutStunBinding
    private var testJob: Job? = null
    private var outboundTags: List<String> = listOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = LayoutStunBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply {
            setTitle(R.string.stun_test)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.baseline_arrow_back_24)
        }

        setupOutboundSpinner()

        binding.stunTest.setOnClickListener {
            if (testJob?.isActive == true) {
                testJob?.cancel()
                testJob = null
                binding.waitLayout.isVisible = false
                binding.stunTest.setText(R.string.start)
            } else {
                doTest()
            }
        }
    }

    private fun setupOutboundSpinner() {
        val connected = DataStore.serviceState.connected && DataStore.effectiveDashboardPort() > 0
        binding.lblStunOutbound.isVisible = connected
        binding.stunOutboundSpinner.isVisible = connected
        if (!connected) {
            outboundTags = listOf("")
            return
        }
        val available = DashboardDaemonClient.getAvailableOutboundTags()
        outboundTags = listOf("") + available
        val labels = listOf("默认（跟随路由）") + available.map { tag ->
            val display = OutboundNameResolver.getDisplayName(tag)
            if (display.isNotBlank() && display != tag) "$display ($tag)" else tag
        }
        binding.stunOutboundSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            labels,
        )
    }

    fun doTest() {
        testJob?.cancel()
        val server = binding.natStunServer.text?.toString()?.trim().orEmpty()
        val useDaemon = DataStore.serviceState.connected && DataStore.effectiveDashboardPort() > 0
        if (useDaemon) {
            val selectedTag = outboundTags.getOrElse(binding.stunOutboundSpinner.selectedItemPosition) { "" }
            binding.waitLayout.isVisible = false
            binding.stunTest.setText(R.string.stop)
            binding.natResult.text = getString(R.string.stun_attest_loading)
            testJob = lifecycleScope.launch {
                try {
                    DashboardDaemonClient.startStunTest(server, selectedTag).collect { progress ->
                        if (progress.error.isNotEmpty()) {
                            showError(progress.error)
                            return@collect
                        }
                        binding.natResult.text = formatStunProgress(progress)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    showError(e.readableMessage)
                } finally {
                    binding.stunTest.setText(R.string.start)
                }
            }
            return
        }

        // Fallback to local libcore STUN when VPN service is not connected
        binding.waitLayout.isVisible = true
        binding.stunTest.isEnabled = false
        runOnDefaultDispatcher {
            val result = try {
                val r = Libcore.stunTest(server)
                if (r!!.success) r.text else throw Exception(r.text)
            } catch (e: Exception) {
                onMainDispatcher {
                    binding.waitLayout.isVisible = false
                    binding.stunTest.isEnabled = true
                    showError(e.readableMessage)
                }
                return@runOnDefaultDispatcher
            }
            onMainDispatcher {
                binding.waitLayout.isVisible = false
                binding.stunTest.isEnabled = true
                binding.natResult.text = result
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

    companion object {
        internal fun formatStunProgress(p: STUNTestProgressPayload): String {
            val phaseLabel = when (p.phase) {
                0 -> "Binding (连接探测)"
                1 -> "NAT Mapping (映射行为探测)"
                2 -> "NAT Filtering (过滤行为探测)"
                3 -> "Done (完成)"
                else -> "Phase ${p.phase}"
            }
            val mappingLabel = when (p.natMapping) {
                2 -> "Endpoint-Independent (端点无关)"
                3 -> "Address-Dependent (地址相关)"
                4 -> "Address & Port Dependent (地址与端口相关)"
                else -> "Unknown"
            }
            val filteringLabel = when (p.natFiltering) {
                1 -> "Endpoint-Independent (端点无关)"
                2 -> "Address-Dependent (地址相关)"
                3 -> "Address & Port Dependent (地址与端口相关)"
                else -> "Unknown"
            }
            return buildString {
                appendLine("阶段: $phaseLabel")
                if (p.externalAddr.isNotEmpty()) appendLine("外网地址: ${p.externalAddr}")
                if (p.latencyMs > 0) appendLine("延迟: ${p.latencyMs} ms")
                if (p.natTypeSupported) {
                    appendLine("NAT 映射: $mappingLabel")
                    appendLine("NAT 过滤: $filteringLabel")
                } else if (p.isFinal) {
                    appendLine("NAT 类型: 服务器不支持 RFC 5780 检测")
                }
            }.trimEnd()
        }
    }
}
