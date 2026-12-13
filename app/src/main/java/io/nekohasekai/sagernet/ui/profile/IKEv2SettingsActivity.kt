package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.ikev2.IKEv2Bean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class IKEv2SettingsActivity : ProfileSettingsActivity<IKEv2Bean>() {

    override fun createEntity() = IKEv2Bean().applyDefaultValues()

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val serverAddress = pbm.add(PreferenceBinding(Type.Text, "serverAddress"))
    private val serverPort = pbm.add(PreferenceBinding(Type.TextToInt, "serverPort"))
    private val localId = pbm.add(PreferenceBinding(Type.Text, "localId"))
    private val remoteId = pbm.add(PreferenceBinding(Type.Text, "remoteId"))
    private val mtu = pbm.add(PreferenceBinding(Type.TextToInt, "mtu"))

    private val authType = pbm.add(PreferenceBinding(Type.TextToInt, "authType"))
    private val preSharedKey = pbm.add(PreferenceBinding(Type.Text, "preSharedKey"))
    private val username = pbm.add(PreferenceBinding(Type.Text, "username"))
    private val password = pbm.add(PreferenceBinding(Type.Text, "password"))
    private val certificate = pbm.add(PreferenceBinding(Type.Text, "certificate"))
    private val clientCertificate = pbm.add(PreferenceBinding(Type.Text, "clientCertificate"))
    private val clientKey = pbm.add(PreferenceBinding(Type.Text, "clientKey"))
    private val eapTlsIdentity = pbm.add(PreferenceBinding(Type.Text, "eapTlsIdentity"))
    private val eapTlsServerName = pbm.add(PreferenceBinding(Type.Text, "eapTlsServerName"))
    private val eapTlsCertificate = pbm.add(PreferenceBinding(Type.Text, "eapTlsCertificate"))
    private val eapTlsClientCertificate = pbm.add(PreferenceBinding(Type.Text, "eapTlsClientCertificate"))
    private val eapTlsClientKey = pbm.add(PreferenceBinding(Type.Text, "eapTlsClientKey"))

    private val transport = pbm.add(PreferenceBinding(Type.Text, "transport"))
    private val natTraversalPort = pbm.add(PreferenceBinding(Type.TextToInt, "natTraversalPort"))
    private val tcpFallback = pbm.add(PreferenceBinding(Type.Bool, "tcpFallback"))
    private val tcpFallbackPort = pbm.add(PreferenceBinding(Type.TextToInt, "tcpFallbackPort"))
    private val postQuantum = pbm.add(PreferenceBinding(Type.Text, "postQuantum"))

    override fun IKEv2Bean.init() {
        pbm.writeToCacheAll(this)
        if ((natTraversalPort ?: 0) <= 0) {
            DataStore.profileCacheStore.putString("natTraversalPort", "")
        }
        if ((tcpFallbackPort ?: 0) <= 0) {
            DataStore.profileCacheStore.putString("tcpFallbackPort", "")
        }
        if ((mtu ?: 0) <= 0) {
            DataStore.profileCacheStore.putString("mtu", "")
        }
    }

    override fun IKEv2Bean.serialize() {
        pbm.fromCacheAll(this)
        if (serverPort == null || serverPort <= 0) {
            serverPort = IKEv2Bean.DEFAULT_PORT
        }
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.ikev2_preferences)
        pbm.setPreferenceFragment(this)

        serverPort.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }
        natTraversalPort.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }
        tcpFallbackPort.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }
        mtu.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Number)
        }
        preSharedKey.preference.apply {
            this as EditTextPreference
            summaryProvider = PasswordSummaryProvider
        }
        password.preference.apply {
            this as EditTextPreference
            summaryProvider = PasswordSummaryProvider
        }

        val authTypePref = authType.preference as SimpleMenuPreference
        val transportPref = transport.preference as SimpleMenuPreference
        val tcpFallbackPref = tcpFallback.preference as SwitchPreference

        fun updateAuthVisibility(selectedAuth: Int) {
            preSharedKey.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_PSK
            username.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_PASSWORD
            password.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_PASSWORD
            certificate.preference.isVisible = selectedAuth != IKEv2Bean.AUTH_PSK
            clientCertificate.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_CERT
            clientKey.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_CERT
            eapTlsIdentity.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_EAP_TLS
            eapTlsServerName.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_EAP_TLS
            eapTlsCertificate.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_EAP_TLS
            eapTlsClientCertificate.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_EAP_TLS
            eapTlsClientKey.preference.isVisible = selectedAuth == IKEv2Bean.AUTH_EAP_TLS
        }

        fun updateTransportVisibility(selectedTransport: String, fallbackEnabled: Boolean) {
            val nonTcp = selectedTransport != IKEv2Bean.TRANSPORT_TCP
            natTraversalPort.preference.isVisible = nonTcp
            tcpFallbackPref.isVisible = nonTcp
            tcpFallbackPort.preference.isVisible = nonTcp && fallbackEnabled
        }

        updateAuthVisibility(authTypePref.value?.toIntOrNull() ?: IKEv2Bean.AUTH_PSK)
        updateTransportVisibility(transportPref.value.orEmpty(), tcpFallbackPref.isChecked)

        authTypePref.setOnPreferenceChangeListener { _, newValue ->
            updateAuthVisibility(newValue?.toString()?.toIntOrNull() ?: IKEv2Bean.AUTH_PSK)
            true
        }
        transportPref.setOnPreferenceChangeListener { _, newValue ->
            updateTransportVisibility(newValue?.toString().orEmpty(), tcpFallbackPref.isChecked)
            true
        }
        tcpFallbackPref.setOnPreferenceChangeListener { _, newValue ->
            updateTransportVisibility(transportPref.value.orEmpty(), newValue as Boolean)
            true
        }
    }

}
