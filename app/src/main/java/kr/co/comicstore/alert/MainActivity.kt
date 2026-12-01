package kr.co.comicstore.alert

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import kr.co.comicstore.alert.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 받은 알림 목록 화면 */
class MainActivity : AppCompatActivity() {

    private lateinit var ui: ActivityMainBinding
    private val fmt = SimpleDateFormat("M월 d일 a h:mm", Locale.KOREA)

    private val askPerms =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = ActivityMainBinding.inflate(layoutInflater)
        setContentView(ui.root)

        PushService.createChannels(this)
        askNotificationPermission()
        connect()

        ui.clear.setOnClickListener {
            Store.clear(this)
            render()
        }
    }

    override fun onResume() {
        super.onResume()
        Store.onChange = { render() }
        render()
    }

    override fun onPause() {
        Store.onChange = null
        super.onPause()
    }

    /** Firebase 에 "all" 주제로 구독 — 보내는 쪽이 이 주제로 쏘면 이 폰에 온다 */
    private fun connect() {
        ui.status.setText(R.string.status_wait)
        // 이 폰 앞으로 오는 명령(문자 보내기 등)을 받는 주제
        FirebaseMessaging.getInstance().subscribeToTopic(SmsCommand.topic())
        FirebaseMessaging.getInstance().subscribeToTopic(PushService.TOPIC)
            .addOnCompleteListener { t ->
                ui.status.text = getString(if (t.isSuccessful) R.string.status_ok else R.string.status_fail) +
                    "  ·  " + SmsCommand.phoneName() + " 폰"
                ui.status.setTextColor(ContextCompat.getColor(this,
                    if (t.isSuccessful) R.color.accent else R.color.urgent))
            }
    }

    private fun render() {
        val msgs = Store.all(this)
        ui.list.removeAllViews()
        ui.empty.visibility = if (msgs.isEmpty()) View.VISIBLE else View.GONE
        ui.clear.visibility = if (msgs.isEmpty()) View.GONE else View.VISIBLE

        val pad = dp(14)
        msgs.forEach { m ->
            val hasLink = m.link.startsWith("http")
            val urgent = m.level == "urgent"
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ContextCompat.getDrawable(context, R.drawable.card_bg)
                setPadding(pad, pad, pad, pad)
                if (hasLink) {
                    setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.link))) }
                }
            }
            card.addView(TextView(this).apply {
                text = (if (urgent) "🔴 " else "") + m.title
                setTextColor(ContextCompat.getColor(context, if (urgent) R.color.urgent else R.color.fg))
                textSize = 16f
                paint.isFakeBoldText = true
            })
            if (m.body.isNotEmpty()) {
                card.addView(TextView(this).apply {
                    text = m.body
                    setTextColor(ContextCompat.getColor(context, R.color.fg))
                    textSize = 14f
                    setPadding(0, dp(4), 0, 0)
                    setLineSpacing(0f, 1.3f)
                })
            }
            card.addView(TextView(this).apply {
                text = fmt.format(Date(m.at)) + if (hasLink) "  · 눌러서 열기" else ""
                setTextColor(ContextCompat.getColor(context, R.color.dim))
                textSize = 12f
                setPadding(0, dp(6), 0, 0)
            })
            ui.list.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })
        }
    }

    private fun askNotificationPermission() {
        val need = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        // 문자를 보낼 일이 있는 폰(3618)에서만 문자 권한을 묻는다
        if (SmsCommand.canSendHere() &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
            != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.SEND_SMS)
        }
        if (need.isNotEmpty()) askPerms.launch(need.toTypedArray())
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
