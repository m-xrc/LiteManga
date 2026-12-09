package com.example.litemanga

import android.graphics.Bitmap
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.size.Dimension
import coil.size.Size
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ReaderActivity : AppCompatActivity() {
    private lateinit var ids: List<String>
    private lateinit var rv: RecyclerView

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        ids = intent.getStringArrayListExtra("ids")!!
        rv = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@ReaderActivity); setBackgroundColor(0xFF000000.toInt()); setItemViewCacheSize(2) }
        setContentView(rv)
        open(intent.getIntExtra("idx", 0))
    }

    private fun open(i: Int): Job = lifecycleScope.launch {
        try {
            val pages: List<Any> = if (Dl.has(this@ReaderActivity, ids[i])) Dl.files(this@ReaderActivity, ids[i]) else Api.pages(ids[i])
            val w = resources.displayMetrics.widthPixels
            rv.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun getItemViewType(p: Int) = if (p == pages.size) 1 else 0
                override fun getItemCount() = pages.size + 1
                override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                    val v = if (t == 0) ImageView(p.context).apply { adjustViewBounds = true; minimumHeight = 400.dp }
                    else TextView(p.context).apply { setTextColor(-1); textSize = 18f; setPadding(0, 40.dp, 0, 60.dp); gravity = Gravity.CENTER }
                    v.layoutParams = ViewGroup.LayoutParams(-1, -2)
                    return object : RecyclerView.ViewHolder(v) {}
                }
                override fun onBindViewHolder(h: RecyclerView.ViewHolder, p: Int) {
                    if (p < pages.size) (h.itemView as ImageView).load(pages[p]) {
                        size(Size(Dimension(w), Dimension.Undefined))
                        bitmapConfig(Bitmap.Config.RGB_565)
                    } else (h.itemView as TextView).apply {
                        if (i + 1 < ids.size) { text = "Next chapter ▶"; setOnClickListener { open(i + 1) } } else text = "End"
                    }
                }
            }
            rv.scrollToPosition(0)
        } catch (e: Exception) { Toast.makeText(this@ReaderActivity, "Couldn't load chapter", Toast.LENGTH_SHORT).show() }
    }
}
