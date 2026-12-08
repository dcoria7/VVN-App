package com.clicklocal.vvn.android.push

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.clicklocal.vvn.R
import com.clicklocal.vvn.android.MainActivity
import com.clicklocal.vvn.android.VvnApplication
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class VvnMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val push = (application as VvnApplication).push
        if (push.canDisplay) push.sync()
    }

    @SuppressLint("MissingPermission") // canDisplay checks permission and channel before posting.
    override fun onMessageReceived(message: RemoteMessage) {
        val push = (application as VvnApplication).push
        val payload = message.notification ?: return
        if (!push.canDisplay) return
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val campaign = message.data["vvn_campaign_id"]
        if (campaign != null) {
            intent.action = "${packageName}.PUSH_OPEN.$campaign"
            for (key in listOf("vvn_campaign_id", "vvn_open_receipt", "vvn_environment")) {
                message.data[key]?.let { intent.putExtra(key, it) }
            }
        }
        val launch = PendingIntent.getActivity(this, campaign?.hashCode() ?: 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(this, PUSH_CHANNEL)
            .setSmallIcon(R.drawable.ic_push)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setAutoCancel(true)
            .setContentIntent(launch)
            .build()
        NotificationManagerCompat.from(this).notify(message.messageId.hashCode(), notification)
    }
}
