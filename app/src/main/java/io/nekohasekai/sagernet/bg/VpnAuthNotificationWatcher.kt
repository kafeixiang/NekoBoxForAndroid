package io.nekohasekai.sagernet.bg

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.api.VpnEndpointStatus
import io.nekohasekai.sagernet.ui.MainActivity
import io.nekohasekai.sagernet.utils.OutboundNameResolver

data class VpnAuthNotice(
    val endpointTag: String,
    val protocolName: String,
    val displayName: String,
    val challengeId: String,
)

object VpnAuthNotificationWatcher {
    const val CHANNEL_ID = "service-vpn-auth"
    private const val AUTH_PENDING_NOTIFICATION_ID = 603

    private val lock = Any()
    private var previousPendingChallengeByTag: Map<String, String> = emptyMap()
    private val postedTags = mutableSetOf<String>()

    fun isAuthPending(ep: VpnEndpointStatus): Boolean {
        val st = ep.state.lowercase()
        return (st == "auth-pending" || st == "auth_pending") && ep.authChallenge != null
    }

    fun computeNotices(
        previous: Map<String, String>,
        current: List<VpnEndpointStatus>,
        nameResolver: (String) -> String = { it },
    ): List<VpnAuthNotice> {
        val notices = mutableListOf<VpnAuthNotice>()
        for (ep in current) {
            if (!isAuthPending(ep)) continue
            val challengeId = ep.authChallenge?.id.orEmpty().ifEmpty { "pending" }
            if (previous[ep.endpointTag] != challengeId) {
                val display = nameResolver(ep.endpointTag).ifBlank { ep.endpointTag }
                val protocol = ep.protocolName.ifBlank { ep.endpointType.ifBlank { "VPN" } }
                notices.add(VpnAuthNotice(ep.endpointTag, protocol, display, challengeId))
            }
        }
        return notices
    }

    fun onEndpointsUpdated(context: Context, endpoints: List<VpnEndpointStatus>) {
        val appContext = context.applicationContext
        val notices: List<VpnAuthNotice>
        val tagsToDismiss: List<String>
        synchronized(lock) {
            notices = computeNotices(previousPendingChallengeByTag, endpoints) { tag ->
                OutboundNameResolver.getDisplayName(tag)
            }
            val currentPending = endpoints
                .filter { isAuthPending(it) }
                .associate { it.endpointTag to it.authChallenge!!.id.ifEmpty { "pending" } }
            tagsToDismiss = previousPendingChallengeByTag.keys.filter { it !in currentPending }
            previousPendingChallengeByTag = currentPending
        }

        val manager = NotificationManagerCompat.from(appContext)
        for (tag in tagsToDismiss) {
            manager.cancel(tag, AUTH_PENDING_NOTIFICATION_ID)
        }
        for (notice in notices) {
            postNotice(appContext, notice)
        }
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        val tags: List<String>
        synchronized(lock) {
            previousPendingChallengeByTag = emptyMap()
            tags = postedTags.toList()
            postedTags.clear()
        }
        val manager = NotificationManagerCompat.from(appContext)
        for (tag in tags) {
            manager.cancel(tag, AUTH_PENDING_NOTIFICATION_ID)
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNotice(context: Context, notice: VpnAuthNotice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val title = "${notice.protocolName} · ${notice.displayName}"
        val text = context.getString(R.string.vpn_auth_notif_text)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val pendingIntent = PendingIntent.getActivity(
            context,
            (notice.endpointTag + AUTH_PENDING_NOTIFICATION_ID).hashCode(),
            intent,
            piFlags,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_service_active)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        synchronized(lock) { postedTags.add(notice.endpointTag) }
        runCatching {
            NotificationManagerCompat.from(context).notify(notice.endpointTag, AUTH_PENDING_NOTIFICATION_ID, notification)
        }
    }
}
