package com.aven.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Push plumbing that does not depend on Firebase classes at compile time.
 * The FirebaseMessagingService (compiled only when google-services.json
 * exists) forwards data messages here; without Firebase this object is
 * simply never called and the app behaves normally.
 */
class PushNotifier(
    @ApplicationContext private val context: Context,
    private val supabaseClient: SupabaseClient
) {
    // Structured op logging (TODO 2): shared format, redacted by design.
    private fun logOp(op: String, result: String, errType: String? = null) {
        com.aven.core.network.supabase.AvenLog.emit(
            com.aven.core.network.supabase.AvenLog.format(op, com.aven.core.network.supabase.AvenLog.newCorrelationId(), result, 0, errType)
        )
    }

    // SupervisorJob: one failed launch must not cancel all future pushes.
    private val scope = CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())

    fun registerToken(token: String, appVersion: String) {
        if (token.isBlank()) return
        scope.launch {
            runCatching {
                supabaseClient.postgrest.rpc(
                    function = "register_push_token",
                    parameters = buildJsonObject {
                        put("p_token", token)
                        put("p_platform", "android")
                        put("p_app_version", appVersion)
                    }
                )
            }.onSuccess { logOp("push.register_token", "ok") }
                .onFailure { logOp("push.register_token", "error", it.javaClass.simpleName) }
        }
    }

    fun unregisterToken(token: String) {
        if (token.isBlank()) return
        scope.launch {
            runCatching {
                supabaseClient.postgrest.rpc(
                    function = "unregister_push_token",
                    parameters = buildJsonObject { put("p_token", token) }
                )
            }
        }
    }

    /**
     * Handles a data-only "new version out" push. Tap just opens the app;
     * the Home update popup (Update now / Later) takes over from there.
     */
    fun onAppUpdate(tag: String) {
        scope.launch {
            ensureUpdateChannel()
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                } ?: return@launch
            val pending = PendingIntent.getActivity(
                context,
                NOTIF_UPDATE_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val versionText = tag.removePrefix("v").trim().takeIf { it.isNotBlank() }
            val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle("AVEN update available")
                .setContentText(
                    if (versionText != null) {
                        "Version $versionText is ready. Tap to update."
                    } else {
                        "A new version is ready. Tap to update."
                    }
                )
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            runCatching {
                NotificationManagerCompat.from(context).notify(NOTIF_UPDATE_ID, notification)
            }
            logOp("push.app_update", "ok")
        }
    }

    private fun ensureUpdateChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_UPDATES) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_UPDATES, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    /** Handles a data-only push: fetches preview with the user's session. */
    fun onMessage(roomId: String, messageId: String) {
        if (roomId.isBlank() || messageId.isBlank()) return
        scope.launch {
            val preview = fetchPreview(messageId)
            postNotification(roomId, preview)
        }
    }

    private suspend fun fetchPreview(messageId: String): Pair<String, String>? = runCatching {
        val row = supabaseClient.postgrest.rpc(
            function = "get_message_for_notification",
            parameters = buildJsonObject { put("p_message_id", messageId) }
        ).decodeList<JsonObject>().firstOrNull() ?: return null
        val title = row["room_name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "AVEN"
        val body = row["preview"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: row["sender_display_name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: "New message"
        title to body
    }.getOrNull()

    private fun postNotification(roomId: String, preview: Pair<String, String>?) {
        ensureChannel()
        val title = preview?.first ?: "AVEN"
        val body = preview?.second ?: "You have a new message"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("aven://room/$roomId")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            setPackage(context.packageName)
        }
        val pending = PendingIntent.getActivity(
            context,
            roomId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setGroup("room-$roomId")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(roomId.hashCode(), notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Messages", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "messages"
        const val CHANNEL_UPDATES = "updates"
        const val NOTIF_UPDATE_ID = 9001
    }
}
