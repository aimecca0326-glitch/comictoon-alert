package kr.co.comicstore.alert

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

/** 받은 알림을 폰 안에 쌓아 두는 곳 (최근 300개) */
object Store {

    data class Msg(val at: Long, val title: String, val body: String, val level: String, val link: String)

    private const val PREFS = "alert"
    private const val KEY = "msgs"
    private const val MAX = 300

    /** 화면이 열려 있으면 새 알림이 오자마자 목록을 다시 그리게 한다 */
    @Volatile var onChange: (() -> Unit)? = null

    @Synchronized
    fun add(ctx: Context, m: Msg) {
        val old = raw(ctx)
        val arr = JSONArray()
        arr.put(JSONObject().apply {
            put("at", m.at); put("title", m.title); put("body", m.body)
            put("level", m.level); put("link", m.link)
        })
        for (i in 0 until minOf(old.length(), MAX - 1)) arr.put(old.get(i))
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
        onChange?.let { cb -> Handler(Looper.getMainLooper()).post { cb() } }
    }

    fun all(ctx: Context): List<Msg> {
        val arr = raw(ctx)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Msg(o.optLong("at"), o.optString("title"), o.optString("body"),
                o.optString("level", "normal"), o.optString("link"))
        }
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY).apply()
    }

    private fun raw(ctx: Context): JSONArray =
        try { JSONArray(prefs(ctx).getString(KEY, "[]")) } catch (_: Exception) { JSONArray() }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
