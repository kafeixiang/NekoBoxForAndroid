package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.trusttunnel.TrustTunnelBean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.ui.SimpleMenuPreference

class TrustTunnelSettingsActivity : ProfileSettingsActivity<TrustTunnelBean>() {

    override fun createEntity() = TrustTunnelBean().applyDefaultValues()

    override fun TrustTunnelBean.init() {
        DataStore.profileName = name
        DataStore.serverAddress = serverAddress
        DataStore.serverPort = serverPort
        DataStore.serverUsername = username
        DataStore.serverPassword = password
        DataStore.serverSNI = sni
        DataStore.serverQuic = quic ?: false
        DataStore.serverQuicCongestionControl = quicCongestionControl ?: "bbr"
        DataStore.serverHealthCheck = healthCheck ?: false
        DataStore.serverALPN = alpn
        DataStore.serverCertificates = certificates
        DataStore.serverPinnedCertChainSha256 = certificateSha256 ?: ""
        DataStore.serverCertPublicKeySha256 = certPublicKeySha256 ?: ""
        DataStore.serverUtlsFingerprint = utlsFingerprint ?: ""
        DataStore.serverAllowInsecure = allowInsecure ?: false
        DataStore.serverTlsFragment = tlsFragment ?: ""
        DataStore.serverTlsFragmentFallbackDelay = tlsFragmentFallbackDelay ?: "500ms"
    }

    override fun TrustTunnelBean.serialize() {
        name = DataStore.profileName
        serverAddress = DataStore.serverAddress
        serverPort = DataStore.serverPort
        username = DataStore.serverUsername
        password = DataStore.serverPassword
        sni = DataStore.serverSNI
        quic = DataStore.serverQuic
        quicCongestionControl = DataStore.serverQuicCongestionControl
        healthCheck = DataStore.serverHealthCheck
        alpn = DataStore.serverALPN
        certificates = DataStore.serverCertificates
        certificateSha256 = DataStore.serverPinnedCertChainSha256
        certPublicKeySha256 = DataStore.serverCertPublicKeySha256
        utlsFingerprint = DataStore.serverUtlsFingerprint
        allowInsecure = DataStore.serverAllowInsecure
        tlsFragment = DataStore.serverTlsFragment
        tlsFragmentFallbackDelay = DataStore.serverTlsFragmentFallbackDelay
    }

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.trusttunnel_preferences)

        findPreference<EditTextPreference>(Key.SERVER_PORT)!!.apply {
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }
        findPreference<EditTextPreference>(Key.SERVER_PASSWORD)!!.apply {
            summaryProvider = PasswordSummaryProvider
        }
        val quicPref = findPreference<SwitchPreference>(Key.SERVER_QUIC)
        val quicCcPref = findPreference<SimpleMenuPreference>(Key.SERVER_QUIC_CONGESTION_CONTROL)
        val tlsFragmentPref = findPreference<SimpleMenuPreference>(Key.SERVER_TLS_FRAGMENT)
        val tlsFragmentDelayPref = findPreference<EditTextPreference>(Key.SERVER_TLS_FRAGMENT_FALLBACK_DELAY)

        fun updateQuicAndFragment(isQuic: Boolean, method: String?) {
            quicCcPref?.isVisible = isQuic
            tlsFragmentPref?.isVisible = !isQuic
            tlsFragmentDelayPref?.isVisible = !isQuic && method == "segment"
        }

        updateQuicAndFragment(DataStore.serverQuic, tlsFragmentPref?.value ?: DataStore.serverTlsFragment)
        quicPref?.setOnPreferenceChangeListener { _, newValue ->
            updateQuicAndFragment(newValue as Boolean, tlsFragmentPref?.value)
            true
        }
        tlsFragmentPref?.setOnPreferenceChangeListener { _, newValue ->
            updateQuicAndFragment(quicPref?.isChecked ?: false, newValue?.toString())
            true
        }
    }
}
