package io.nekohasekai.sagernet.ui

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import androidx.appcompat.widget.Toolbar
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.databinding.LayoutNativeDashboardBinding
import io.nekohasekai.sagernet.utils.DashboardThemeColors

class NativeDashboardFragment : ToolbarFragment(R.layout.layout_native_dashboard),
    Toolbar.OnMenuItemClickListener {

    private var binding: LayoutNativeDashboardBinding? = null
    private val statusFragment = DashboardStatusFragment()
    private val connectionsFragment = DashboardConnectionsFragment()
    private val proxySetFragment = DashboardProxySetFragment()
    private var currentPage = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        toolbar.setTitle(R.string.menu_native_dashboard)
        toolbar.inflateMenu(R.menu.native_dashboard_menu)
        toolbar.setOnMenuItemClickListener(this)

        val pages = listOf<NamedFragment>(
            statusFragment,
            connectionsFragment,
            proxySetFragment,
        )

        val b = LayoutNativeDashboardBinding.bind(view)
        binding = b
        val palette = DashboardThemeColors.resolve(requireContext())
        b.root.setBackgroundColor(palette.canvasBg)
        b.dashboardPager.setBackgroundColor(palette.canvasBg)
        b.dashboardTab.setSelectedTabIndicatorColor(ColorUtils.setAlphaComponent(palette.onPrimary, 56))
        b.dashboardPager.adapter = DashboardAdapter(pages)

        TabLayoutMediator(b.dashboardTab, b.dashboardPager) { tab, position ->
            tab.text = pages[position].name()
            tab.view.setOnLongClickListener { true }
        }.attach()

        b.dashboardPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                currentPage = position
                updateMenuVisibility(position)
            }
        })

        updateMenuVisibility(0)
    }

    private fun updateMenuVisibility(page: Int) {
        val menu = toolbar.menu

        // If user navigated away from Status tab while editing, exit edit mode
        if (page != 0 && statusFragment.isEditingMode) {
            statusFragment.toggleEditMode()
        }
        val isEditing = statusFragment.isEditingMode
        if (page == 0 && isEditing) {
            toolbar.setTitle(R.string.dashboard_edit_widgets)
        } else {
            toolbar.setTitle(R.string.menu_native_dashboard)
        }

        // Status Tab only items
        menu.findItem(R.id.action_edit_dashboard)?.apply {
            isVisible = (page == 0)
            setIcon(if (isEditing) R.drawable.ic_baseline_check_24 else R.drawable.ic_baseline_edit_24)
            setTitle(if (isEditing) R.string.dashboard_done_editing else R.string.dashboard_edit_widgets)
        }
        menu.findItem(R.id.action_reset_widgets)?.isVisible = (page == 0 && isEditing)
        menu.findItem(R.id.action_switch_to_yacd)?.isVisible = (page == 0)
        menu.findItem(R.id.close)?.isVisible = (page == 0)

        // Connections Tab
        menu.findItem(R.id.action_pause_resume)?.apply {
            isVisible = (page == 1)
            setIcon(if (connectionsFragment.isPaused) R.drawable.ic_baseline_play_arrow_24 else R.drawable.ic_baseline_pause_24)
            setTitle(if (connectionsFragment.isPaused) R.string.action_resume else R.string.action_pause)
        }
        menu.findItem(R.id.action_close_all)?.isVisible = (page == 1)
        menu.findItem(R.id.menu_sort_direction)?.isVisible = (page == 1)
        menu.findItem(R.id.menu_sort_mode)?.isVisible = (page == 1)
        menu.findItem(R.id.menu_filter_status)?.isVisible = (page == 1)

        // ProxySet Tab
        menu.findItem(R.id.action_test_all_groups)?.isVisible = (page == 2)
        menu.findItem(R.id.menu_proxy_set_order)?.isVisible = (page == 2)

        // Check states for submenus
        if (page == 1) {
            menu.findItem(if (connectionsFragment.isDescending) R.id.action_sort_descending else R.id.action_sort_ascending)?.isChecked = true
            val sortId = when (connectionsFragment.sortMode) {
                1 -> R.id.action_sort_inbound
                2 -> R.id.action_sort_upload
                3 -> R.id.action_sort_download
                4 -> R.id.action_sort_upload_speed
                5 -> R.id.action_sort_download_speed
                6 -> R.id.action_sort_source
                7 -> R.id.action_sort_destination
                8 -> R.id.action_sort_rule
                else -> R.id.action_sort_time
            }
            menu.findItem(sortId)?.isChecked = true
            menu.findItem(R.id.action_filter_active)?.isChecked = connectionsFragment.showActive
            menu.findItem(R.id.action_filter_closed)?.isChecked = connectionsFragment.showClosed
        } else if (page == 2) {
            val orderId = when (proxySetFragment.proxySetOrder) {
                1 -> R.id.action_proxy_order_name
                2 -> R.id.action_proxy_order_delay
                else -> R.id.action_proxy_order_origin
            }
            menu.findItem(orderId)?.isChecked = true
        }
    }

    override fun onResume() {
        super.onResume()
        DashboardDaemonClient.startPolling(viewLifecycleOwner.lifecycleScope)
    }

    override fun onPause() {
        super.onPause()
        DashboardDaemonClient.stopPolling()
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        when (item.itemId) {
            // Status Tab Actions
            R.id.action_edit_dashboard -> {
                val isEditing = statusFragment.toggleEditMode()
                if (isEditing) {
                    item.setIcon(R.drawable.ic_baseline_check_24)
                    item.setTitle(R.string.dashboard_done_editing)
                    toolbar.setTitle(R.string.dashboard_edit_widgets)
                } else {
                    item.setIcon(R.drawable.ic_baseline_edit_24)
                    item.setTitle(R.string.dashboard_edit_widgets)
                    toolbar.setTitle(R.string.menu_native_dashboard)
                }
                toolbar.menu.findItem(R.id.action_reset_widgets)?.isVisible = isEditing
            }
            R.id.action_reset_widgets -> {
                statusFragment.resetDashboardWidgets()
                Snackbar.make(binding?.root ?: return true, "已重置布局", Snackbar.LENGTH_SHORT).show()
            }

            // Connections Tab Actions
            R.id.action_pause_resume -> {
                val paused = connectionsFragment.togglePause()
                item.setIcon(if (paused) R.drawable.ic_baseline_play_arrow_24 else R.drawable.ic_baseline_pause_24)
                item.setTitle(if (paused) R.string.action_resume else R.string.action_pause)
                Snackbar.make(binding?.root ?: return true, if (paused) "已暂停实时刷新" else "已恢复实时刷新", Snackbar.LENGTH_SHORT).show()
            }
            R.id.action_close_all -> {
                connectionsFragment.closeAllConnections()
            }
            R.id.action_sort_ascending -> {
                item.isChecked = true
                connectionsFragment.isDescending = false
            }
            R.id.action_sort_descending -> {
                item.isChecked = true
                connectionsFragment.isDescending = true
            }
            R.id.action_sort_time -> {
                item.isChecked = true
                connectionsFragment.sortMode = 0
            }
            R.id.action_sort_inbound -> {
                item.isChecked = true
                connectionsFragment.sortMode = 1
            }
            R.id.action_sort_upload -> {
                item.isChecked = true
                connectionsFragment.sortMode = 2
            }
            R.id.action_sort_download -> {
                item.isChecked = true
                connectionsFragment.sortMode = 3
            }
            R.id.action_sort_upload_speed -> {
                item.isChecked = true
                connectionsFragment.sortMode = 4
            }
            R.id.action_sort_download_speed -> {
                item.isChecked = true
                connectionsFragment.sortMode = 5
            }
            R.id.action_sort_source -> {
                item.isChecked = true
                connectionsFragment.sortMode = 6
            }
            R.id.action_sort_destination -> {
                item.isChecked = true
                connectionsFragment.sortMode = 7
            }
            R.id.action_sort_rule -> {
                item.isChecked = true
                connectionsFragment.sortMode = 8
            }
            R.id.action_filter_active -> {
                item.isChecked = !item.isChecked
                connectionsFragment.showActive = item.isChecked
            }
            R.id.action_filter_closed -> {
                item.isChecked = !item.isChecked
                connectionsFragment.showClosed = item.isChecked
            }

            // ProxySet Tab Actions
            R.id.action_test_all_groups -> {
                proxySetFragment.testAllGroups()
            }
            R.id.action_proxy_order_origin -> {
                item.isChecked = true
                proxySetFragment.proxySetOrder = 0
            }
            R.id.action_proxy_order_name -> {
                item.isChecked = true
                proxySetFragment.proxySetOrder = 1
            }
            R.id.action_proxy_order_delay -> {
                item.isChecked = true
                proxySetFragment.proxySetOrder = 2
            }

            // Common Actions
            R.id.action_switch_to_yacd -> {
                (activity as? MainActivity)?.displayFragment(
                    WebviewFragment()
                )
            }
            R.id.close -> {
                (activity as? MainActivity)?.displayFragmentWithId(R.id.nav_configuration)
            }
        }
        return true
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    inner class DashboardAdapter(val fragments: List<Fragment>) : FragmentStateAdapter(this) {
        override fun getItemCount() = fragments.size
        override fun createFragment(position: Int) = fragments[position]
    }
}
