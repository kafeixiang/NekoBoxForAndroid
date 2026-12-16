package io.nekohasekai.sagernet.ui.profile

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProfileManager
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.internal.ProxySetBean
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class ProxySetSettingsActivity : ProxyListSettingsActivity<ProxySetBean>() {

    override val titleRes: Int = R.string.proxy_set_settings

    override fun createEntity() = ProxySetBean().apply { initializeDefaultValues() }

    override fun readInitialProxyIds(): String = DataStore.serverProxies

    override fun ProxySetBean.init() {
        DataStore.profileName = name
        DataStore.serverManagement = management
        DataStore.serverInterruptExistConnections = interruptExistConnections
        DataStore.serverTestURL = testURL
        DataStore.serverTestInterval = testInterval
        DataStore.serverIdleTimeout = testIdleTimeout
        DataStore.serverTolerance = testTolerance
        DataStore.serverType = type
        DataStore.serverGroup = groupId
        DataStore.serverGroupFilterNotRegex = groupFilterNotRegex
        DataStore.serverProxies = proxies?.joinToString(",") ?: ""
    }

    override fun ProxySetBean.serialize() {
        name = DataStore.profileName
        management = DataStore.serverManagement
        interruptExistConnections = DataStore.serverInterruptExistConnections
        testURL = DataStore.serverTestURL
        testInterval = DataStore.serverTestInterval
        testIdleTimeout = DataStore.serverIdleTimeout
        testTolerance = DataStore.serverTolerance
        type = DataStore.serverType
        groupId = DataStore.serverGroup
        groupFilterNotRegex = DataStore.serverGroupFilterNotRegex
        proxies = proxyList.map { it.id }
        initializeDefaultValues()
    }

    private var groupPreference: Preference? = null
    private var groupFilterPreference: EditTextPreference? = null
    lateinit var itemView: View

    private fun updateType(type: Int) {
        when (type) {
            ProxySetBean.TYPE_LIST -> {
                groupPreference?.isVisible = false
                groupFilterPreference?.isVisible = false
                if (::configurationList.isInitialized) configurationList.isVisible = true
                if (::itemView.isInitialized) itemView.isVisible = true
            }

            ProxySetBean.TYPE_GROUP -> {
                groupPreference?.isVisible = true
                groupFilterPreference?.isVisible = true
                if (::configurationList.isInitialized) configurationList.isVisible = false
                if (::itemView.isInitialized) itemView.isVisible = false
            }
        }
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.proxy_set_preferences)

        val groupType = findPreference<SimpleMenuPreference>(Key.SERVER_TYPE)!!
        groupPreference = findPreference(Key.SERVER_GROUP)
        groupFilterPreference = findPreference(Key.SERVER_GROUP_FILTER_NOT_REGEX)
        val serverManagement = findPreference<SimpleMenuPreference>(Key.SERVER_MANAGEMENT)!!
        val interruptExistConnections = findPreference<SwitchPreference>(Key.SERVER_INTERRUPT_EXIST_CONNECTIONS)!!
        val testURL = findPreference<EditTextPreference>(Key.SERVER_TEST_URL)!!
        val testInterval = findPreference<EditTextPreference>(Key.SERVER_TEST_INTERVAL)!!
        val idleTimeout = findPreference<EditTextPreference>(Key.SERVER_IDLE_TIMEOUT)!!
        val tolerance = findPreference<EditTextPreference>(Key.SERVER_TOLERANCE)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }

        updateType(groupType.value?.toIntOrNull() ?: ProxySetBean.TYPE_LIST)
        groupType.setOnPreferenceChangeListener { _, newValue ->
            updateType(newValue.toString().toIntOrNull() ?: ProxySetBean.TYPE_LIST)
            true
        }

        fun updateManagement(management: Int = serverManagement.value?.toIntOrNull() ?: ProxySetBean.MANAGEMENT_SELECTOR) {
            when (management) {
                ProxySetBean.MANAGEMENT_SELECTOR -> {
                    testURL.isVisible = false
                    testInterval.isVisible = false
                    idleTimeout.isVisible = false
                    tolerance.isVisible = false
                    interruptExistConnections.isVisible = true
                }

                ProxySetBean.MANAGEMENT_URLTEST -> {
                    testURL.isVisible = true
                    testInterval.isVisible = true
                    idleTimeout.isVisible = true
                    tolerance.isVisible = true
                    interruptExistConnections.isVisible = true
                }

                ProxySetBean.MANAGEMENT_BALANCER -> {
                    testURL.isVisible = false
                    testInterval.isVisible = true
                    idleTimeout.isVisible = false
                    tolerance.isVisible = false
                    interruptExistConnections.isVisible = false
                }
            }
        }
        updateManagement()
        serverManagement.setOnPreferenceChangeListener { _, newValue ->
            updateManagement(newValue.toString().toIntOrNull() ?: ProxySetBean.MANAGEMENT_SELECTOR)
            true
        }
    }

    @SuppressLint("InlinedApi")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        itemView = findViewById(R.id.list_cell)
        updateType(DataStore.serverType)
    }

    override fun testProfileContains(profile: ProxyEntity, anotherProfile: ProxyEntity): Boolean {
        if (profile.id == anotherProfile.id) return true
        val proxies = when (profile.type) {
            ProxyEntity.TYPE_CHAIN -> profile.chainBean?.proxies ?: emptyList()
            ProxyEntity.TYPE_PROXY_SET -> profile.proxySetBean?.proxies ?: emptyList()
            else -> return false
        }
        if (proxies.contains(anotherProfile.id)) return true
        for (entity in ProfileManager.getProfiles(proxies)) {
            if (testProfileContains(entity, anotherProfile)) return true
        }
        return false
    }
}
