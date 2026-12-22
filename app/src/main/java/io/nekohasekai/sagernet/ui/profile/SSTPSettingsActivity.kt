package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.sstp.SSTPBean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class SSTPSettingsActivity : ProfileSettingsActivity<SSTPBean>() {

    override fun createEntity() = SSTPBean().applyDefaultValues()

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val serverAddress = pbm.add(PreferenceBinding(Type.Text, "serverAddress"))
    private val serverPort = pbm.add(PreferenceBinding(Type.TextToInt, "serverPort"))
    private val host = pbm.add(PreferenceBinding(Type.Text, "host"))
    private val mtu = pbm.add(PreferenceBinding(Type.TextToInt, "mtu"))

    private val mppe = pbm.add(PreferenceBinding(Type.Bool, "mppe"))
    private val username = pbm.add(PreferenceBinding(Type.Text, "username"))
    private val password = pbm.add(PreferenceBinding(Type.Text, "password"))
    private val identity = pbm.add(PreferenceBinding(Type.Text, "identity"))

    private val eapTlsServerName = pbm.add(PreferenceBinding(Type.Text, "eapTlsServerName"))
    private val eapTlsInsecure = pbm.add(PreferenceBinding(Type.Bool, "eapTlsInsecure"))
    private val eapTlsCertificate = pbm.add(PreferenceBinding(Type.Text, "eapTlsCertificate"))
    private val eapTlsClientCertificate = pbm.add(PreferenceBinding(Type.Text, "eapTlsClientCertificate"))
    private val eapTlsClientKey = pbm.add(PreferenceBinding(Type.Text, "eapTlsClientKey"))

    private val serverName = pbm.add(PreferenceBinding(Type.Text, "serverName"))
    private val alpn = pbm.add(PreferenceBinding(Type.Text, "alpn"))
    private val allowInsecure = pbm.add(PreferenceBinding(Type.Bool, "allowInsecure"))
    private val disableSNI = pbm.add(PreferenceBinding(Type.Bool, "disableSNI"))
    private val utlsFingerprint = pbm.add(PreferenceBinding(Type.Text, "utlsFingerprint"))
    private val certificates = pbm.add(PreferenceBinding(Type.Text, "certificates"))
    private val certificateSha256 = pbm.add(PreferenceBinding(Type.Text, "certificateSha256"))
    private val certPublicKeySha256 = pbm.add(PreferenceBinding(Type.Text, "certPublicKeySha256"))
    private val clientCert = pbm.add(PreferenceBinding(Type.Text, "clientCert"))
    private val clientKey = pbm.add(PreferenceBinding(Type.Text, "clientKey"))
    private val tlsFragment = pbm.add(PreferenceBinding(Type.Text, "tlsFragment"))
    private val tlsFragmentFallbackDelay = pbm.add(PreferenceBinding(Type.Text, "tlsFragmentFallbackDelay"))
    private val tlsSpoof = pbm.add(PreferenceBinding(Type.Text, "tlsSpoof"))
    private val tlsSpoofMethod = pbm.add(PreferenceBinding(Type.Text, "tlsSpoofMethod"))
    private val ech = pbm.add(PreferenceBinding(Type.Bool, "ech"))
    private val echConfig = pbm.add(PreferenceBinding(Type.Text, "echConfig"))
    private val echQueryServerName = pbm.add(PreferenceBinding(Type.Text, "echQueryServerName"))

    private var initialHasEapTlsFields = false

    override fun SSTPBean.init() {
        pbm.writeToCacheAll(this)
        if ((mtu ?: 0) <= 0) {
            DataStore.profileCacheStore.putString("mtu", "")
        }
        DataStore.profileCacheStore.putStringSet("sstpAuthMethods", parsedAuthMethods().toMutableSet())
        initialHasEapTlsFields = hasEapTlsFields()
    }

    override fun SSTPBean.serialize() {
        pbm.fromCacheAll(this)
        if (serverPort == null || serverPort <= 0) {
            serverPort = SSTPBean.DEFAULT_PORT
        }
        val selected = DataStore.profileCacheStore.getStringSet("sstpAuthMethods").orEmpty()
        authMethods = SSTPBean.AUTH_METHODS.filter { it in selected }.joinToString(",")
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.sstp_preferences)
        pbm.setPreferenceFragment(this)

        (serverPort.preference as EditTextPreference).setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        (mtu.preference as EditTextPreference).setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        (password.preference as EditTextPreference).summaryProvider = PasswordSummaryProvider
        (eapTlsClientKey.preference as EditTextPreference).summaryProvider = PasswordSummaryProvider
        (clientKey.preference as EditTextPreference).summaryProvider = PasswordSummaryProvider

        val authMethodsPref = findPreference<MultiSelectListPreference>("sstpAuthMethods")!!
        val eapTlsCategory = findPreference<PreferenceCategory>("category_sstp_eap_tls")!!
        val tlsFragmentPref = tlsFragment.preference as SimpleMenuPreference
        val echPref = ech.preference as SwitchPreference

        authMethodsPref.summaryProvider = Preference.SummaryProvider<MultiSelectListPreference> { pref ->
            val values = pref.values
            if (values.isNullOrEmpty()) {
                pref.context.getString(R.string.sstp_auth_methods_default)
            } else {
                SSTPBean.AUTH_METHODS.filter { it in values }.joinToString(", ")
            }
        }

        fun updateAuthVisibility(selectedSet: Set<String>) {
            val ordered = SSTPBean.AUTH_METHODS.filter { it in selectedSet }
            val showCreds = SSTPBean.needsCredentials(ordered)
            username.preference.isVisible = showCreds
            password.preference.isVisible = showCreds
            identity.preference.isVisible = SSTPBean.needsEapIdentity(ordered)
            eapTlsCategory.isVisible = SSTPBean.usesEapTls(ordered) || initialHasEapTlsFields
        }

        fun updateTlsFragmentVisibility(method: String?) {
            tlsFragmentFallbackDelay.preference.isVisible = method == "segment"
        }

        fun updateEchVisibility(enabled: Boolean) {
            echConfig.preference.isVisible = enabled
            echQueryServerName.preference.isVisible = enabled
        }

        updateAuthVisibility(authMethodsPref.values.orEmpty())
        updateTlsFragmentVisibility(tlsFragmentPref.value)
        updateEchVisibility(echPref.isChecked)

        authMethodsPref.setOnPreferenceChangeListener { _, newValue ->
            @Suppress("UNCHECKED_CAST")
            updateAuthVisibility((newValue as? Set<String>).orEmpty())
            true
        }
        tlsFragmentPref.setOnPreferenceChangeListener { _, newValue ->
            updateTlsFragmentVisibility(newValue?.toString())
            true
        }
        echPref.setOnPreferenceChangeListener { _, newValue ->
            updateEchVisibility(newValue as Boolean)
            true
        }
    }
}
