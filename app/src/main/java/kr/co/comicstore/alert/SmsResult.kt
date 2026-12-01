package kr.co.comicstore.alert

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 통신사로 문자가 실제로 나갔는지 안드로이드가 알려 주는 곳 */
class SmsResult : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != SmsCommand.ACTION_SENT) return
        val req = intent.getStringExtra("req") ?: return
        val last = intent.getBooleanExtra("last", true)
        if (resultCode == Activity.RESULT_OK) {
            if (last) SmsCommand.ack(req, "sent", "")
        } else {
            SmsCommand.ack(req, "fail", "code $resultCode")
        }
    }
}
