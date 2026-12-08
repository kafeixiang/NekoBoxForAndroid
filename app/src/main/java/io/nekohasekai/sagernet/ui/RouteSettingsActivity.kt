package io.nekohasekai.sagernet.ui

import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.result.component1
import androidx.activity.result.component2
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.LayoutRes
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.preference.EditTextPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceDataStore
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import com.github.shadowsocks.plugin.Empty
import com.github.shadowsocks.plugin.fragment.AlertDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProfileManager
import io.nekohasekai.sagernet.database.RuleEntity
import io.nekohasekai.sagernet.database.SagerDatabase
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.database.preference.OnPreferenceDataStoreChangeListener
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import io.nekohasekai.sagernet.utils.PackageCache
import io.nekohasekai.sagernet.widget.AppListPreference
import io.nekohasekai.sagernet.widget.ListListener
import io.nekohasekai.sagernet.widget.OutboundPreference
import kotlinx.parcelize.Parcelize
import moe.matsuri.nb4a.ui.EditConfigPreference
import moe.matsuri.nb4a.ui.SimpleMenuPreference

@Suppress("UNCHECKED_CAST")
class RouteSettingsActivity(
    @LayoutRes resId: Int = R.layout.layout_settings_activity,
) : ThemedActivity(resId),
    OnPreferenceDataStoreChangeListener {

    fun init(packageName: String?) {
        RuleEntity().apply {
            if (!packageName.isNullOrBlank()) {
                packages = setOf(packageName)
                name = app.getString(R.string.route_for, PackageCache.loadLabel(packageName))
            }
        }.init()
    }

    fun RuleEntity.init() {
        DataStore.routeName = name
        DataStore.serverConfig = config
        DataStore.routeDomain = domains
        DataStore.routeIP = ip
        DataStore.routePort = port
        DataStore.routeSourcePort = sourcePort
        DataStore.routeNetwork = network
        DataStore.routeSource = source
        DataStore.routeProtocol = protocol
        DataStore.routeRuleSet = ruleset
        DataStore.routeInvert = invert
        DataStore.routeNetworkType = networkType
        DataStore.routeWifiSSID = wifiSsid
        DataStore.routeWifiBSSID = wifiBssid
        DataStore.routeAction = effectiveAction()
        DataStore.routeRejectMethod = rejectMethod
        DataStore.routeClient = client
        DataStore.routeNetworkIsExpensive = networkIsExpensive
        DataStore.routeClashMode = clashMode
        DataStore.routeOverrideAddress = overrideAddress
        DataStore.routeOverridePort = overridePort
        DataStore.routeTlsFragment = tlsFragment
        DataStore.routeTlsFragmentFallbackDelay = tlsFragmentFallbackDelay
        DataStore.routeTlsRecordFragment = tlsRecordFragment
        DataStore.routeSniffTimeout = sniffTimeout
        DataStore.routeSniffers = sniffers
        DataStore.routeResolveStrategy = resolveStrategy
        DataStore.routeResolveDisableCache = resolveDisableCache
        DataStore.routeResolveRewriteTTL = if (resolveRewriteTTL >= 0) resolveRewriteTTL.toString() else ""
        DataStore.routeResolveClientSubnet = resolveClientSubnet
        DataStore.routeOutboundRule = outbound
        DataStore.routeOutbound = when (outbound) {
            0L -> 0
            -1L -> 1
            -2L -> 2
            else -> OutboundPreference.VALUE_SELECT_PROFILE.toInt()
        }
        DataStore.routePackages = packages.joinToString("\n")
    }

    fun RuleEntity.serialize() {
        name = DataStore.routeName
        config = DataStore.serverConfig
        domains = DataStore.routeDomain
        ip = DataStore.routeIP
        port = DataStore.routePort
        sourcePort = DataStore.routeSourcePort
        network = DataStore.routeNetwork
        source = DataStore.routeSource
        protocol = DataStore.routeProtocol
        ruleset = DataStore.routeRuleSet
        invert = DataStore.routeInvert
        networkType = DataStore.routeNetworkType
        wifiSsid = DataStore.routeWifiSSID
        wifiBssid = DataStore.routeWifiBSSID
        action = DataStore.routeAction.ifBlank { RuleEntity.ACTION_ROUTE }
        rejectMethod = DataStore.routeRejectMethod
        client = DataStore.routeClient
        networkIsExpensive = DataStore.routeNetworkIsExpensive
        clashMode = DataStore.routeClashMode
        overrideAddress = DataStore.routeOverrideAddress
        overridePort = DataStore.routeOverridePort
        tlsFragment = DataStore.routeTlsFragment
        tlsFragmentFallbackDelay = DataStore.routeTlsFragmentFallbackDelay
        tlsRecordFragment = DataStore.routeTlsRecordFragment
        sniffTimeout = DataStore.routeSniffTimeout
        sniffers = DataStore.routeSniffers
        resolveStrategy = DataStore.routeResolveStrategy
        resolveDisableCache = DataStore.routeResolveDisableCache
        resolveRewriteTTL = DataStore.routeResolveRewriteTTL.trim().toIntOrNull()?.takeIf { it >= 0 } ?: -1
        resolveClientSubnet = DataStore.routeResolveClientSubnet
        outbound = when (DataStore.routeOutbound) {
            0 -> 0L
            1 -> -1L
            2 -> -2L
            else -> DataStore.routeOutboundRule
        }
        packages = DataStore.routePackages.split("\n").filter { it.isNotBlank() }.toSet()

        if (DataStore.editingId == 0L) {
            enabled = true
        }
    }

    private lateinit var editConfigPreference: EditConfigPreference

    fun needSave(): Boolean {
        return DataStore.dirty
    }

    fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.route_preferences)

        editConfigPreference = findPreference(Key.SERVER_CONFIG)!!
    }

    override fun onResume() {
        super.onResume()

        if (::editConfigPreference.isInitialized) {
            editConfigPreference.notifyChanged()
        }
    }

    val selectProfileForAdd = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { (resultCode, data) ->
        if (resultCode == Activity.RESULT_OK) runOnDefaultDispatcher {
            val profile = ProfileManager.getProfile(
                data!!.getLongExtra(
                    ProfileSelectActivity.EXTRA_PROFILE_ID, 0
                )
            ) ?: return@runOnDefaultDispatcher
            DataStore.routeOutboundRule = profile.id
            onMainDispatcher {
                outbound.value = OutboundPreference.VALUE_SELECT_PROFILE
                updateActionVisibility(outboundValue = OutboundPreference.VALUE_SELECT_PROFILE)
            }
        }
    }

    val selectAppList = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { (_, _) ->
        apps.postUpdate()
    }

    lateinit var routeActionPref: SimpleMenuPreference
    lateinit var outbound: OutboundPreference
    lateinit var apps: AppListPreference

    lateinit var rejectMethodPref: SimpleMenuPreference

    lateinit var overrideAddressPref: EditTextPreference
    lateinit var overridePortPref: EditTextPreference
    lateinit var tlsFragmentPref: SwitchPreference
    lateinit var tlsFragmentFallbackDelayPref: EditTextPreference
    lateinit var tlsRecordFragmentPref: SwitchPreference

    lateinit var sniffersPref: MultiSelectListPreference
    lateinit var sniffTimeoutPref: EditTextPreference

    lateinit var resolveStrategyPref: SimpleMenuPreference
    lateinit var resolveDisableCachePref: SwitchPreference
    lateinit var resolveRewriteTTLPref: EditTextPreference
    lateinit var resolveClientSubnetPref: EditTextPreference

    lateinit var networkTypePref: SimpleMenuPreference
    lateinit var wifiSsidPref: EditTextPreference
    lateinit var wifiBssidPref: EditTextPreference

    private fun updateActionVisibility(
        action: String = routeActionPref.value ?: RuleEntity.ACTION_ROUTE,
        outboundValue: String = outbound.value ?: "0",
        tlsFragmentEnabled: Boolean = tlsFragmentPref.isChecked,
    ) {
        val effectiveAction = action.ifBlank { RuleEntity.ACTION_ROUTE }
        val isRoute = effectiveAction == RuleEntity.ACTION_ROUTE
        val isRouteBlock = isRoute && outboundValue == "2"
        val isReject = effectiveAction == RuleEntity.ACTION_REJECT
        val isRouteOptions = effectiveAction == RuleEntity.ACTION_ROUTE_OPTIONS
        val isSniff = effectiveAction == RuleEntity.ACTION_SNIFF
        val isResolve = effectiveAction == RuleEntity.ACTION_RESOLVE

        outbound.isVisible = isRoute
        rejectMethodPref.isVisible = isReject || isRouteBlock

        overrideAddressPref.isVisible = isRouteOptions
        overridePortPref.isVisible = isRouteOptions
        tlsFragmentPref.isVisible = isRouteOptions
        tlsFragmentFallbackDelayPref.isVisible = isRouteOptions && tlsFragmentEnabled
        tlsRecordFragmentPref.isVisible = isRouteOptions

        sniffersPref.isVisible = isSniff
        sniffTimeoutPref.isVisible = isSniff

        resolveStrategyPref.isVisible = isResolve
        resolveDisableCachePref.isVisible = isResolve
        resolveRewriteTTLPref.isVisible = isResolve
        resolveClientSubnetPref.isVisible = isResolve
    }

    private fun updateWifiVisibility(
        networkType: String = networkTypePref.value ?: "",
    ) {
        val showWifi = networkType == "wifi" ||
            !wifiSsidPref.text.isNullOrBlank() ||
            !wifiBssidPref.text.isNullOrBlank()
        wifiSsidPref.isVisible = showWifi
        wifiBssidPref.isVisible = showWifi
    }

    fun PreferenceFragmentCompat.viewCreated(view: View, savedInstanceState: Bundle?) {
        routeActionPref = findPreference(Key.ROUTE_ACTION)!!
        outbound = findPreference(Key.ROUTE_OUTBOUND)!!
        apps = findPreference(Key.ROUTE_PACKAGES)!!

        rejectMethodPref = findPreference(Key.ROUTE_REJECT_METHOD)!!

        overrideAddressPref = findPreference(Key.ROUTE_OVERRIDE_ADDRESS)!!
        overridePortPref = findPreference(Key.ROUTE_OVERRIDE_PORT)!!
        tlsFragmentPref = findPreference(Key.ROUTE_TLS_FRAGMENT)!!
        tlsFragmentFallbackDelayPref = findPreference(Key.ROUTE_TLS_FRAGMENT_FALLBACK_DELAY)!!
        tlsRecordFragmentPref = findPreference(Key.ROUTE_TLS_RECORD_FRAGMENT)!!

        sniffersPref = findPreference(Key.ROUTE_SNIFFERS)!!
        sniffTimeoutPref = findPreference(Key.ROUTE_SNIFF_TIMEOUT)!!

        resolveStrategyPref = findPreference(Key.ROUTE_RESOLVE_STRATEGY)!!
        resolveDisableCachePref = findPreference(Key.ROUTE_RESOLVE_DISABLE_CACHE)!!
        resolveRewriteTTLPref = findPreference(Key.ROUTE_RESOLVE_REWRITE_TTL)!!
        resolveClientSubnetPref = findPreference(Key.ROUTE_RESOLVE_CLIENT_SUBNET)!!

        networkTypePref = findPreference(Key.ROUTE_NETWORK_TYPE)!!
        wifiSsidPref = findPreference(Key.ROUTE_WIFI_SSID)!!
        wifiBssidPref = findPreference(Key.ROUTE_WIFI_BSSID)!!

        overridePortPref.setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        resolveRewriteTTLPref.setOnBindEditTextListener(EditTextPreferenceModifiers.Number)

        sniffersPref.summaryProvider = Preference.SummaryProvider<MultiSelectListPreference> { pref ->
            val selected = pref.values
            if (selected.isNullOrEmpty()) {
                pref.context.getString(R.string.route_sniffers_all_summary)
            } else {
                selected.sorted().joinToString(", ")
            }
        }

        routeActionPref.setOnPreferenceChangeListener { _, newValue ->
            updateActionVisibility(action = newValue.toString())
            true
        }

        outbound.setOnPreferenceChangeListener { _, newValue ->
            val valueStr = newValue.toString()
            if (valueStr == OutboundPreference.VALUE_SELECT_PROFILE) {
                selectProfileForAdd.launch(
                    Intent(
                        this@RouteSettingsActivity, ProfileSelectActivity::class.java
                    ).apply {
                        ProfileManager.getProfile(DataStore.routeOutboundRule)?.let {
                            putExtra(ProfileSelectActivity.EXTRA_SELECTED, it)
                        }
                    }
                )
                false
            } else {
                updateActionVisibility(outboundValue = valueStr)
                true
            }
        }

        tlsFragmentPref.setOnPreferenceChangeListener { _, newValue ->
            val enabled = newValue as Boolean
            if (enabled && tlsRecordFragmentPref.isChecked) {
                tlsRecordFragmentPref.isChecked = false
            }
            updateActionVisibility(tlsFragmentEnabled = enabled)
            true
        }

        tlsRecordFragmentPref.setOnPreferenceChangeListener { _, newValue ->
            val enabled = newValue as Boolean
            if (enabled && tlsFragmentPref.isChecked) {
                tlsFragmentPref.isChecked = false
                updateActionVisibility(tlsFragmentEnabled = false)
            }
            true
        }

        networkTypePref.setOnPreferenceChangeListener { _, newValue ->
            updateWifiVisibility(networkType = newValue.toString())
            true
        }

        apps.setOnPreferenceClickListener {
            selectAppList.launch(
                Intent(
                    this@RouteSettingsActivity, AppListActivity::class.java
                )
            )
            true
        }

        updateActionVisibility()
        updateWifiVisibility()
    }

    fun displayPreferenceDialog(preference: Preference): Boolean {
        return false
    }

    class UnsavedChangesDialogFragment : AlertDialogFragment<Empty, Empty>() {
        override fun AlertDialog.Builder.prepare(listener: DialogInterface.OnClickListener) {
            setTitle(R.string.unsaved_changes_prompt)
            setPositiveButton(R.string.yes) { _, _ ->
                runOnDefaultDispatcher {
                    (requireActivity() as RouteSettingsActivity).saveAndExit()
                }
            }
            setNegativeButton(R.string.no) { _, _ ->
                requireActivity().finish()
            }
            setNeutralButton(android.R.string.cancel, null)
        }
    }

    @Parcelize
    data class ProfileIdArg(val ruleId: Long) : Parcelable
    class DeleteConfirmationDialogFragment : AlertDialogFragment<ProfileIdArg, Empty>() {
        override fun AlertDialog.Builder.prepare(listener: DialogInterface.OnClickListener) {
            setTitle(R.string.delete_route_prompt)
            setPositiveButton(R.string.yes) { _, _ ->
                runOnDefaultDispatcher {
                    ProfileManager.deleteRule(arg.ruleId)
                }
                requireActivity().finish()
            }
            setNegativeButton(R.string.no, null)
        }
    }

    companion object {
        const val EXTRA_ROUTE_ID = "id"
        const val EXTRA_PACKAGE_NAME = "pkg"
        const val EXTRA_RULE_DRAFT = "ruleDraft"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply {
            setTitle(R.string.cag_route)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_navigation_close)
        }

        if (savedInstanceState == null) {
            val editingId = intent.getLongExtra(EXTRA_ROUTE_ID, 0L)
            @Suppress("DEPRECATION")
            val draftRule = intent.getParcelableExtra<RuleEntity>(EXTRA_RULE_DRAFT)
            DataStore.editingId = editingId
            runOnDefaultDispatcher {
                if (editingId == 0L) {
                    if (draftRule != null) {
                        draftRule.init()
                    } else {
                        init(intent.getStringExtra(EXTRA_PACKAGE_NAME))
                    }
                } else {
                    val ruleEntity = SagerDatabase.rulesDao.getById(editingId)
                    if (ruleEntity == null) {
                        onMainDispatcher {
                            finish()
                        }
                        return@runOnDefaultDispatcher
                    }
                    ruleEntity.init()
                }

                onMainDispatcher {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.settings, MyPreferenceFragmentCompat())
                        .commit()

                    val hasDraftCondition = draftRule != null && (
                        draftRule.domains.isNotBlank() ||
                            draftRule.ip.isNotBlank() ||
                            draftRule.port.isNotBlank() ||
                            draftRule.source.isNotBlank() ||
                            draftRule.sourcePort.isNotBlank() ||
                            draftRule.network.isNotBlank() ||
                            draftRule.protocol.isNotBlank() ||
                            draftRule.packages.isNotEmpty() ||
                            draftRule.clashMode.isNotBlank()
                        )
                    DataStore.dirty = hasDraftCondition
                    DataStore.profileCacheStore.registerChangeListener(this@RouteSettingsActivity)
                }
            }


        }

    }

    suspend fun saveAndExit() {

        if (!needSave()) {
            onMainDispatcher {
                MaterialAlertDialogBuilder(this@RouteSettingsActivity).setTitle(R.string.empty_route)
                    .setMessage(R.string.empty_route_notice)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            return
        }

        val editingId = DataStore.editingId
        val preview = RuleEntity().apply { serialize() }
        if (preview.effectiveAction() == RuleEntity.ACTION_ROUTE_OPTIONS && !preview.hasRouteOptions()) {
            onMainDispatcher {
                MaterialAlertDialogBuilder(this@RouteSettingsActivity).setTitle(R.string.empty_route)
                    .setMessage(R.string.route_options_empty_notice)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            return
        }
        if (editingId == 0L) {
            if (intent.hasExtra(EXTRA_PACKAGE_NAME)) {
                setResult(RESULT_OK, Intent())
            }

            ProfileManager.createRule(preview)
        } else {
            val entity = SagerDatabase.rulesDao.getById(DataStore.editingId)
            if (entity == null) {
                finish()
                return
            }
            ProfileManager.updateRule(entity.apply { serialize() })
        }
        finish()

    }

    val child by lazy { supportFragmentManager.findFragmentById(R.id.settings) as MyPreferenceFragmentCompat }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.profile_config_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem) = child.onOptionsItemSelected(item)

    override fun onBackPressed() {
        if (needSave()) {
            UnsavedChangesDialogFragment().apply { key() }.show(supportFragmentManager, null)
        } else super.onBackPressed()
    }

    override fun onSupportNavigateUp(): Boolean {
        if (!super.onSupportNavigateUp()) finish()
        return true
    }

    override fun onDestroy() {
        DataStore.profileCacheStore.unregisterChangeListener(this)
        super.onDestroy()
    }

    override fun onPreferenceDataStoreChanged(store: PreferenceDataStore, key: String) {
        if (key != Key.PROFILE_DIRTY) {
            DataStore.dirty = true
        }
    }

    class MyPreferenceFragmentCompat : PreferenceFragmentCompat() {

        var activity: RouteSettingsActivity? = null

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            preferenceManager.preferenceDataStore = DataStore.profileCacheStore
            try {
                activity = (requireActivity() as RouteSettingsActivity).apply {
                    createPreferences(savedInstanceState, rootKey)
                }
            } catch (e: Exception) {
                Toast.makeText(
                    SagerNet.application,
                    "Error on createPreferences, please try again.",
                    Toast.LENGTH_SHORT
                ).show()
                Logs.e(e)
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)

            ViewCompat.setOnApplyWindowInsetsListener(listView, ListListener)

            activity?.apply {
                viewCreated(view, savedInstanceState)
            }
        }

        override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {
            R.id.action_delete -> {
                if (DataStore.editingId == 0L) {
                    requireActivity().finish()
                } else {
                    DeleteConfirmationDialogFragment().apply {
                        arg(ProfileIdArg(DataStore.editingId))
                        key()
                    }.show(parentFragmentManager, null)
                }
                true
            }

            R.id.action_apply -> {
                runOnDefaultDispatcher {
                    activity?.saveAndExit()
                }
                true
            }

            else -> false
        }

        override fun onDisplayPreferenceDialog(preference: Preference) {
            activity?.apply {
                if (displayPreferenceDialog(preference)) return
            }
            super.onDisplayPreferenceDialog(preference)
        }

    }

    object PasswordSummaryProvider : Preference.SummaryProvider<EditTextPreference> {

        override fun provideSummary(preference: EditTextPreference): CharSequence {
            val text = preference.text
            return if (text.isNullOrBlank()) {
                preference.context.getString(androidx.preference.R.string.not_set)
            } else {
                "\u2022".repeat(text.length)
            }
        }

    }

}