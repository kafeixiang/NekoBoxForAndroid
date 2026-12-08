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
    private var currentPage = 0

    private fun statusFragment(): DashboardStatusFragment? =
        childFragmentManager.findFragmentByTag("f0") as? DashboardStatusFragment

    private fun connectionsFragment(): DashboardConnectionsFragment? =
        childFragmentManager.findFragmentByTag("f1") as? DashboardConnectionsFragment

    private fun proxySetFragment(): DashboardProxySetFragment? =
        childFragmentManager.findFragmentByTag("f2") as? DashboardProxySetFragment

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        toolbar.setTitle(R.string.menu_native_dashboard)
        toolbar.inflateMenu(R.menu.native_dashboard_menu)
        toolbar.setOnMenuItemClickListener(this)

        val tabTitles = intArrayOf(
            R.string.tab_status,
            R.string.tab_connections,
            R.string.tab_proxy_set,
        )

        val b = LayoutNativeDashboardBinding.bind(view)
        binding = b
        val palette = DashboardThemeColors.resolve(requireContext())
        b.root.setBackgroundColor(palette.canvasBg)
        b.dashboardPager.setBackgroundColor(palette.canvasBg)
        b.dashboardTab.setSelectedTabIndicatorColor(ColorUtils.setAlphaComponent(palette.onPrimary, 56))
        b.dashboardPager.adapter = DashboardAdapter()

        TabLayoutMediator(b.dashboardTab, b.dashboardPager) { tab, position ->
            tab.setText(tabTitles[position])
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
        val statusFrag = statusFragment()
        val connFrag = connectionsFragment()
        val proxyFrag = proxySetFragment()

        // If user navigated away from Status tab while editing, exit edit mode
        if (page != 0 && statusFrag?.isEditingMode == true) {
            statusFrag.toggleEditMode()
        }
        val isEditing = statusFrag?.isEditingMode == true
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
        val isPaused = connFrag?.isPaused == true
        menu.findItem(R.id.action_pause_resume)?.apply {
            isVisible = (page == 1)
            setIcon(if (isPaused) R.drawable.ic_baseline_play_arrow_24 else R.drawable.ic_baseline_pause_24)
            setTitle(if (isPaused) R.string.action_resume else R.string.action_pause)
        }
        menu.findItem(R.id.action_close_all)?.isVisible = (page == 1)
        menu.findItem(R.id.menu_sort_direction)?.isVisible = (page == 1)
        menu.findItem(R.id.menu_sort_mode)?.isVisible = (page == 1)
        menu.findItem(R.id.menu_filter_status)?.isVisible = (page == 1)

        // ProxySet Tab
        menu.findItem(R.id.action_test_all_groups)?.isVisible = (page == 2)
        menu.findItem(R.id.menu_proxy_set_order)?.isVisible = (page == 2)

        // Check states for submenus
        if (page == 1 && connFrag != null) {
            menu.findItem(if (connFrag.isDescending) R.id.action_sort_descending else R.id.action_sort_ascending)?.isChecked = true
            val sortId = when (connFrag.sortMode) {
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
            menu.findItem(R.id.action_filter_active)?.isChecked = connFrag.showActive
            menu.findItem(R.id.action_filter_closed)?.isChecked = connFrag.showClosed
        } else if (page == 2 && proxyFrag != null) {
            val orderId = when (proxyFrag.proxySetOrder) {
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
        val statusFrag = statusFragment()
        val connFrag = connectionsFragment()
        val proxyFrag = proxySetFragment()
        when (item.itemId) {
            // Status Tab Actions
            R.id.action_edit_dashboard -> {
                val isEditing = statusFrag?.toggleEditMode() ?: return true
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
                statusFrag?.resetDashboardWidgets()
                Snackbar.make(binding?.root ?: return true, "已重置布局", Snackbar.LENGTH_SHORT).show()
            }

            // Connections Tab Actions
            R.id.action_pause_resume -> {
                val paused = connFrag?.togglePause() ?: return true
                item.setIcon(if (paused) R.drawable.ic_baseline_play_arrow_24 else R.drawable.ic_baseline_pause_24)
                item.setTitle(if (paused) R.string.action_resume else R.string.action_pause)
                Snackbar.make(binding?.root ?: return true, if (paused) "已暂停实时刷新" else "已恢复实时刷新", Snackbar.LENGTH_SHORT).show()
            }
            R.id.action_close_all -> {
                connFrag?.closeAllConnections()
            }
            R.id.action_sort_ascending -> {
                item.isChecked = true
                connFrag?.isDescending = false
            }
            R.id.action_sort_descending -> {
                item.isChecked = true
                connFrag?.isDescending = true
            }
            R.id.action_sort_time -> {
                item.isChecked = true
                connFrag?.sortMode = 0
            }
            R.id.action_sort_inbound -> {
                item.isChecked = true
                connFrag?.sortMode = 1
            }
            R.id.action_sort_upload -> {
                item.isChecked = true
                connFrag?.sortMode = 2
            }
            R.id.action_sort_download -> {
                item.isChecked = true
                connFrag?.sortMode = 3
            }
            R.id.action_sort_upload_speed -> {
                item.isChecked = true
                connFrag?.sortMode = 4
            }
            R.id.action_sort_download_speed -> {
                item.isChecked = true
                connFrag?.sortMode = 5
            }
            R.id.action_sort_source -> {
                item.isChecked = true
                connFrag?.sortMode = 6
            }
            R.id.action_sort_destination -> {
                item.isChecked = true
                connFrag?.sortMode = 7
            }
            R.id.action_sort_rule -> {
                item.isChecked = true
                connFrag?.sortMode = 8
            }
            R.id.action_filter_active -> {
                item.isChecked = !item.isChecked
                connFrag?.showActive = item.isChecked
            }
            R.id.action_filter_closed -> {
                item.isChecked = !item.isChecked
                connFrag?.showClosed = item.isChecked
            }

            // ProxySet Tab Actions
            R.id.action_test_all_groups -> {
                proxyFrag?.testAllGroups()
            }
            R.id.action_proxy_order_origin -> {
                item.isChecked = true
                proxyFrag?.proxySetOrder = 0
            }
            R.id.action_proxy_order_name -> {
                item.isChecked = true
                proxyFrag?.proxySetOrder = 1
            }
            R.id.action_proxy_order_delay -> {
                item.isChecked = true
                proxyFrag?.proxySetOrder = 2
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

    inner class DashboardAdapter : FragmentStateAdapter(this) {
        override fun getItemCount() = 3
        override fun createFragment(position: Int): Fragment = when (position) {
            0 -> DashboardStatusFragment()
            1 -> DashboardConnectionsFragment()
            else -> DashboardProxySetFragment()
        }
    }
}
