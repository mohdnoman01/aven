package com.aven.app.push

// This service is compiled only when google-services.json exists (CI and
// local builds without Firebase skip it entirely via the conditional
// plugin application in app/build.gradle.kts). It forwards data-only
// messages to PushNotifier; all fetching/notifying lives there.

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AvenFirebaseMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var pushNotifier: PushNotifier

    override fun onNewToken(token: String) {
        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        }.getOrDefault("")
        pushNotifier.registerToken(token, version)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["kind"] == "app_update") {
            pushNotifier.onAppUpdate(message.data["tag"].orEmpty())
            return
        }
        val roomId = message.data["room_id"].orEmpty()
        val messageId = message.data["message_id"].orEmpty()
        if (roomId.isBlank() || messageId.isBlank()) return
        pushNotifier.onMessage(roomId, messageId)
    }
}
