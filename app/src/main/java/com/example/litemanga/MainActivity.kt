package com.example.litemanga

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val ACCENT = 0xFFFF6B35.toInt()
    private val CARD = 0xFF22212B.toInt()
    private val items = mutableListOf<Api.Manga>()
    private lateinit var adapter: RecyclerView.Adapter<*>
    private lateinit var status: TextView
    private lateinit var tabBrowse: TextView
    private lateinit var tabLib: TextView
    private var inLibrary = false
    private var lastQuery = ""

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = r.dp.toFloat() }

    private fun styleTabs() {
        for ((t, on) in listOf(tabBrowse to !inLibrary, tabLib to inLibrary)) {
            t.background = rounded(if (on) ACCENT else CARD, 20)
            t.setTextColor(if (on) -1 else 0xFFAAAAAA.toInt())
        }
    }

    private fun setStatus(msg: String?) { status.text = msg ?: ""; status.visibility = if (msg == null) View.GONE else View.VISIBLE }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(12.dp, 28.dp, 12.dp, 0) }
        root.addView(TextView(this).apply { text = "LiteManga"; textSize = 24f; setTextColor(ACCENT); typeface = Typeface.DEFAULT_BOLD })
        val search = EditText(this).apply {
            hint = "Search manga"; setHintTextColor(0xFF888888.toInt()); setTextColor(-1); maxLines = 1; textSize = 15f
            background = rounded(CARD, 22); setPadding(16.dp, 10.dp, 16.dp, 10.dp)
            inputType = InputType.TYPE_CLASS_TEXT; imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        root.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10.dp })
        fun tab(t: String) = TextView(this).apply { text = t; textSize = 14f; setPadding(18.dp, 8.dp, 18.dp, 8.dp) }
        tabBrowse = tab("Browse"); tabLib = tab("Library")
        val tabs = LinearLayout(this)
        tabs.addView(tabBrowse, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = 8.dp })
        tabs.addView(tabLib)
        root.addView(tabs, LinearLayout.LayoutParams(-2, -2).apply { topMargin = 10.dp; bottomMargin = 6.dp })
        status = TextView(this).apply { setTextColor(0xFFAAAAAA.toInt()); gravity = Gravity.CENTER; setPadding(16.dp, 40.dp, 16.dp, 0); visibility = View.GONE }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))
        val rv = RecyclerView(this).apply { layoutManager = GridLayoutManager(this@MainActivity, 3) }
        root.addView(rv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                val cw = (resources.displayMetrics.widthPixels - 24.dp) / 3 - 8.dp
                val box = LinearLayout(p.context).apply { orientation = LinearLayout.VERTICAL; setPadding(4.dp, 4.dp, 4.dp, 10.dp); layoutParams = ViewGroup.LayoutParams(-1, -2) }
                box.addView(ImageView(p.context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(CARD, 8)
                    outlineProvider = ViewOutlineProvider.BACKGROUND; clipToOutline = true
                }, LinearLayout.LayoutParams(-1, cw * 3 / 2))
                box.addView(TextView(p.context).apply { setTextColor(-1); textSize = 12f; maxLines = 2 },
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = 4.dp })
                return object : RecyclerView.ViewHolder(box) {}
            }
            override fun getItemCount() = items.size
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
                val m = items[i]; val box = h.itemView as LinearLayout
                (box.getChildAt(0) as ImageView).load(m.cover) { crossfade(false) }
                (box.getChildAt(1) as TextView).text = m.title
                box.setOnClickListener {
                    startActivity(Intent(this@MainActivity, DetailActivity::class.java)
                        .putExtra("id", m.id).putExtra("title", m.title).putExtra("cover", m.cover))
                }
            }
        }
        rv.adapter = adapter

        search.setOnEditorActionListener { _, _, _ -> inLibrary = false; styleTabs(); lastQuery = search.text.toString(); load(lastQuery); true }
        tabBrowse.setOnClickListener { inLibrary = false; styleTabs(); load(lastQuery) }
        tabLib.setOnClickListener { inLibrary = true; styleTabs(); showLib() }
        status.setOnClickListener { if (!inLibrary) load(lastQuery) }
        styleTabs()
        load("")
    }

    override fun onResume() { super.onResume(); if (inLibrary) showLib() }

    private fun showLib() {
        items.clear(); items.addAll(Lib.all(this)); adapter.notifyDataSetChanged()
        setStatus(if (items.isEmpty()) "Your library is empty.\nOpen a manga and tap Add to library." else null)
    }

    private fun load(q: String) = lifecycleScope.launch {
        setStatus("Loading…")
        try {
            val r = Api.manga(q); items.clear(); items.addAll(r); adapter.notifyDataSetChanged()
            setStatus(if (r.isEmpty()) "No results" else null)
        } catch (e: Exception) {
            items.clear(); adapter.notifyDataSetChanged()
            setStatus("Couldn't load\n${e.javaClass.simpleName}: ${e.message}\n\nTap to retry")
        }
    }
}
