package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.text.InputType
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleCoroutineScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.DashboardDaemonClient
import io.nekohasekai.sagernet.api.OpenConnectAuthChallenge
import io.nekohasekai.sagernet.api.OpenVPNChallenge
import io.nekohasekai.sagernet.api.VpnAuthChallenge
import io.nekohasekai.sagernet.api.VpnBrowserHeader
import io.nekohasekai.sagernet.api.VpnBrowserMode
import io.nekohasekai.sagernet.api.VpnBrowserRequest
import io.nekohasekai.sagernet.utils.OutboundNameResolver
import io.nekohasekai.sagernet.widget.QRCodeDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VpnAuthDialogs {

    fun showVpnAuthDialog(
        context: Context,
        fragmentManager: FragmentManager,
        scope: LifecycleCoroutineScope,
        endpointTag: String,
        protocolName: String,
        challenge: VpnAuthChallenge,
        onCompleted: (Boolean) -> Unit = {},
    ) {
        val displayTag = OutboundNameResolver.getDisplayName(endpointTag).ifEmpty { protocolName.ifEmpty { "VPN" } }
        val title = if (protocolName.isNotBlank() && !displayTag.equals(protocolName, ignoreCase = true)) {
            "$protocolName · $displayTag"
        } else {
            displayTag
        }

        val browser = challenge.browser
        if (browser != null && browser.isValid) {
            when (val mode = browser.mode) {
                is VpnBrowserMode.Callback, is VpnBrowserMode.Cookie -> {
                    showVpnBrowserDialog(context, scope, title, endpointTag, challenge, browser, onCompleted)
                    return
                }
                is VpnBrowserMode.Header -> {
                    showVpnBrowserHeaderDialog(context, scope, title, endpointTag, challenge, browser, mode, onCompleted)
                    return
                }
                VpnBrowserMode.Invalid -> Unit
            }
        }

        val pad = (16 * context.resources.displayMetrics.density).toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        if (challenge.banner.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.banner
                textSize = 13f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.message.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.message
                textSize = 14f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.error.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.error
                setTextColor(Color.parseColor("#E53935"))
                textSize = 13f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.username.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = "${context.getString(R.string.username)}: ${challenge.username}"
                textSize = 13f
                setPadding(0, 0, 0, pad / 3)
            })
        }
        if (challenge.deadline > 0L) {
            val formatted = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                .format(Date(challenge.deadline * 1000L))
            container.addView(TextView(context).apply {
                text = "截止时间：$formatted"
                textSize = 12f
                setTextColor(Color.GRAY)
                setPadding(0, 0, 0, pad / 2)
            })
        }

        challenge.effectiveLinks?.let { links ->
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            for (link in links.urls) {
                if (link.url.isBlank()) continue
                if (link.code.isNotBlank()) {
                    container.addView(TextView(context).apply {
                        text = "${context.getString(R.string.vpn_auth_device_code_label)}: ${link.code}"
                        textSize = 15f
                        setPadding(0, pad / 3, 0, pad / 4)
                    })
                    container.addView(MaterialButton(context).apply {
                        text = context.getString(R.string.vpn_auth_copy_device_code)
                        setOnClickListener {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("device_code", link.code))
                        }
                    })
                }
                if (link.deadline > 0L) {
                    val formatted = timeFmt.format(Date(link.deadline * 1000L))
                    container.addView(TextView(context).apply {
                        text = "截止时间：$formatted"
                        textSize = 12f
                        setTextColor(Color.GRAY)
                        setPadding(0, 0, 0, pad / 4)
                    })
                }
                container.addView(MaterialButton(context).apply {
                    text = if (link.local) {
                        context.getString(R.string.vpn_auth_open_local_url)
                    } else {
                        context.getString(R.string.tailscale_open_auth_url)
                    }
                    setOnClickListener {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                        }
                    }
                })
                if (!link.local) {
                    container.addView(MaterialButton(context).apply {
                        text = context.getString(R.string.tailscale_open_qr_code)
                        setOnClickListener {
                            QRCodeDialog(link.url, title).show(fragmentManager, "vpn_auth_qr")
                        }
                    })
                }
            }
            if (links.canRequestDeviceCode) {
                container.addView(MaterialButton(context).apply {
                    text = context.getString(R.string.vpn_auth_request_device_code)
                    setOnClickListener {
                        scope.launch {
                            DashboardDaemonClient.requestVpnDeviceCode(endpointTag, challenge.id)
                        }
                    }
                })
            }
        }

        val fieldReaders = linkedMapOf<String, () -> String>()
        challenge.form?.fields?.forEach { field ->
            val key = field.submissionKey.ifEmpty { field.name }
            val labelText = field.label.ifEmpty { field.name }.ifEmpty { key }
            container.addView(TextView(context).apply {
                text = labelText
                textSize = 13f
                setPadding(0, pad / 3, 0, 4)
            })
            if (field.kind.equals("select", ignoreCase = true) && field.options.isNotEmpty()) {
                val labels = field.options.map { it.label.ifEmpty { it.value } }
                val spinner = Spinner(context).apply {
                    adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, labels)
                    val initialIdx = field.options.indexOfFirst { it.value == field.value }.coerceAtLeast(0)
                    setSelection(initialIdx)
                }
                container.addView(spinner)
                fieldReaders[key] = {
                    val idx = spinner.selectedItemPosition
                    field.options.getOrNull(idx)?.value ?: ""
                }
            } else {
                val edit = EditText(context).apply {
                    setText(field.value)
                    isSingleLine = true
                    inputType = if (field.kind.equals("password", ignoreCase = true)) {
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    } else {
                        InputType.TYPE_CLASS_TEXT
                    }
                }
                container.addView(edit)
                fieldReaders[key] = { edit.text?.toString().orEmpty() }
            }
        }

        val scroll = ScrollView(context).apply { addView(container) }
        val builder = MaterialAlertDialogBuilder(context)
            .setTitle("$title · 认证")
            .setView(scroll)
            .setCancelable(false)
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                scope.launch {
                    DashboardDaemonClient.cancelVpnAuthChallenge(endpointTag, challenge.id)
                    onCompleted(false)
                }
            }

        if (fieldReaders.isNotEmpty()) {
            builder.setPositiveButton(R.string.vpn_auth_submit) { _, _ ->
                val values = fieldReaders.mapValues { it.value() }
                scope.launch {
                    val ok = DashboardDaemonClient.submitVpnFormResponse(
                        endpointTag,
                        challenge.id,
                        values,
                    )
                    onCompleted(ok)
                }
            }
        }
        builder.show()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showVpnBrowserDialog(
        context: Context,
        scope: LifecycleCoroutineScope,
        title: String,
        endpointTag: String,
        challenge: VpnAuthChallenge,
        browser: VpnBrowserRequest,
        onCompleted: (Boolean) -> Unit,
    ) {
        var submitted = false
        var cookiePollJob: Job? = null
        val observedUrls = linkedSetOf(browser.url)

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (context.resources.displayMetrics.heightPixels * 0.65f).toInt(),
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("$title · SSO 登录")
            .setView(webView)
            .setCancelable(false)
            .setNeutralButton("浏览器打开") { _, _ ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(browser.url)))
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                if (!submitted) {
                    submitted = true
                    cookiePollJob?.cancel()
                    scope.launch {
                        DashboardDaemonClient.cancelVpnAuthChallenge(endpointTag, challenge.id)
                        onCompleted(false)
                    }
                }
            }
            .create()

        fun extractCookies(url: String): List<Pair<String, String>> {
            val raw = CookieManager.getInstance().getCookie(url).orEmpty()
            if (raw.isBlank()) return emptyList()
            return raw.split(";").mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
            }
        }

        fun extractCookiesAcross(urls: Iterable<String>): List<Pair<String, String>> {
            val merged = linkedMapOf<String, String>()
            for (u in urls) {
                if (u.isBlank()) continue
                for ((k, v) in extractCookies(u)) {
                    merged[k] = v
                }
            }
            return merged.entries.map { it.key to it.value }
        }

        fun submitResult(finalUrl: String, cookies: List<Pair<String, String>>) {
            if (submitted) return
            submitted = true
            cookiePollJob?.cancel()
            dialog.dismiss()
            scope.launch {
                val ok = DashboardDaemonClient.submitVpnBrowserResponse(
                    endpointTag,
                    challenge.id,
                    finalUrl,
                    cookies = cookies,
                )
                onCompleted(ok)
            }
        }

        fun tryEvaluateCookieMode(currentUrl: String, mode: VpnBrowserMode.Cookie): Boolean {
            val candidateUrls = linkedSetOf<String>().apply {
                addAll(observedUrls)
                add(browser.url)
                if (mode.finalURL.isNotEmpty()) add(mode.finalURL)
                add(currentUrl)
            }
            val cookies = extractCookiesAcross(candidateUrls)
            val cookieMap = cookies.toMap()
            // 1. Early cookie match -> immediate submit with empty finalURL
            val earlyMatches = mode.earlyNames.mapNotNull { name ->
                cookieMap[name]?.takeIf { it.isNotEmpty() }?.let { name to it }
            }
            if (earlyMatches.isNotEmpty()) {
                submitResult("", cookies)
                return true
            }
            // 2. Explicit finalURL match
            if (mode.finalURL.isNotEmpty()) {
                val onFinal = currentUrl == mode.finalURL || currentUrl.startsWith(mode.finalURL)
                if (onFinal) {
                    val allPresent = mode.names.isEmpty() || mode.names.all { !cookieMap[it].isNullOrEmpty() }
                    if (allPresent) {
                        submitResult(currentUrl, cookies)
                        return true
                    }
                }
                return false
            }
            // 3. F5 SAML (empty finalURL): complete as soon as all required cookie names are non-empty
            if (mode.names.isNotEmpty() && mode.names.all { !cookieMap[it].isNullOrEmpty() }) {
                submitResult(currentUrl, cookies)
                return true
            }
            return false
        }

        fun tryComplete(currentUrl: String, isPageFinished: Boolean) {
            if (submitted || currentUrl.isBlank()) return
            observedUrls.add(currentUrl)
            when (val mode = browser.mode) {
                is VpnBrowserMode.Callback -> {
                    if (mode.prefixes.any { currentUrl.startsWith(it) }) {
                        submitResult(currentUrl, extractCookiesAcross(observedUrls))
                    }
                }
                is VpnBrowserMode.Cookie -> {
                    if (tryEvaluateCookieMode(currentUrl, mode)) return
                    if (isPageFinished && mode.finalURL.isNotEmpty() &&
                        (currentUrl == mode.finalURL || currentUrl.startsWith(mode.finalURL))
                    ) {
                        cookiePollJob?.cancel()
                        cookiePollJob = scope.launch {
                            repeat(30) {
                                if (!isActive || submitted) return@launch
                                delay(100)
                                if (tryEvaluateCookieMode(currentUrl, mode)) return@launch
                            }
                        }
                    }
                }
                else -> Unit
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val nextUrl = request?.url?.toString().orEmpty()
                if (nextUrl.isNotEmpty()) {
                    tryComplete(nextUrl, isPageFinished = false)
                }
                return submitted
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (!url.isNullOrEmpty()) {
                    tryComplete(url, isPageFinished = false)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (!url.isNullOrEmpty()) {
                    tryComplete(url, isPageFinished = true)
                }
            }
        }
        dialog.setOnDismissListener {
            cookiePollJob?.cancel()
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        webView.loadUrl(browser.url)
        dialog.show()
    }

    private fun showVpnBrowserHeaderDialog(
        context: Context,
        scope: LifecycleCoroutineScope,
        title: String,
        endpointTag: String,
        challenge: VpnAuthChallenge,
        browser: VpnBrowserRequest,
        mode: VpnBrowserMode.Header,
        onCompleted: (Boolean) -> Unit,
    ) {
        val pad = (16 * context.resources.displayMetrics.density).toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        container.addView(TextView(context).apply {
            text = context.getString(R.string.vpn_auth_header_manual_notice)
            textSize = 13f
            setPadding(0, 0, 0, pad / 2)
        })
        container.addView(MaterialButton(context).apply {
            text = context.getString(R.string.tailscale_open_auth_url)
            setOnClickListener {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(browser.url)))
                }
            }
        })

        val headerNames = (mode.required + mode.alternatives).distinct()
        val editors = linkedMapOf<String, EditText>()
        for (hdrName in headerNames) {
            container.addView(TextView(context).apply {
                text = hdrName
                textSize = 13f
                setPadding(0, pad / 3, 0, 4)
            })
            val edit = EditText(context).apply {
                hint = context.getString(R.string.vpn_auth_header_value_hint)
                isSingleLine = true
            }
            container.addView(edit)
            editors[hdrName] = edit
        }

        val scroll = ScrollView(context).apply { addView(container) }
        MaterialAlertDialogBuilder(context)
            .setTitle("$title · SSO 登录")
            .setView(scroll)
            .setCancelable(false)
            .setPositiveButton(R.string.vpn_auth_submit) { _, _ ->
                val headers = editors.mapNotNull { (name, edit) ->
                    val v = edit.text?.toString()?.trim().orEmpty()
                    if (v.isEmpty()) null else VpnBrowserHeader(name, listOf(v))
                }
                scope.launch {
                    val ok = DashboardDaemonClient.submitVpnBrowserResponse(
                        endpointTag,
                        challenge.id,
                        finalUrl = browser.url,
                        headers = headers,
                    )
                    onCompleted(ok)
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                scope.launch {
                    DashboardDaemonClient.cancelVpnAuthChallenge(endpointTag, challenge.id)
                    onCompleted(false)
                }
            }
            .show()
    }

    fun showOpenConnectAuthDialog(
        context: Context,
        scope: LifecycleCoroutineScope,
        endpointTag: String,
        challenge: OpenConnectAuthChallenge,
        onCompleted: (Boolean) -> Unit = {},
    ) {
        val title = OutboundNameResolver.getDisplayName(endpointTag).ifEmpty { "OpenConnect" }
        val browser = challenge.browser
        if (browser != null && browser.url.isNotEmpty()) {
            showOpenConnectBrowserDialog(context, scope, title, endpointTag, challenge, onCompleted)
            return
        }

        val form = challenge.form
        val pad = (16 * context.resources.displayMetrics.density).toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        if (challenge.banner.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.banner
                textSize = 13f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.message.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.message
                textSize = 14f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.error.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.error
                setTextColor(Color.parseColor("#E53935"))
                textSize = 13f
                setPadding(0, 0, 0, pad / 2)
            })
        }

        val fieldReaders = linkedMapOf<String, () -> String>()
        form?.fields?.forEach { field ->
            val key = field.submissionKey.ifEmpty { field.name }
            val labelText = field.label.ifEmpty { field.name }.ifEmpty { key }
            container.addView(TextView(context).apply {
                text = labelText
                textSize = 13f
                setPadding(0, pad / 3, 0, 4)
            })
            if (field.kind.equals("select", ignoreCase = true) && field.options.isNotEmpty()) {
                val labels = field.options.map { it.label.ifEmpty { it.value } }
                val spinner = Spinner(context).apply {
                    adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, labels)
                    val initialIdx = field.options.indexOfFirst { it.value == field.value }.coerceAtLeast(0)
                    setSelection(initialIdx)
                }
                container.addView(spinner)
                fieldReaders[key] = {
                    val idx = spinner.selectedItemPosition
                    field.options.getOrNull(idx)?.value ?: ""
                }
            } else {
                val edit = EditText(context).apply {
                    setText(field.value)
                    isSingleLine = true
                    inputType = if (field.kind.equals("password", ignoreCase = true)) {
                        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    } else {
                        InputType.TYPE_CLASS_TEXT
                    }
                }
                container.addView(edit)
                fieldReaders[key] = { edit.text?.toString().orEmpty() }
            }
        }

        val scroll = ScrollView(context).apply { addView(container) }

        MaterialAlertDialogBuilder(context)
            .setTitle("$title · 认证")
            .setView(scroll)
            .setCancelable(false)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val values = fieldReaders.mapValues { it.value() }
                scope.launch {
                    val ok = DashboardDaemonClient.submitOpenConnectFormResponse(
                        endpointTag,
                        challenge.id,
                        values,
                    )
                    onCompleted(ok)
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                scope.launch {
                    DashboardDaemonClient.cancelOpenConnectAuthChallenge(endpointTag, challenge.id)
                    onCompleted(false)
                }
            }
            .show()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showOpenConnectBrowserDialog(
        context: Context,
        scope: LifecycleCoroutineScope,
        title: String,
        endpointTag: String,
        challenge: OpenConnectAuthChallenge,
        onCompleted: (Boolean) -> Unit,
    ) {
        val browser = challenge.browser ?: return
        var submitted = false

        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (context.resources.displayMetrics.heightPixels * 0.65f).toInt(),
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("$title · SSO 登录")
            .setView(webView)
            .setCancelable(false)
            .setNeutralButton("浏览器打开") { _, _ ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(browser.url)))
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                if (!submitted) {
                    submitted = true
                    scope.launch {
                        DashboardDaemonClient.cancelOpenConnectAuthChallenge(endpointTag, challenge.id)
                        onCompleted(false)
                    }
                }
            }
            .create()

        fun extractCookies(url: String): List<Pair<String, String>> {
            val raw = CookieManager.getInstance().getCookie(url).orEmpty()
            if (raw.isBlank()) return emptyList()
            return raw.split(";").mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) null else part.substring(0, idx).trim() to part.substring(idx + 1).trim()
            }
        }

        fun tryComplete(currentUrl: String) {
            if (submitted) return
            val cookies = extractCookies(currentUrl)
            val cookieMap = cookies.toMap()
            val matchedEarly = browser.earlyCookieNames.any { cookieMap.containsKey(it) }
            val matchedFinal = browser.finalURL.isNotEmpty() && currentUrl.startsWith(browser.finalURL)
            val matchedPrefix = browser.callbackURLPrefixes.any { it.isNotEmpty() && currentUrl.startsWith(it) }
            val matchedCookie = browser.cookieNames.isNotEmpty() && browser.cookieNames.any { cookieMap.containsKey(it) }
            if (matchedEarly || matchedFinal || matchedPrefix || matchedCookie) {
                submitted = true
                dialog.dismiss()
                scope.launch {
                    val ok = DashboardDaemonClient.submitOpenConnectBrowserResponse(
                        endpointTag,
                        challenge.id,
                        currentUrl,
                        cookies,
                    )
                    onCompleted(ok)
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val nextUrl = request?.url?.toString().orEmpty()
                if (nextUrl.isNotEmpty()) {
                    tryComplete(nextUrl)
                }
                return submitted
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (!url.isNullOrEmpty()) {
                    tryComplete(url)
                }
            }
        }
        dialog.setOnDismissListener {
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
        webView.loadUrl(browser.url)
        dialog.show()
    }

    fun showOpenVPNAuthDialog(
        context: Context,
        fragmentManager: FragmentManager,
        scope: LifecycleCoroutineScope,
        endpointTag: String,
        challenge: OpenVPNChallenge,
        onCompleted: (Boolean) -> Unit = {},
    ) {
        val title = OutboundNameResolver.getDisplayName(endpointTag).ifEmpty { "OpenVPN" }
        val pad = (16 * context.resources.displayMetrics.density).toInt()
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
        }

        if (challenge.previousError.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.previousError
                setTextColor(Color.parseColor("#E53935"))
                textSize = 13f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.message.isNotBlank()) {
            container.addView(TextView(context).apply {
                text = challenge.message
                textSize = 14f
                setPadding(0, 0, 0, pad / 2)
            })
        }
        if (challenge.deadline > 0L) {
            val formatted = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                .format(Date(challenge.deadline * 1000L))
            container.addView(TextView(context).apply {
                text = "截止时间：$formatted"
                textSize = 12f
                setTextColor(Color.GRAY)
                setPadding(0, 0, 0, pad / 2)
            })
        }

        if (challenge.url.isNotBlank()) {
            container.addView(MaterialButton(context).apply {
                text = "打开认证链接"
                setOnClickListener {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(challenge.url)))
                    }
                }
            })
            container.addView(MaterialButton(context).apply {
                text = "显示认证二维码"
                setOnClickListener {
                    QRCodeDialog(challenge.url, title).show(fragmentManager, "openvpn_auth_qr")
                }
            })
        }

        val kindLower = challenge.kind.lowercase()
        val needCredentials = kindLower.contains("credential") || kindLower.contains("password") || kindLower.isEmpty()
        val needSecret = challenge.secretMessage.isNotBlank() ||
            kindLower.contains("challenge") ||
            kindLower.contains("otp") ||
            kindLower.contains("crv1")

        var etUsername: EditText? = null
        var etPassword: EditText? = null
        var etSecret: EditText? = null

        if (needCredentials && challenge.url.isBlank()) {
            container.addView(TextView(context).apply { text = "用户名"; textSize = 13f })
            etUsername = EditText(context).apply {
                setText(challenge.username)
                isSingleLine = true
            }
            container.addView(etUsername)

            container.addView(TextView(context).apply { text = "密码"; textSize = 13f })
            etPassword = EditText(context).apply {
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            container.addView(etPassword)
        }

        if (needSecret) {
            container.addView(TextView(context).apply {
                text = challenge.secretMessage.ifBlank { "验证码 / Challenge" }
                textSize = 13f
            })
            etSecret = EditText(context).apply {
                isSingleLine = true
                inputType = if (challenge.echo) {
                    InputType.TYPE_CLASS_TEXT
                } else {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
            }
            container.addView(etSecret)
        }

        val scroll = ScrollView(context).apply { addView(container) }
        val builder = MaterialAlertDialogBuilder(context)
            .setTitle("$title · 认证")
            .setView(scroll)
            .setCancelable(false)
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                scope.launch {
                    DashboardDaemonClient.cancelOpenVPNChallenge(endpointTag, challenge.id)
                    onCompleted(false)
                }
            }

        if (etUsername != null || etPassword != null || etSecret != null) {
            builder.setPositiveButton(android.R.string.ok) { _, _ ->
                scope.launch {
                    val ok = DashboardDaemonClient.submitOpenVPNChallengeResponse(
                        tag = endpointTag,
                        challengeId = challenge.id,
                        username = etUsername?.text?.toString().orEmpty().ifEmpty { challenge.username },
                        password = etPassword?.text?.toString().orEmpty(),
                        secret = etSecret?.text?.toString().orEmpty(),
                    )
                    onCompleted(ok)
                }
            }
        }
        builder.show()
    }
}
