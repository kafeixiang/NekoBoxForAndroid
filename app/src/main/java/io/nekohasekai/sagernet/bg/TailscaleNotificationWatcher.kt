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
import io.nekohasekai.sagernet.api.TailscaleEndpointStatus
import io.nekohasekai.sagernet.ui.MainActivity
import io.nekohasekai.sagernet.utils.OutboundNameResolver

data class TailscaleNoticeSnapshot(
    val backendState: String,
    val unreadFileCount: Int,
)

sealed class TailscaleNotice {
    abstract val endpointTag: String

    data class NeedsLogin(
        override val endpointTag: String,
        val displayName: String,
    ) : TailscaleNotice()

    data class FilesReceived(
        override val endpointTag: String,
        val displayName: String,
        val count: Int,
    ) : TailscaleNotice()
}

object TailscaleNotificationWatcher {
    const val CHANNEL_ID = "service-tailscale"
    private const val FILES_RECEIVED_NOTIFICATION_ID = 601
    private const val NEEDS_LOGIN_NOTIFICATION_ID = 602
    private const val STATE_NEEDS_LOGIN = "NeedsLogin"

    private val lock = Any()
    private var previousSnapshots: Map<String, TailscaleNoticeSnapshot> = emptyMap()
    private val postedTags = mutableSetOf<String>()

    /**
     * Pure state diff matching HUSI's TailscaleNotice engine:
     * - Emits NeedsLogin when an endpoint newly enters NeedsLogin state.
     * - Emits FilesReceived when unreadFileCount increases above previous count (or starts > 0).
     */
    fun computeNotices(
        previous: Map<String, TailscaleNoticeSnapshot>,
        current: List<TailscaleEndpointStatus>,
        nameResolver: (String) -> String = { it },
    ): List<TailscaleNotice> {
        val notices = mutableListOf<TailscaleNotice>()
        for (ep in current) {
            val prev = previous[ep.tag]
            val display = nameResolver(ep.tag).ifBlank { ep.tag }
            if (ep.backendState.equals(STATE_NEEDS_LOGIN, ignoreCase = true) &&
                !prev?.backendState.equals(STATE_NEEDS_LOGIN, ignoreCase = true)
            ) {
                notices.add(TailscaleNotice.NeedsLogin(ep.tag, display))
            }
            val prevUnread = prev?.unreadFileCount ?: 0
            if (ep.unreadFileCount > prevUnread) {
                notices.add(TailscaleNotice.FilesReceived(ep.tag, display, ep.unreadFileCount))
            }
        }
        return notices
    }

    fun onEndpointsUpdated(context: Context, endpoints: List<TailscaleEndpointStatus>) {
        val appContext = context.applicationContext
        val notices: List<TailscaleNotice>
        val tagsToDismissLogin: List<String>
        synchronized(lock) {
            notices = computeNotices(previousSnapshots, endpoints) { tag ->
                OutboundNameResolver.getDisplayName(tag)
            }
            val currentByTag = endpoints.associateBy { it.tag }
            tagsToDismissLogin = buildList {
                for ((tag, prev) in previousSnapshots) {
                    val cur = currentByTag[tag]
                    if (prev.backendState.equals(STATE_NEEDS_LOGIN, ignoreCase = true) &&
                        (cur == null || !cur.backendState.equals(STATE_NEEDS_LOGIN, ignoreCase = true))
                    ) {
                        add(tag)
                    }
                }
            }
            previousSnapshots = endpoints.associate {
                it.tag to TailscaleNoticeSnapshot(it.backendState, it.unreadFileCount)
            }
        }

        val manager = NotificationManagerCompat.from(appContext)
        for (tag in tagsToDismissLogin) {
            manager.cancel(tag, NEEDS_LOGIN_NOTIFICATION_ID)
        }
        for (notice in notices) {
            postNotice(appContext, notice)
        }
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        val tags: List<String>
        synchronized(lock) {
            previousSnapshots = emptyMap()
            tags = postedTags.toList()
            postedTags.clear()
        }
        val manager = NotificationManagerCompat.from(appContext)
        for (tag in tags) {
            manager.cancel(tag, FILES_RECEIVED_NOTIFICATION_ID)
            manager.cancel(tag, NEEDS_LOGIN_NOTIFICATION_ID)
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNotice(context: Context, notice: TailscaleNotice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val (notifId, title, text) = when (notice) {
            is TailscaleNotice.NeedsLogin -> Triple(
                NEEDS_LOGIN_NOTIFICATION_ID,
                "Tailscale · ${notice.displayName}",
                context.getString(R.string.tailscale_notif_needs_login),
            )
            is TailscaleNotice.FilesReceived -> Triple(
                FILES_RECEIVED_NOTIFICATION_ID,
                "Tailscale · ${notice.displayName}",
                context.getString(R.string.tailscale_notif_files_received, notice.count),
            )
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val pendingIntent = PendingIntent.getActivity(
            context,
            (notice.endpointTag + notifId).hashCode(),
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
            NotificationManagerCompat.from(context).notify(notice.endpointTag, notifId, notification)
        }
    }
}
