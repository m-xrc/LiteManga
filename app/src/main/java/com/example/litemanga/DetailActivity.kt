package com.example.litemanga

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class DetailActivity : AppCompatActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val m = Api.Manga(intent.getStringExtra("id")!!, intent.getStringExtra("title")!!, intent.getStringExtra("cover") ?: "")
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG); setPadding(12.dp, 24.dp, 12.dp, 0) }
        root.addView(TextView(this).apply { text = m.title; setTextColor(-1); textSize = 20f })
        val fav = Button(this)
        fun label() { fav.text = if (Lib.has(this, m.id)) "Remove from library" else "Add to library" }
        label(); fav.setOnClickListener { Lib.toggle(this, m); label() }
        root.addView(fav)
        val rv = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@DetailActivity) }
        root.addView(rv, LinearLayout.LayoutParams(-1, -1)); setContentView(root)

        lifecycleScope.launch {
            try {
                val ch = Api.chapters(m.id)
                rv.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    override fun onCreateViewHolder(p: ViewGroup, t: Int) = object : RecyclerView.ViewHolder(
                        TextView(p.context).apply { setTextColor(-1); textSize = 16f; setPadding(8.dp, 14.dp, 8.dp, 14.dp); layoutParams = ViewGroup.LayoutParams(-1, -2) }) {}
                    override fun getItemCount() = ch.size
                    override fun onBindViewHolder(h: RecyclerView.ViewHolder, i: Int) {
                        (h.itemView as TextView).text = ch[i].label
                        h.itemView.setOnClickListener {
                            startActivity(Intent(this@DetailActivity, ReaderActivity::class.java)
                                .putStringArrayListExtra("ids", ArrayList(ch.map { it.id })).putExtra("idx", i))
                        }
                    }
                }
            } catch (e: Exception) { Toast.makeText(this@DetailActivity, "Network error", Toast.LENGTH_SHORT).show() }
        }
    }
}
