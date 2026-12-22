package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.masque.MASQUEBean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class MASQUESettingsActivity : ProfileSettingsActivity<MASQUEBean>() {

    override fun createEntity() = MASQUEBean().applyDefaultValues()

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val serverAddress = pbm.add(PreferenceBinding(Type.Text, "serverAddress"))
    private val serverPort = pbm.add(PreferenceBinding(Type.TextToInt, "serverPort"))
    private val username = pbm.add(PreferenceBinding(Type.Text, "username"))
    private val password = pbm.add(PreferenceBinding(Type.Text, "password"))
    private val path = pbm.add(PreferenceBinding(Type.Text, "path"))
    private val headers = pbm.add(PreferenceBinding(Type.Text, "headers"))
    private val httpVersion = pbm.add(PreferenceBinding(Type.TextToInt, "httpVersion"))
    private val disableVersionFallback = pbm.add(PreferenceBinding(Type.Bool, "disableVersionFallback"))
    private val connectionRotationInterval = pbm.add(PreferenceBinding(Type.Text, "connectionRotationInterval"))
    private val warp = pbm.add(PreferenceBinding(Type.Bool, "warp"))
    private val localAddress = pbm.add(PreferenceBinding(Type.Text, "localAddress"))
    private val mtu = pbm.add(PreferenceBinding(Type.TextToInt, "mtu"))

    private val enableTLS = pbm.add(PreferenceBinding(Type.Bool, "enableTLS"))
    private val serverName = pbm.add(PreferenceBinding(Type.Text, "serverName"))
    private val alpn = pbm.add(PreferenceBinding(Type.Text, "alpn"))
    private val certificates = pbm.add(PreferenceBinding(Type.Text, "certificates"))
    private val allowInsecure = pbm.add(PreferenceBinding(Type.Bool, "allowInsecure"))
    private val disableSNI = pbm.add(PreferenceBinding(Type.Bool, "disableSNI"))
    private val utlsFingerprint = pbm.add(PreferenceBinding(Type.Text, "utlsFingerprint"))
    private val tlsFragment = pbm.add(PreferenceBinding(Type.Text, "tlsFragment"))
    private val tlsFragmentFallbackDelay = pbm.add(PreferenceBinding(Type.Text, "tlsFragmentFallbackDelay"))

    override fun MASQUEBean.init() {
        pbm.writeToCacheAll(this)
    }

    override fun MASQUEBean.serialize() {
        pbm.fromCacheAll(this)
        if (enableTLS != true) {
            if ((httpVersion ?: 3) > 2) httpVersion = 2
            disableVersionFallback = false
            warp = false
        }
        if ((httpVersion ?: 3) == 1) {
            connectionRotationInterval = ""
        }
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.masque_preferences)
        pbm.setPreferenceFragment(this)

        serverPort.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }
        mtu.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        password.preference.apply {
            this as EditTextPreference
            summaryProvider = PasswordSummaryProvider
        }

        val tlsPref = enableTLS.preference as SwitchPreference
        val versionPref = httpVersion.preference as SimpleMenuPreference
        val fallbackPref = disableVersionFallback.preference as SwitchPreference
        val warpPref = warp.preference as SwitchPreference
        val sniPref = serverName.preference
        val alpnPref = alpn.preference
        val certPref = certificates.preference
        val insecurePref = allowInsecure.preference
        val disableSniPref = disableSNI.preference
        val utlsPref = utlsFingerprint.preference
        val rotationPref = connectionRotationInterval.preference
        val tlsFragmentPref = tlsFragment.preference as SimpleMenuPreference
        val tlsFragmentDelayPref = tlsFragmentFallbackDelay.preference

        fun updateConstraints(tlsEnabled: Boolean, currentVersion: Int, fragmentMethod: String = tlsFragmentPref.value.orEmpty()) {
            sniPref.isVisible = tlsEnabled
            alpnPref.isVisible = tlsEnabled
            certPref.isVisible = tlsEnabled
            insecurePref.isVisible = tlsEnabled
            disableSniPref.isVisible = tlsEnabled
            utlsPref.isVisible = tlsEnabled
            tlsFragmentPref.isVisible = tlsEnabled
            tlsFragmentDelayPref.isVisible = tlsEnabled && fragmentMethod == "segment"

            var effectiveVersion = currentVersion
            if (!tlsEnabled && effectiveVersion > 2) {
                effectiveVersion = 2
                versionPref.value = "2"
            }

            rotationPref.isVisible = effectiveVersion != 1

            warpPref.isEnabled = tlsEnabled
            if (!tlsEnabled && warpPref.isChecked) {
                warpPref.isChecked = false
            }

            val allowFallbackToggle = tlsEnabled && effectiveVersion > 1
            fallbackPref.isEnabled = allowFallbackToggle
            if (!allowFallbackToggle && fallbackPref.isChecked) {
                fallbackPref.isChecked = false
            }
        }

        updateConstraints(tlsPref.isChecked, versionPref.value?.toIntOrNull() ?: 3)

        tlsPref.setOnPreferenceChangeListener { _, newValue ->
            val enabled = newValue as Boolean
            updateConstraints(enabled, versionPref.value?.toIntOrNull() ?: 3)
            true
        }
        versionPref.setOnPreferenceChangeListener { _, newValue ->
            val ver = newValue?.toString()?.toIntOrNull() ?: 3
            if (!tlsPref.isChecked && ver > 2) {
                updateConstraints(false, 2)
                false
            } else {
                updateConstraints(tlsPref.isChecked, ver)
                true
            }
        }
        tlsFragmentPref.setOnPreferenceChangeListener { _, newValue ->
            updateConstraints(tlsPref.isChecked, versionPref.value?.toIntOrNull() ?: 3, newValue?.toString().orEmpty())
            true
        }
    }

}
