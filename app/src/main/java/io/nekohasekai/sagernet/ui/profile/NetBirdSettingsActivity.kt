package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceFragmentCompat
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.netbird.NetBirdBean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type

class NetBirdSettingsActivity : ProfileSettingsActivity<NetBirdBean>() {

    override fun createEntity() = NetBirdBean().applyDefaultValues()

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val setupKey = pbm.add(PreferenceBinding(Type.Text, "setupKey"))
    private val managementURL = pbm.add(PreferenceBinding(Type.Text, "managementURL"))
    private val hostname = pbm.add(PreferenceBinding(Type.Text, "hostname"))
    private val stateDirectory = pbm.add(PreferenceBinding(Type.Text, "stateDirectory"))
    private val preSharedKey = pbm.add(PreferenceBinding(Type.Text, "preSharedKey"))
    private val postQuantum = pbm.add(PreferenceBinding(Type.Text, "postQuantum"))
    private val extraDNSLabels = pbm.add(PreferenceBinding(Type.Text, "extraDNSLabels"))
    private val exitNode = pbm.add(PreferenceBinding(Type.Text, "exitNode"))
    private val listenPort = pbm.add(PreferenceBinding(Type.TextToInt, "listenPort"))
    private val mtu = pbm.add(PreferenceBinding(Type.TextToInt, "mtu"))
    private val udpTimeout = pbm.add(PreferenceBinding(Type.Text, "udpTimeout"))
    private val acceptDefaultResolvers = pbm.add(PreferenceBinding(Type.Bool, "acceptDefaultResolvers"))
    private val acceptSearchDomain = pbm.add(PreferenceBinding(Type.Bool, "acceptSearchDomain"))

    override fun NetBirdBean.init() {
        pbm.writeToCacheAll(this)
        if ((listenPort ?: 0) <= 0) {
            DataStore.profileCacheStore.putString("listenPort", "")
        }
        if ((mtu ?: 0) <= 0) {
            DataStore.profileCacheStore.putString("mtu", "")
        }
    }

    override fun NetBirdBean.serialize() {
        pbm.fromCacheAll(this)
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.netbird_preferences)
        pbm.setPreferenceFragment(this)

        (listenPort.preference as EditTextPreference).setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        (mtu.preference as EditTextPreference).setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        (setupKey.preference as EditTextPreference).summaryProvider = PasswordSummaryProvider
        (preSharedKey.preference as EditTextPreference).summaryProvider = PasswordSummaryProvider
    }
}
