package com.example.litemanga

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DetailActivity : AppCompatActivity() {
    private val ACCENT = 0xFFFF6B35.toInt()
    private val CARD = 0xFF22212B.toInt()
    private val GREY = 0xFFAAAAAA.toInt()
    private var chapters = listOf<Api.Chapter>()
    private var queued = setOf<String>()
    private var loop: Job? = null
    private lateinit var m: Api.Manga
    private lateinit var adapter: RecyclerView.Adapter<*>
    private lateinit var status: TextView
    private lateinit var desc: TextView
    private lateinit var note: TextView
    private lateinit var info: TextView

    private fun bg(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = r.dp.toFloat() }
    private fun read(i: Int) = startActivity(Intent(this, ReaderActivity::class.java)
        .putStringArrayListExtra("ids", ArrayList(chapters.map { it.id })).putExtra("idx", i))

    private fun enqueue(ids: List<String>) {
        if (ids.isEmpty()) { Toast.makeText(this, "Nothing to download", Toast.LENGTH_SHORT).show(); return }
        Q.add(this, ids)
        ContextCompat.startForegroundService(this, Intent(this, DlService::class.java))
        refresh()
    }

    private fun refresh() {
        queued = Q.get(this).toSet()
        val have = chapters.count { Dl.has(this, it.id) }
        info.text = "Saved $have/${chapters.size} · Free ${Formatter.formatFileSize(this, filesDir.usableSpace)} · Wi-Fi only: ${if (Q.wifiOnly(this)) "ON" else "OFF"} (tap)"
        adapter.notifyDataSetChanged()
    }

    override fun onResume() { super.onResume(); loop = lifecycleScope.launch { while (true) { refresh(); delay(2000) } } }
    override fun onPause() { super.onPause(); loop?.cancel() }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        m = Api.Manga(intent.getStringExtra("id")!!, intent.getStringExtra("title")!!, intent.getStringExtra("cover") ?: "")
        fun pill(t: String) = TextView(this).apply {
            text = t; setTextColor(-1); textSize = 14f; gravity = Gravity.CENTER
            setPadding(16.dp, 10.dp, 16.dp, 10.dp); background = bg(ACCENT, 20)
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16.dp, 28.dp, 16.dp, 8.dp); layoutParams = ViewGroup.LayoutParams(-1, -2) }
        val top = LinearLayout(this)
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = bg(CARD, 10)
            outlineProvider = ViewOutlineProvider.BACKGROUND; clipToOutline = true; load(m.cover)
        }
        top.addView(cover, LinearLayout.LayoutParams(115.dp, 170.dp))
        val side = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(14.dp, 0, 0, 0) }
        side.addView(TextView(this).apply { text = m.title; setTextColor(-1); textSize = 20f; typeface = Typeface.DEFAULT_BOLD })
        status = TextView(this).apply { setTextColor(ACCENT); textSize = 13f; setPadding(0, 6.dp, 0, 0) }
        side.addView(status)
        top.addView(side, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(top)

        desc = TextView(this).apply {
            setTextColor(GREY); textSize = 13f; maxLines = 4; ellipsize = TextUtils.TruncateAt.END; setPadding(0, 14.dp, 0, 0)
            text = "Loading…"
            setOnClickListener { maxLines = if (maxLines == 4) 100 else 4 }
        }
        header.addView(desc)

        val fav = pill("")
        fun favLabel() { fav.text = if (Lib.has(this, m.id)) "✓ In library" else "+ Library" }
        favLabel(); fav.setOnClickListener { Lib.toggle(this, m); favLabel() }
        val readBtn = pill("▶ Read")
        readBtn.setOnClickListener { if (chapters.isNotEmpty()) read(0) }
        val btns = LinearLayout(this)
        btns.addView(fav, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = 10.dp })
        btns.addView(readBtn)
        header.addView(btns, LinearLayout.LayoutParams(-2, -2).apply { topMargin = 14.dp })

        val all = pill("⬇ All"); val next = pill("⬇ Next 10")
        all.setOnClickListener { enqueue(chapters.filter { !Dl.has(this, it.id) }.map { it.id }) }
        next.setOnClickListener { enqueue(chapters.filter { !Dl.has(this, it.id) }.take(10).map { it.id }) }
        val btns2 = LinearLayout(this)
        btns2.addView(all, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = 10.dp })
        btns2.addView(next)
        header.addView(btns2, LinearLayout.LayoutParams(-2, -2).apply { topMargin = 10.dp })

        info = TextView(this).apply { setTextColor(GREY); textSize = 12f; setPadding(0, 10.dp, 0, 0)
            setOnClickListener { Q.setWifi(this@DetailActivity, !Q.wifiOnly(this@DetailActivity)); refresh() } }
        header.addView(info)

        note = TextView(this).apply { setTextColor(GREY); textSize = 13f; setPadding(0, 12.dp, 0, 0); visibility = View.GONE }
        header.addView(note)
        header.addView(TextView(this).apply { text = "Chapters"; setTextColor(-1); textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, 18.dp, 0, 4.dp) })

        adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemViewType(p: Int) = if (p == 0) 0 else 1
            override fun getItemCount() = chapters.size + 1
            override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                if (t == 0) return object : RecyclerView.ViewHolder(header) {}
                val row = LinearLayout(p.context).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(16.dp, 0, 8.dp, 0); layoutParams = ViewGroup.LayoutParams(-1, -2) }
                row.addView(TextView(p.context).apply { setTextColor(-1); textSize = 15f; setPadding(0, 14.dp, 0, 14.dp) }, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(TextView(p.context).apply { textSize = 20f; setPadding(16.dp, 8.dp, 16.dp, 8.dp) })
                return object : RecyclerView.ViewHolder(row) {}
            }
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, p: Int) {
                if (p == 0) return
                val c = chapters[p - 1]
                val row = h.itemView as LinearLayout
                val label = row.getChildAt(0) as TextView
                val dl = row.getChildAt(1) as TextView
                val done = Dl.has(this@DetailActivity, c.id)
                val wait = queued.contains(c.id)
                label.text = c.label
                dl.text = if (done) "✓" else if (wait) "…" else "⬇"
                dl.setTextColor(if (done) ACCENT else GREY)
                label.setOnClickListener { read(p - 1) }
                label.setOnLongClickListener {
                    if (done) { Dl.delete(this@DetailActivity, c.id); refresh(); Toast.makeText(this@DetailActivity, "Download removed", Toast.LENGTH_SHORT).show() }
                    true
                }
                dl.setOnClickListener { if (!done && !wait) enqueue(listOf(c.id)) }
            }
        }
        val rv = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@DetailActivity); setBackgroundColor(BG); adapter = this@DetailActivity.adapter }
        setContentView(rv)

        lifecycleScope.launch {
            launch {
                try {
                    val i = Api.info(m.id)
                    desc.text = i.desc.ifBlank { "No description." }
                    status.text = i.status.replaceFirstChar { it.uppercase() }
                } catch (e: Exception) { desc.text = "" }
            }
            try {
                chapters = Api.chapters(m.id); Dl.saveChapters(this@DetailActivity, m.id, chapters)
            } catch (e: Exception) {
                chapters = Dl.loadChapters(this@DetailActivity, m.id).filter { Dl.has(this@DetailActivity, it.id) }
                note.text = "Offline: showing downloaded chapters only"; note.visibility = View.VISIBLE
            }
            if (chapters.isEmpty() && note.visibility == View.GONE) {
                note.text = "No readable English chapters here. This title is probably hosted by its official publisher.\nTap to open it on MangaDex."
                note.visibility = View.VISIBLE
                note.setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://mangadex.org/title/${m.id}"))) }
            }
            refresh()
        }
    }
}
