package kr.co.comicstore.alert

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * PC 「문자 보내기」 창이 푸시로 시킨 문자를 보낸다.
 *
 * 안전장치 세 가지:
 *  1) 이 폰 앞으로 온 명령만 (phone 칸이 이 폰과 같아야)
 *  2) 암호(SMS_SECRET)가 맞아야
 *  3) 이 폰에 허용해 둔 번호로만 (3618 → CJ택배문자, 3618 → 사장님 폰 0326 일정 알림)
 *
 * 결과는 알림 서버(noti-store)의 /sms-ack 에 남기고, PC 가 그걸 읽어 「보냄」을 띄운다.
 */
object SmsCommand {

    /** 기종 → 폰 이름 (알림전달 앱·서버와 같은 규칙) */
    private val PHONES = mapOf("SM-F966N" to "0326", "SM-S908N" to "3618")

    /** 폰마다 보내도 되는 번호. 여기 없는 번호로는 절대 안 보낸다. */
    private val ALLOWED = mapOf(
        "3618" to setOf(
            "15227513",      // CJ택배문자 — 사장님 규칙: 3618 에서만
            "01031300326",   // 사장님 폰(0326) — 일정 알림 문자 (2026-12-03 사장님: 무선 디버깅 없이 늘 가게)
        ),
    )

    private const val ACK_URL = "https://noti-store.anyak-push.workers.dev/sms-ack"
    const val ACTION_SENT = "kr.co.comicstore.alert.SMS_SENT"

    fun phoneName(): String = PHONES[Build.MODEL] ?: Build.MODEL

    fun topic(): String = "phone-" + phoneName()

    /** 이 폰이 문자를 보낼 일이 있는지 (권한을 물어볼지 정할 때) */
    fun canSendHere(): Boolean = ALLOWED[phoneName()]?.isNotEmpty() == true

    fun handle(ctx: Context, d: Map<String, String>) {
        val req = (d["req"] ?: "").filter { it.isLetterOrDigit() || it == '-' }.take(40)
        if (req.isEmpty()) return
        val to = (d["to"] ?: "").filter { it.isDigit() }
        val body = d["body"] ?: ""

        // 받았다는 표시부터 (PC 는 이걸로 폰이 살아 있는지 안다)
        ack(req, "got", phoneName())

        val reason = when {
            d["phone"] != phoneName() -> "다른 폰 앞으로 온 명령"
            BuildConfig.SMS_SECRET.isEmpty() || d["key"] != BuildConfig.SMS_SECRET -> "암호가 안 맞음"
            to !in (ALLOWED[phoneName()] ?: emptySet()) -> "허용 안 된 번호 $to"
            body.isBlank() || body.length > 500 -> "내용이 비었거나 너무 김"
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED -> "문자 보내기 권한이 꺼져 있음"
            else -> null
        }
        if (reason != null) {
            ack(req, "rejected", reason)
            return
        }

        try {
            val sms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION") SmsManager.getDefault()
            }
            val parts = sms.divideMessage(body)
            val sent = ArrayList<PendingIntent>()
            for (i in parts.indices) {
                val it = Intent(ctx, SmsResult::class.java)
                    .setAction(ACTION_SENT)
                    .putExtra("req", req)
                    .putExtra("last", i == parts.size - 1)
                sent.add(PendingIntent.getBroadcast(ctx, (req.hashCode() + i),
                    it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
            sms.sendMultipartTextMessage(to, null, parts, sent, null)
            ack(req, "queued", "")
            Store.add(ctx, Store.Msg(System.currentTimeMillis(), "문자 보냄 → $to", body, "normal", ""))
        } catch (e: Exception) {
            ack(req, "fail", e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
    }

    /** 결과 남기기 — 네트워크라 따로 실을 돌린다 */
    fun ack(req: String, stage: String, detail: String) {
        Thread {
            try {
                val c = URL(ACK_URL).openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 10000
                c.readTimeout = 10000
                c.doOutput = true
                c.setRequestProperty("content-type", "application/json; charset=utf-8")
                c.setRequestProperty("x-ack-key", BuildConfig.SMS_ACK_KEY)
                c.setRequestProperty("x-dev", Build.MODEL)
                val js = JSONObject().put("req", req).put("stage", stage).put("detail", detail)
                c.outputStream.use { it.write(js.toString().toByteArray(Charsets.UTF_8)) }
                c.responseCode
                c.disconnect()
            } catch (_: Exception) {
            }
        }.start()
    }
}
