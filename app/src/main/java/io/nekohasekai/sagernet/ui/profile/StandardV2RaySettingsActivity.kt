package io.nekohasekai.sagernet.ui.profile

import android.os.Bundle
import androidx.preference.EditTextPreference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SwitchPreference
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.fmt.http.HttpBean
import io.nekohasekai.sagernet.fmt.trojan.TrojanBean
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import moe.matsuri.nb4a.proxy.PreferenceBinding
import moe.matsuri.nb4a.proxy.PreferenceBindingManager
import moe.matsuri.nb4a.proxy.Type
import moe.matsuri.nb4a.ui.SimpleMenuPreference

abstract class StandardV2RaySettingsActivity : ProfileSettingsActivity<StandardV2RayBean>() {

    var tmpBean: StandardV2RayBean? = null

    private val pbm = PreferenceBindingManager()
    private val name = pbm.add(PreferenceBinding(Type.Text, "name"))
    private val serverAddress = pbm.add(PreferenceBinding(Type.Text, "serverAddress"))
    private val serverPort = pbm.add(PreferenceBinding(Type.TextToInt, "serverPort"))
    private val uuid = pbm.add(PreferenceBinding(Type.Text, "uuid"))
    private val username = pbm.add(PreferenceBinding(Type.Text, "username"))
    private val password = pbm.add(PreferenceBinding(Type.Text, "password"))
    private val alterId = pbm.add(PreferenceBinding(Type.TextToInt, "alterId"))
    private val encryption = pbm.add(PreferenceBinding(Type.Text, "encryption"))
    private val type = pbm.add(PreferenceBinding(Type.Text, "type"))
    private val host = pbm.add(PreferenceBinding(Type.Text, "host"))
    private val path = pbm.add(PreferenceBinding(Type.Text, "path"))
    private val packetEncoding = pbm.add(PreferenceBinding(Type.TextToInt, "packetEncoding"))
    private val wsMaxEarlyData = pbm.add(PreferenceBinding(Type.TextToInt, "wsMaxEarlyData"))
    private val earlyDataHeaderName = pbm.add(PreferenceBinding(Type.Text, "earlyDataHeaderName"))
    private val security = pbm.add(PreferenceBinding(Type.Text, "security"))
    private val sni = pbm.add(PreferenceBinding(Type.Text, "sni"))
    private val alpn = pbm.add(PreferenceBinding(Type.Text, "alpn"))
    private val certificates = pbm.add(PreferenceBinding(Type.Text, "certificates"))
    private val allowInsecure = pbm.add(PreferenceBinding(Type.Bool, "allowInsecure"))
    private val utlsFingerprint = pbm.add(PreferenceBinding(Type.Text, "utlsFingerprint"))
    private val realityPubKey = pbm.add(PreferenceBinding(Type.Text, "realityPubKey"))
    private val realityShortId = pbm.add(PreferenceBinding(Type.Text, "realityShortId"))
    private val tlsSpoof = pbm.add(PreferenceBinding(Type.Text, "tlsSpoof"))
    private val tlsSpoofMethod = pbm.add(PreferenceBinding(Type.Text, "tlsSpoofMethod"))
    private val tlsFragment = pbm.add(PreferenceBinding(Type.Text, "tlsFragment"))
    private val tlsFragmentFallbackDelay = pbm.add(PreferenceBinding(Type.Text, "tlsFragmentFallbackDelay"))
    private val tlsMinVersion = pbm.add(PreferenceBinding(Type.Text, "tlsMinVersion"))
    private val tlsMaxVersion = pbm.add(PreferenceBinding(Type.Text, "tlsMaxVersion"))
    private val tlsCipherSuites = pbm.add(PreferenceBinding(Type.Text, "tlsCipherSuites"))
    private val tlsHandshakeTimeout = pbm.add(PreferenceBinding(Type.TextToInt, "tlsHandshakeTimeout"))

    private val enableECH = pbm.add(PreferenceBinding(Type.Bool, "enableECH"))
    private val echConfig = pbm.add(PreferenceBinding(Type.Text, "echConfig"))

