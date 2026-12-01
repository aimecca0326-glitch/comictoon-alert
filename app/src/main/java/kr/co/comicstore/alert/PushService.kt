package kr.co.comicstore.alert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * 구글(Firebase)에서 오는 푸시를 받는 곳.
 * 앱이 꺼져 있어도 안드로이드가 이 코드를 깨워서 실행한다.
 *
 * 보내는 쪽은 "data" 로만 보낸다 (title, body, level, link).
 * 그래야 앱이 꺼져 있든 켜져 있든 항상 여기를 거쳐서, 목록에 쌓이고 종류별 소리가 난다.
 */
class PushService : FirebaseMessagingService() {

    companion object {
        const val CH_NORMAL = "normal"
        const val CH_URGENT = "urgent"
        const val TOPIC = "all"          // 보내는 쪽은 이 주제로 보낸다

        fun createChannels(ctx: Context) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            nm.createNotificationChannel(
                NotificationChannel(CH_NORMAL, ctx.getString(R.string.channel_normal),
                    NotificationManager.IMPORTANCE_HIGH).apply {
                    description = ctx.getString(R.string.channel_normal_desc)
                }
            )

            // 중요 알림 — 알람 소리, 무음·방해금지도 뚫음
            val alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            nm.createNotificationChannel(
                NotificationChannel(CH_URGENT, ctx.getString(R.string.channel_urgent),
                    NotificationManager.IMPORTANCE_HIGH).apply {
                    description = ctx.getString(R.string.channel_urgent_desc)
                    setSound(alarm, AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 700, 300, 700, 300, 700)
                    setBypassDnd(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    override fun onMessageReceived(msg: RemoteMessage) {
        val d = msg.data
        if (d["type"] == "sms") {          // PC 「문자 보내기」 창의 명령
            SmsCommand.handle(this, d)
            return
        }
        val title = d["title"] ?: msg.notification?.title ?: "알림"
        val body = d["body"] ?: msg.notification?.body ?: ""
        val level = if (d["level"] == "urgent") "urgent" else "normal"
        val link = d["link"] ?: ""

        Store.add(this, Store.Msg(System.currentTimeMillis(), title, body, level, link))
        show(title, body, level, link)
    }

    override fun onNewToken(token: String) {
        // 폰 주소(토큰)가 바뀌면 주제 구독을 다시 해 둔다
        try {
            FirebaseMessaging.getInstance().subscribeToTopic(TOPIC)
            FirebaseMessaging.getInstance().subscribeToTopic(SmsCommand.topic())
        } catch (_: Exception) {}
    }

    private fun show(title: String, body: String, level: String, link: String) {
        createChannels(this)

        val open = if (link.startsWith("http")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(link))
        } else {
            Intent(this, MainActivity::class.java)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        val pi = PendingIntent.getActivity(this, id, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val urgent = level == "urgent"
        val n = Notification.Builder(this, if (urgent) CH_URGENT else CH_NORMAL)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setColor(getColor(if (urgent) R.color.urgent else R.color.accent))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setCategory(if (urgent) Notification.CATEGORY_ALARM else Notification.CATEGORY_MESSAGE)
            .build()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, n)
    }
}
