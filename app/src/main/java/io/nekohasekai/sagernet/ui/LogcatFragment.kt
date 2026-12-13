package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
import android.text.style.ForegroundColorSpan
import android.view.MenuItem
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.appcompat.widget.Toolbar
import androidx.core.view.ViewCompat
import androidx.core.view.doOnLayout
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DaemonLogEntry
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.LayoutLogcatBinding
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import io.nekohasekai.sagernet.ktx.snackbar
import io.nekohasekai.sagernet.widget.ListListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import libcore.Libcore
import moe.matsuri.nb4a.utils.SendLog

class LogcatFragment : ToolbarFragment(R.layout.layout_logcat),
    Toolbar.OnMenuItemClickListener {

    private var _binding: LayoutLogcatBinding? = null
    private val binding get() = _binding!!

    private val entries = ArrayDeque<DaemonLogEntry>()
    private var maxEntries = 1000
    private var isPaused = false
    private var searchQuery = ""
    // Level filter max ordinal (0=PANIC,1=FATAL,2=ERROR,3=WARN,4=INFO,5=DEBUG,6=TRACE); 6 = All
    private var maxLevelFilter = 6
    private var streamJob: Job? = null
    private var isStreamingDaemon = false

    @SuppressLint("RestrictedApi", "WrongConstant")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        toolbar.setTitle(R.string.menu_log)

        toolbar.inflateMenu(R.menu.logcat_menu)
        toolbar.setOnMenuItemClickListener(this)

        _binding = LayoutLogcatBinding.bind(view)

        if (Build.VERSION.SDK_INT >= 23) {
            binding.textview.breakStrategy = 0 // simple
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root, ListListener)

        val levelLabels = listOf("全部", "Error+", "Warn+", "Info+", "Debug+", "Trace")
        val levelMaxValues = intArrayOf(6, 2, 3, 4, 5, 6)
        binding.spLogLevel.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            levelLabels,
        )
        binding.spLogLevel.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                maxLevelFilter = levelMaxValues.getOrElse(position) { 6 }
                renderEntries(autoScroll = false)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        binding.etLogSearch.doAfterTextChanged { text ->
            searchQuery = text?.toString().orEmpty().trim().lowercase()
            renderEntries(autoScroll = false)
        }

        loadStaticSnapshot()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                startLiveLogLoop()
            }
        }
    }

    private suspend fun startLiveLogLoop() {
        while (viewLifecycleOwner.lifecycleScope.isActive) {
            if (!DataStore.serviceState.connected || DataStore.effectiveDashboardPort() <= 0) {
                isStreamingDaemon = false
                delay(1500)
                continue
            }
            try {
                isStreamingDaemon = true
                DashboardDaemonClient.subscribeLog().collect { batch ->
                    if (isPaused) return@collect
                    if (batch.reset) {
                        entries.clear()
                    }
                    for (entry in batch.messages) {
                        entries.addLast(entry)
                        while (entries.size > maxEntries) {
                            entries.removeFirst()
                        }
                    }
                    renderEntries(autoScroll = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                isStreamingDaemon = false
                delay(2000)
            }
        }
    }

    private fun loadStaticSnapshot() {
        val raw = String(SendLog.getNekoLog(50 * 1024))
        entries.clear()
        for (line in raw.lines()) {
            val clean = ANSI_REGEX.replace(line, "")
            if (clean.isBlank()) continue
            entries.addLast(DaemonLogEntry(level = inferLevel(clean), message = clean))
            while (entries.size > maxEntries) entries.removeFirst()
        }
        renderEntries(autoScroll = true)
    }

    private fun inferLevel(line: String): Int = inferLogLevel(line)

    private fun colorForLevel(level: Int): Int = when (level) {
        0, 1, 2 -> Color.parseColor("#EF5350") // Panic / Fatal / Error -> Red
        3 -> Color.parseColor("#FFB300")       // Warn -> Amber
        4 -> Color.parseColor("#66BB6A")       // Info -> Green
        5 -> Color.parseColor("#90A4AE")       // Debug -> BlueGrey
        else -> Color.GRAY                     // Trace
    }

    private fun renderEntries(autoScroll: Boolean) {
        val b = _binding ?: return
        val ssb = SpannableStringBuilder()
        for (entry in entries) {
            if (entry.level > maxLevelFilter) continue
            val cleanMsg = ANSI_REGEX.replace(entry.message, "")
            if (searchQuery.isNotEmpty() && !cleanMsg.lowercase().contains(searchQuery)) continue
            val start = ssb.length
            ssb.append(cleanMsg)
            ssb.append('\n')
            ssb.setSpan(
                ForegroundColorSpan(colorForLevel(entry.level)),
                start,
                start + cleanMsg.length,
                SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
        b.textview.text = ssb
        b.textview.clearFocus()
        if (autoScroll && !isPaused) {
            b.textview.doOnLayout {
                _binding?.let { cur ->
                    cur.scroolview.scrollTo(0, cur.textview.height)
                }
            }
        }
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_pause_logcat -> {
                isPaused = !isPaused
                item.setIcon(if (isPaused) R.drawable.ic_baseline_play_arrow_24 else R.drawable.ic_baseline_pause_24)
                item.setTitle(if (isPaused) R.string.action_resume else R.string.action_pause)
                snackbar(if (isPaused) "已暂停实时日志" else "已恢复实时日志").show()
                if (!isPaused) renderEntries(autoScroll = true)
            }

            R.id.action_copy_logcat -> {
                val text = _binding?.textview?.text?.toString().orEmpty()
                if (text.isNotEmpty()) {
                    val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("NekoBox Log", text))
                    snackbar(getString(R.string.copied_to_clipboard)).show()
                }
            }

            R.id.action_clear_logcat -> {
                viewLifecycleOwner.lifecycleScope.launch {
                    if (DataStore.serviceState.connected && DataStore.effectiveDashboardPort() > 0) {
                        DashboardDaemonClient.clearDaemonLogs()
                    }
                    runOnDefaultDispatcher {
                        try {
                            Libcore.nekoLogClear()
                            Runtime.getRuntime().exec("/system/bin/logcat -c")
                        } catch (e: Exception) {
                            onMainDispatcher { snackbar(e.readableMessage).show() }
                            return@runOnDefaultDispatcher
                        }
                        onMainDispatcher {
                            entries.clear()
                            _binding?.textview?.text = ""
                        }
                    }
                }
            }

            R.id.action_send_logcat -> {
                val context = requireContext()
                runOnDefaultDispatcher {
                    SendLog.sendLog(context, "NB4A")
                }
            }

            R.id.action_refresh -> {
                if (!isStreamingDaemon) {
                    loadStaticSnapshot()
                } else {
                    renderEntries(autoScroll = true)
                }
            }
        }
        return true
    }

    override fun onDestroyView() {
        streamJob?.cancel()
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private val ANSI_REGEX = Regex("\u001B\\[[;\\d]*m")

        internal fun inferLogLevel(rawLine: String): Int {
            val line = ANSI_REGEX.replace(rawLine, "")
            return when {
                line.contains("FATAL[") || line.contains(" [Fatal]") || line.contains("PANIC[") -> 1
                line.contains("ERROR[") || line.contains(" [Error]") -> 2
                line.contains("WARN[") || line.contains(" [Warning]") -> 3
                line.contains("INFO[") || line.contains(" [Info]") -> 4
                line.contains("DEBUG[") || line.contains(" [Debug]") -> 5
                line.contains("TRACE[") || line.contains(" [Trace]") -> 6
                else -> 4
            }
        }
    }
}