    private val enableMux = pbm.add(PreferenceBinding(Type.Bool, "enableMux"))
    private val muxPadding = pbm.add(PreferenceBinding(Type.Bool, "muxPadding"))
    private val muxType = pbm.add(PreferenceBinding(Type.TextToInt, "muxType"))
    private val muxConcurrency = pbm.add(PreferenceBinding(Type.TextToInt, "muxConcurrency"))
    private val muxMode = pbm.add(PreferenceBinding(Type.TextToInt, "muxMode"))
    private val muxMaxConnections = pbm.add(PreferenceBinding(Type.TextToInt, "muxMaxConnections"))
    private val muxMinStreams = pbm.add(PreferenceBinding(Type.TextToInt, "muxMinStreams"))
    private val muxBrutal = pbm.add(PreferenceBinding(Type.Bool, "muxBrutal"))
    private val muxBrutalUpMbps = pbm.add(PreferenceBinding(Type.TextToInt, "muxBrutalUpMbps"))
    private val muxBrutalDownMbps = pbm.add(PreferenceBinding(Type.TextToInt, "muxBrutalDownMbps"))

    private val xhttpMode = pbm.add(PreferenceBinding(Type.Text, "xhttpMode"))
    private val xhttpExtra = pbm.add(PreferenceBinding(Type.Text, "xhttpExtra"))
    private val vlessEncryption = pbm.add(PreferenceBinding(Type.Text, "vlessEncryption"))

    // VMess options
    private val globalPadding = pbm.add(PreferenceBinding(Type.Bool, "globalPadding"))
    private val authenticatedLength = pbm.add(PreferenceBinding(Type.Bool, "authenticatedLength"))

    // TLS mTLS client cert & key
    private val clientCertificate = pbm.add(PreferenceBinding(Type.Text, "clientCertificate"))
    private val clientKey = pbm.add(PreferenceBinding(Type.Text, "clientKey"))

    // Custom Headers
    private val customHeaders = pbm.add(PreferenceBinding(Type.Text, "customHeaders"))

    // KCP
    private val mKcpSeed = pbm.add(PreferenceBinding(Type.Text, "mKcpSeed"))
    private val headerType = pbm.add(PreferenceBinding(Type.Text, "headerType"))
    private val kcpMtu = pbm.add(PreferenceBinding(Type.TextToInt, "kcpMtu"))
    private val kcpTti = pbm.add(PreferenceBinding(Type.TextToInt, "kcpTti"))
    private val kcpCwndMultiplier = pbm.add(PreferenceBinding(Type.TextToInt, "kcpCwndMultiplier"))

    override fun StandardV2RayBean.init() {
        if (this is TrojanBean) {
            this@StandardV2RaySettingsActivity.uuid.fieldName = "password"
            this@StandardV2RaySettingsActivity.password.disable = true
        }

        tmpBean = this // copy bean
        pbm.writeToCacheAll(this)

        if (this is HttpBean) {
            DataStore.profileCacheStore.putString("httpVersion", (httpVersion ?: 0).toString())
            DataStore.profileCacheStore.putBoolean("disableVersionFallback", disableVersionFallback == true)
            DataStore.profileCacheStore.putString("connectionRotationInterval", connectionRotationInterval ?: "")
        }

        if (!xhttpExtra.isNullOrBlank()) {
            try {
                val json = org.json.JSONObject(xhttpExtra)
                DataStore.profileCacheStore.putBoolean("xhttpNoGrpcHeader", json.optBoolean("no_grpc_header", false))
                DataStore.profileCacheStore.putBoolean("xhttpNoSseHeader", json.optBoolean("no_sse_header", false))
                DataStore.profileCacheStore.putString("xhttpPaddingBytes", json.optString("x_padding_bytes", ""))
            } catch (_: Exception) {
            }
        } else {
            DataStore.profileCacheStore.putBoolean("xhttpNoGrpcHeader", false)
            DataStore.profileCacheStore.putBoolean("xhttpNoSseHeader", false)
            DataStore.profileCacheStore.putString("xhttpPaddingBytes", "")
        }
    }

    override fun StandardV2RayBean.serialize() {
        pbm.fromCacheAll(this)

        if (this is HttpBean) {
            val ver = DataStore.profileCacheStore.getString("httpVersion")?.toIntOrNull() ?: 0
            httpVersion = ver
            if (ver == 3 && (security.isNullOrBlank() || security == "none")) {
                security = "tls"
            }
            if (ver == 1) {
                disableVersionFallback = false
                connectionRotationInterval = ""
            } else {
                disableVersionFallback = DataStore.profileCacheStore.getBoolean("disableVersionFallback", false)
                connectionRotationInterval = DataStore.profileCacheStore.getString("connectionRotationInterval") ?: ""
            }
        }

        val noGrpc = DataStore.profileCacheStore.getBoolean("xhttpNoGrpcHeader", false)
        val noSse = DataStore.profileCacheStore.getBoolean("xhttpNoSseHeader", false)
        val padding = DataStore.profileCacheStore.getString("xhttpPaddingBytes")?.trim() ?: ""

        try {
            val json = if (!xhttpExtra.isNullOrBlank()) org.json.JSONObject(xhttpExtra) else org.json.JSONObject()
            if (noGrpc) json.put("no_grpc_header", true) else json.remove("no_grpc_header")
            if (noSse) json.put("no_sse_header", true) else json.remove("no_sse_header")
            if (padding.isNotEmpty()) json.put("x_padding_bytes", padding) else json.remove("x_padding_bytes")
            xhttpExtra = if (json.length() > 0) json.toString() else ""
        } catch (_: Exception) {
        }
    }

