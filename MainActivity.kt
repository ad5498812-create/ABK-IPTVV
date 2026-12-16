package com.abk.iptv

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

data class Channel(val name: String, val url: String, val group: String)

class MainActivity : Activity() {
    private val gold = 0xFFFFD36A.toInt()
    private val bg = 0xFF080808.toInt()
    private val panel = 0xFF171717.toInt()
    private var channels = mutableListOf<Channel>()
    private var favorites = mutableSetOf<String>()
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var status: TextView
    private lateinit var playerView: PlayerView
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val saved = getPreferences(0).getString("favorites", "[]") ?: "[]"
        try { val a = JSONArray(saved); for (i in 0 until a.length()) favorites.add(a.getString(i)) } catch (_: Exception) {}
        buildUi()
        loadPlaylist("https://iptv-org.github.io/iptv/index.m3u")
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(16,16,16,16) }
        val title = TextView(this).apply {
            text = "ABK IPTV"; textSize = 28f; setTextColor(gold); gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title, LinearLayout.LayoutParams(-1, 58))
        val subtitle = TextView(this).apply {
            text = "LIVE TV  •  WORLD CHANNELS"; textSize = 11f; gravity = Gravity.CENTER
            setTextColor(0xFFB8B8B8.toInt())
        }
        root.addView(subtitle, LinearLayout.LayoutParams(-1, 24))

        val url = EditText(this).apply {
            hint = "ضع رابط قائمة M3U هنا"; setTextColor(-1); setHintTextColor(0xFF888888.toInt())
            setSingleLine(true); textSize = 14f; setPadding(12,8,12,8); setBackgroundColor(panel)
        }
        root.addView(url, LinearLayout.LayoutParams(-1, 48).apply { topMargin = 10 })
        val load = Button(this).apply {
            text = "تحميل القائمة"; setTextColor(bg)
            backgroundTintList = android.content.res.ColorStateList.valueOf(gold)
            setOnClickListener { val u = url.text.toString().trim(); if (u.isNotEmpty()) loadPlaylist(u) }
        }
        root.addView(load, LinearLayout.LayoutParams(-1, 48).apply { topMargin = 6 })

        playerView = PlayerView(this).apply { useController = true; setBackgroundColor(0xFF000000.toInt()) }
        root.addView(playerView, LinearLayout.LayoutParams(-1, 205).apply { topMargin = 12 })

        search = EditText(this).apply {
            hint = "ابحث عن قناة..."; setTextColor(-1); setHintTextColor(0xFF888888.toInt())
            setSingleLine(true); setPadding(12,8,12,8); setBackgroundColor(panel)
        }
        root.addView(search, LinearLayout.LayoutParams(-1, 46).apply { topMargin = 10 })
        status = TextView(this).apply { setTextColor(gold); textSize = 12f; text = "جاهز" }
        root.addView(status, LinearLayout.LayoutParams(-1, 28).apply { topMargin = 6 })
        val scroller = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroller.addView(list)
        root.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        setContentView(root)
    }

    private fun loadPlaylist(address: String) {
        status.text = "جارٍ تحميل القنوات..."
        thread {
            try {
                val conn = (URL(address).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000; readTimeout = 20000
                    setRequestProperty("User-Agent", "ABK-IPTV/1.0")
                }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val parsed = parseM3u(text)
                runOnUiThread {
                    channels = parsed
                    status.text = "تم تحميل ${channels.size} قناة"
                    render("")
                }
            } catch (_: Exception) {
                runOnUiThread { status.text = "تعذر تحميل القائمة: تحقق من الرابط والإنترنت" }
            }
        }
    }

    private fun parseM3u(text: String): MutableList<Channel> {
        val result = mutableListOf<Channel>()
        var name = "قناة"
        var group = "عام"
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("#EXTINF", true)) {
                name = line.substringAfter(",", "قناة").trim().ifBlank { "قناة" }
                group = Regex("group-title=\\\"([^\\\"]*)\\\"").find(line)?.groupValues?.get(1) ?: "عام"
            } else if (line.startsWith("http://") || line.startsWith("https://")) {
                result.add(Channel(name, line, group))
            }
        }
        return result
    }

    private fun render(query: String) {
        list.removeAllViews()
        val filtered = channels.filter { it.name.contains(query, true) || it.group.contains(query, true) }.take(500)
        filtered.forEach { channel ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(10,6,10,6); setBackgroundColor(panel)
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val name = TextView(this).apply { text = channel.name; textSize = 15f; setTextColor(-1) }
            val group = TextView(this).apply { text = channel.group; textSize = 11f; setTextColor(gold) }
            info.addView(name); info.addView(group)
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            val fav = TextView(this).apply {
                text = if (favorites.contains(channel.url)) "★" else "☆"
                textSize = 25f; setTextColor(gold); gravity = Gravity.CENTER
                setOnClickListener {
                    if (!favorites.add(channel.url)) favorites.remove(channel.url)
                    saveFavorites(); render(search.text.toString())
                }
            }
            row.addView(fav, LinearLayout.LayoutParams(48, 48))
            row.setOnClickListener { play(channel) }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 5 })
        }
        if (filtered.isEmpty()) {
            val empty = TextView(this).apply { text = "لا توجد قنوات مطابقة"; setTextColor(-1); setPadding(16,16,16,16) }
            list.addView(empty)
        }
    }

    private fun play(channel: Channel) {
        try {
            if (player == null) {
                player = ExoPlayer.Builder(this).build()
                playerView.player = player
            }
            player?.setMediaItem(MediaItem.fromUri(channel.url))
            player?.prepare()
            player?.play()
            status.text = "يعمل الآن: ${channel.name}"
        } catch (_: Exception) { status.text = "تعذر تشغيل القناة" }
    }

    private fun saveFavorites() {
        val a = JSONArray()
        favorites.forEach { a.put(it) }
        getPreferences(0).edit().putString("favorites", a.toString()).apply()
    }

    override fun onStop() { super.onStop(); player?.pause() }
    override fun onDestroy() { playerView.player = null; player?.release(); player = null; super.onDestroy() }
}