    private lateinit var securityCategory: PreferenceCategory
    private lateinit var tlsCamouflageCategory: PreferenceCategory
    private lateinit var wsCategory: PreferenceCategory
    private lateinit var xhttpCategory: PreferenceCategory
    private lateinit var kcpCategory: PreferenceCategory
    private lateinit var echCategory: PreferenceCategory

    override fun PreferenceFragmentCompat.createPreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        addPreferencesFromResource(R.xml.standard_v2ray_preferences)
        pbm.setPreferenceFragment(this)
        securityCategory = findPreference(Key.SERVER_SECURITY_CATEGORY)!!
        tlsCamouflageCategory = findPreference(Key.SERVER_TLS_CAMOUFLAGE_CATEGORY)!!
        echCategory = findPreference(Key.SERVER_ECH_CATEORY)!!
        wsCategory = findPreference(Key.SERVER_WS_CATEGORY)!!
        xhttpCategory = findPreference("serverXhttpCategory")!!
        kcpCategory = findPreference("serverKcpCategory")!!


        // vmess/vless/http/trojan
        val isHttp = tmpBean is HttpBean
        val isVmess = tmpBean is VMessBean && tmpBean?.isVLESS == false
        val isVless = tmpBean?.isVLESS == true

        serverPort.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }

        alterId.preference.apply {
            this as EditTextPreference
            setOnBindEditTextListener(EditTextPreferenceModifiers.Port)
        }

        uuid.preference.summaryProvider = PasswordSummaryProvider

        type.preference.isVisible = !isHttp
        uuid.preference.isVisible = !isHttp
        packetEncoding.preference.isVisible = isVmess || isVless
        alterId.preference.isVisible = isVmess
        encryption.preference.isVisible = isVmess || isVless
        vlessEncryption.preference.isVisible = isVless
        globalPadding.preference.isVisible = isVmess
        authenticatedLength.preference.isVisible = isVmess
        (clientKey.preference as EditTextPreference).summaryProvider = PasswordSummaryProvider
        username.preference.isVisible = isHttp
        password.preference.isVisible = isHttp

        val httpVersionPref = findPreference<SimpleMenuPreference>("httpVersion")!!
        val disableVersionFallbackPref = findPreference<SwitchPreference>("disableVersionFallback")!!
        val connectionRotationIntervalPref = findPreference<EditTextPreference>("connectionRotationInterval")!!

        fun updateHttpOptions(ver: Int) {
            if (!isHttp) {
                httpVersionPref.isVisible = false
                disableVersionFallbackPref.isVisible = false
                connectionRotationIntervalPref.isVisible = false
                return
            }
            httpVersionPref.isVisible = true
            val isHttp1 = ver == 1
            disableVersionFallbackPref.isVisible = !isHttp1
            connectionRotationIntervalPref.isVisible = !isHttp1
            if (isHttp1 && disableVersionFallbackPref.isChecked) {
                disableVersionFallbackPref.isChecked = false
            }
            if (ver == 3) {
                val secPref = security.preference as SimpleMenuPreference
                if (secPref.value != "tls") {
                    secPref.value = "tls"
                    updateTls("tls")
                }
            }
        }
        updateHttpOptions(httpVersionPref.value?.toIntOrNull() ?: 0)
        httpVersionPref.setOnPreferenceChangeListener { _, newValue ->
            updateHttpOptions(newValue?.toString()?.toIntOrNull() ?: 0)
            true
        }

        val tlsFragmentPref = tlsFragment.preference as SimpleMenuPreference
        fun updateTlsFragmentDelay(method: String?) {
            tlsFragmentFallbackDelay.preference.isVisible = method == "segment"
        }
        updateTlsFragmentDelay(tlsFragmentPref.value)
        tlsFragmentPref.setOnPreferenceChangeListener { _, newValue ->
            updateTlsFragmentDelay(newValue?.toString())
            true
        }

        if (tmpBean is TrojanBean) {
            uuid.preference.title = resources.getString(R.string.password)
        }

        encryption.preference.apply {
            this as SimpleMenuPreference
            if (isVless) {
                title = resources.getString(R.string.xtls_flow)
                setIcon(R.drawable.ic_baseline_stream_24)
                setEntries(R.array.xtls_flow_value)
                setEntryValues(R.array.xtls_flow_value)
            } else {
                setEntries(R.array.vmess_encryption_value)
                setEntryValues(R.array.vmess_encryption_value)
            }
        }

        // menu with listener

        type.preference.apply {
            updateView(type.readStringFromCache())
            this as SimpleMenuPreference
            setOnPreferenceChangeListener { _, newValue ->
                updateView(newValue as String)
                true
            }
        }

        security.preference.apply {
            updateTls(security.readStringFromCache())
            this as SimpleMenuPreference
            setOnPreferenceChangeListener { _, newValue ->
                updateTls(newValue as String)
                true
            }
        }

        // Mux mode visibility control
        muxMode.preference.apply {
            updateMuxMode(muxMode.readIntFromCache())
            this as SimpleMenuPreference
            setOnPreferenceChangeListener { _, newValue ->
                updateMuxMode((newValue as String).toInt())
                true
            }
        }

        muxBrutal.preference.apply {
            updateMuxBrutal(muxBrutal.readBoolFromCache())
            this as SwitchPreference
            setOnPreferenceChangeListener { _, newValue ->
                updateMuxBrutal(newValue as Boolean)
                true
            }
        }
    }

    private fun updateMuxBrutal(enabled: Boolean) {
        muxBrutalUpMbps.preference.isVisible = enabled
        muxBrutalDownMbps.preference.isVisible = enabled
    }

    private fun updateMuxMode(mode: Int) {
        // mode 0: max_streams mode - show muxConcurrency, hide muxMaxConnections/muxMinStreams
        // mode 1: connections mode - hide muxConcurrency, show muxMaxConnections/muxMinStreams
        val isMaxStreamsMode = mode == 0
        muxConcurrency.preference.isVisible = isMaxStreamsMode
        muxMaxConnections.preference.isVisible = !isMaxStreamsMode
        muxMinStreams.preference.isVisible = !isMaxStreamsMode
    }

    private fun updateView(network: String) {
        host.preference.isVisible = false
        path.preference.isVisible = false
        customHeaders.preference.isVisible = false
        mKcpSeed.preference.isVisible = false
        headerType.preference.isVisible = false
        kcpMtu.preference.isVisible = false
        kcpTti.preference.isVisible = false
        kcpCwndMultiplier.preference.isVisible = false
        wsCategory.isVisible = false
        xhttpCategory.isVisible = false
        kcpCategory.isVisible = false

        when (network) {
            "tcp" -> {
                host.preference.setTitle(R.string.http_host)
                path.preference.setTitle(R.string.http_path)
            }

            "kcp" -> {
                kcpCategory.isVisible = true
                mKcpSeed.preference.isVisible = true
                headerType.preference.isVisible = true
                kcpMtu.preference.isVisible = true
                kcpTti.preference.isVisible = true
                kcpCwndMultiplier.preference.isVisible = true
            }

            "http" -> {
                host.preference.setTitle(R.string.http_host)
                path.preference.setTitle(R.string.http_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
                customHeaders.preference.isVisible = true
            }

            "ws" -> {
                host.preference.setTitle(R.string.ws_host)
                path.preference.setTitle(R.string.ws_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
                customHeaders.preference.isVisible = true
                wsCategory.isVisible = true
            }

            "grpc" -> {
                path.preference.setTitle(R.string.grpc_service_name)
                path.preference.isVisible = true
            }

            "httpupgrade" -> {
                host.preference.setTitle(R.string.http_upgrade_host)
                path.preference.setTitle(R.string.http_upgrade_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
                customHeaders.preference.isVisible = true
            }

            "xhttp" -> {
                host.preference.setTitle(R.string.xhttp_host)
                path.preference.setTitle(R.string.xhttp_path)
                host.preference.isVisible = true
                path.preference.isVisible = true
                customHeaders.preference.isVisible = true
                xhttpCategory.isVisible = true
            }
        }
    }

    private fun updateTls(tls: String) {
        val isTLS = "tls" in tls
        securityCategory.isVisible = isTLS
        tlsCamouflageCategory.isVisible = isTLS
        echCategory.isVisible = isTLS
    }

}
